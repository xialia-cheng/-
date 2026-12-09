package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.model.EndlessModeType
import com.example.model.LeaderboardEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class LeaderboardRepository(context: Context) {

    data class FetchResult(
        val entries: List<LeaderboardEntry>,
        val isOnline: Boolean,
        val statusNote: String
    )

    data class SubmitResult(
        val syncedOnline: Boolean,
        val entries: List<LeaderboardEntry>,
        val message: String
    )

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val queueMutex = Mutex()

    fun isRemoteConfigured(): Boolean {
        return BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()
    }

    fun getOrCreatePlayerId(): String {
        val existing = prefs.getString(KEY_PLAYER_ID, null)
        if (!existing.isNullOrBlank() && existing.length in 6..64) return existing
        val created = "dl-${UUID.randomUUID()}"
        prefs.edit().putString(KEY_PLAYER_ID, created).apply()
        return created
    }

    fun getOrCreatePlayerSecret(): String {
        val existing = prefs.getString(KEY_PLAYER_SECRET, null)
        if (!existing.isNullOrBlank() && existing.length in 16..64) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_PLAYER_SECRET, created).apply()
        return created
    }

    fun getSavedNickname(): String {
        val saved = prefs.getString(KEY_NICKNAME, null)
        return if (saved.isNullOrBlank()) "斗罗行者" else sanitizeNickname(saved)
    }

    fun saveNickname(raw: String): String {
        val clean = sanitizeNickname(raw)
        prefs.edit().putString(KEY_NICKNAME, clean).apply()
        return clean
    }

    fun pendingCount(): Int = loadPendingQueue().size

    fun loadCachedTop50(boardType: EndlessModeType): List<LeaderboardEntry> {
        val raw = prefs.getString(cacheKey(boardType), null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            mergeAndSortTop50(emptyList(), parseEntriesJson(arr, boardType))
        }.getOrDefault(emptyList())
    }

    private fun saveCachedTop50(boardType: EndlessModeType, entries: List<LeaderboardEntry>) {
        val sorted = mergeAndSortTop50(emptyList(), entries)
        val arr = JSONArray().apply {
            sorted.forEach { put(entryToLocalJson(it)) }
        }
        prefs.edit().putString(cacheKey(boardType), arr.toString()).apply()
    }

    suspend fun fetchTop50(boardType: EndlessModeType): FetchResult {
        val local = loadCachedTop50(boardType)
        if (!isRemoteConfigured()) {
            return FetchResult(
                entries = local,
                isOnline = false,
                statusNote = "离线缓存 · 暂未配置云端榜单密钥"
            )
        }
        flushPendingQueue()
        val myPlayerId = getOrCreatePlayerId()
        val myPending = queueMutex.withLock {
            loadPendingQueue().filter { it.boardType == boardType && it.playerId == myPlayerId }
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val base = BuildConfig.SUPABASE_URL.trimEnd('/')
                val key = BuildConfig.SUPABASE_ANON_KEY.trim()
                val boardParam = URLEncoder.encode(boardType.name, "UTF-8")
                val endpoint =
                    "$base/rest/v1/endless_leaderboard" +
                        "?board_type=eq.$boardParam" +
                        "&select=player_id,board_type,nickname,martial_soul_name,god_position,player_level,max_floor,score,ring_summary,updated_at" +
                        "&order=max_floor.desc,score.desc,updated_at.asc" +
                        "&limit=50"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 4500
                    setRequestProperty("apikey", key)
                    if (isLegacyJwtKey(key)) {
                        setRequestProperty("Authorization", "Bearer $key")
                    }
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    val code = conn.responseCode
                    if (code in 200..299) {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use(BufferedReader::readText)
                        val remote = parseEntriesJson(JSONArray(body), boardType)
                        // Never resurrect deleted remote third-party entries from stale cache; only keep own pending record
                        val merged = mergeAndSortTop50(myPending, remote)
                        saveCachedTop50(boardType, merged)
                        FetchResult(
                            entries = merged,
                            isOnline = true,
                            statusNote = "云端已同步 · 共 ${merged.size} 位魂师登榜"
                        )
                    } else {
                        conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText)
                        FetchResult(
                            entries = local,
                            isOnline = false,
                            statusNote = "云端响应异常($code)，已展示本地缓存"
                        )
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrElse {
                FetchResult(
                    entries = local,
                    isOnline = false,
                    statusNote = "离线模式 · 已展示本地 Top-${local.size} 缓存"
                )
            }
        }
    }

    suspend fun submitScore(entry: LeaderboardEntry): SubmitResult {
        val cleanNick = sanitizeNickname(entry.nickname)
        val sanitized = entry.copy(
            nickname = cleanNick,
            ringSummary = entry.ringSummary.take(64),
            martialSoul = entry.martialSoul.ifBlank { "未知武魂" }.take(24)
        )
        if (!validateEntry(sanitized)) {
            return SubmitResult(
                syncedOnline = false,
                entries = loadCachedTop50(entry.boardType),
                message = "战绩数据校验未通过，未写入榜单"
            )
        }
        saveNickname(cleanNick)

        // Preserve player's own best record while allowing nickname updates
        val existingLocal = loadCachedTop50(sanitized.boardType)
        val prevOwn = existingLocal.firstOrNull {
            it.playerId == sanitized.playerId && it.boardType == sanitized.boardType
        }
        val targetEntry = if (prevOwn != null && !isBetterRecord(sanitized, prevOwn)) {
            prevOwn.copy(nickname = cleanNick)
        } else {
            sanitized
        }
        val updatedLocal = mergeAndSortTop50(
            existingLocal.filterNot { it.playerId == sanitized.playerId && it.boardType == sanitized.boardType },
            listOf(targetEntry)
        )
        saveCachedTop50(sanitized.boardType, updatedLocal)

        if (!isRemoteConfigured()) {
            enqueuePending(targetEntry)
            return SubmitResult(
                syncedOnline = false,
                entries = updatedLocal,
                message = "已保存至本地${sanitized.boardType.displayName}（离线模式）"
            )
        }

        val ok = uploadEntryRemote(targetEntry)
        return if (ok) {
            flushPendingQueue()
            val refreshed = fetchTop50(sanitized.boardType)
            SubmitResult(
                syncedOnline = refreshed.isOnline,
                entries = refreshed.entries.ifEmpty { updatedLocal },
                message = "已同步至云端${sanitized.boardType.displayName}！"
            )
        } else {
            enqueuePending(targetEntry)
            SubmitResult(
                syncedOnline = false,
                entries = updatedLocal,
                message = "云端连接失败，已加入离线待传队列并保存本地榜单"
            )
        }
    }

    suspend fun flushPendingQueue(): Boolean = queueMutex.withLock {
        if (!isRemoteConfigured()) return@withLock false
        val queue = loadPendingQueue()
        if (queue.isEmpty()) return@withLock true
        val stillPending = mutableListOf<LeaderboardEntry>()
        for (item in queue) {
            val ok = uploadEntryRemote(item)
            if (!ok) stillPending += item
        }
        savePendingQueue(stillPending)
        stillPending.isEmpty()
    }

    private suspend fun uploadEntryRemote(entry: LeaderboardEntry): Boolean = withContext(Dispatchers.IO) {
        if (!isRemoteConfigured() || !validateEntry(entry)) return@withContext false
        val base = BuildConfig.SUPABASE_URL.trimEnd('/')
        val key = BuildConfig.SUPABASE_ANON_KEY.trim()
        val secret = getOrCreatePlayerSecret()

        // Prefer security-definer RPC that verifies per-device player_secret ownership
        val rpcResult = runCatching {
            val rpcUrl = "$base/rest/v1/rpc/submit_endless_score"
            val conn = (URL(rpcUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 3500
                readTimeout = 4500
                setRequestProperty("apikey", key)
                if (isLegacyJwtKey(key)) {
                    setRequestProperty("Authorization", "Bearer $key")
                }
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                val resolvedSoulId = GameData.martialSouls.firstOrNull { it.name == entry.martialSoul }?.id ?: entry.martialSoul
                val rpcBody = JSONObject().apply {
                    put("p_player_id", entry.playerId)
                    put("p_player_secret", secret)
                    put("p_board_type", entry.boardType.name)
                    put("p_nickname", sanitizeNickname(entry.nickname))
                    put("p_martial_soul_id", resolvedSoulId)
                    put("p_martial_soul_name", entry.martialSoul)
                    put("p_max_floor", entry.maxFloor)
                    put("p_score", entry.score)
                    put("p_player_level", entry.level)
                    put("p_ring_summary", entry.ringSummary)
                    put("p_god_position", entry.godTitle.ifBlank { JSONObject.NULL })
                    put("p_client_version", BuildConfig.VERSION_NAME.ifBlank { "11.0" })
                }.toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(rpcBody)
                    writer.flush()
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    1 // RPC succeeded
                } else {
                    conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText)
                    if (code == 404 || code == 400) 0 else -1 // 0 = fallback to legacy REST upsert
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(-1)

        if (rpcResult == 1) return@withContext true
        if (rpcResult == -1) return@withContext false

        // Fallback for deployments still on legacy schema without submit_endless_score RPC
        runCatching {
            val queryUrl = "$base/rest/v1/endless_leaderboard?player_id=eq.${URLEncoder.encode(entry.playerId, "UTF-8")}&board_type=eq.${URLEncoder.encode(entry.boardType.name, "UTF-8")}&select=player_id,board_type,nickname,martial_soul_name,god_position,player_level,max_floor,score,ring_summary,updated_at&limit=1"
            val getConn = (URL(queryUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3000
                readTimeout = 3500
                setRequestProperty("apikey", key)
                if (isLegacyJwtKey(key)) {
                    setRequestProperty("Authorization", "Bearer $key")
                }
            }
            val remoteExisting = try {
                if (getConn.responseCode in 200..299) {
                    val body = getConn.inputStream.bufferedReader(Charsets.UTF_8).use(BufferedReader::readText)
                    parseEntriesJson(JSONArray(body), entry.boardType).firstOrNull()
                } else {
                    null
                }
            } finally {
                getConn.disconnect()
            }
            val cleanNick = sanitizeNickname(entry.nickname)
            val uploadTarget = if (remoteExisting != null && (remoteExisting.maxFloor > entry.maxFloor || (remoteExisting.maxFloor == entry.maxFloor && remoteExisting.score >= entry.score))) {
                if (remoteExisting.nickname == cleanNick) {
                    return@withContext true
                }
                remoteExisting.copy(nickname = cleanNick)
            } else {
                entry
            }

            val endpoint = "$base/rest/v1/endless_leaderboard?on_conflict=player_id,board_type"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 3500
                readTimeout = 4500
                setRequestProperty("apikey", key)
                if (isLegacyJwtKey(key)) {
                    setRequestProperty("Authorization", "Bearer $key")
                }
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
            }
            try {
                val payload = entryToPayloadJson(uploadTarget, BuildConfig.VERSION_NAME).toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText)
                    false
                } else {
                    true
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
    }

    private fun loadPendingQueue(): List<LeaderboardEntry> {
        val raw = prefs.getString(KEY_PENDING_QUEUE, null) ?: return emptyList()
        return runCatching {
            parseEntriesJson(JSONArray(raw))
        }.getOrDefault(emptyList())
    }

    private fun savePendingQueue(entries: List<LeaderboardEntry>) {
        val merged = mergeAndSortTop50(emptyList(), entries)
        val arr = JSONArray().apply { merged.forEach { put(entryToLocalJson(it)) } }
        prefs.edit().putString(KEY_PENDING_QUEUE, arr.toString()).apply()
    }

    private suspend fun enqueuePending(entry: LeaderboardEntry) = queueMutex.withLock {
        val existing = loadPendingQueue()
        val merged = mergeAndSortTop50(
            existing.filterNot { it.playerId == entry.playerId && it.boardType == entry.boardType },
            listOf(entry)
        )
        savePendingQueue(merged)
    }

    private fun cacheKey(boardType: EndlessModeType): String = when (boardType) {
        EndlessModeType.ROGUELIKE_CLIMB -> KEY_CACHE_CLIMB
        EndlessModeType.GOD_KING_APEX -> KEY_CACHE_APEX
    }

    companion object {
        private const val PREFS_NAME = "douluo_endless_leaderboard_v10"
        private const val KEY_PLAYER_ID = "lb_player_id"
        private const val KEY_PLAYER_SECRET = "lb_player_secret"
        private const val KEY_NICKNAME = "lb_nickname"
        private const val KEY_CACHE_CLIMB = "lb_cache_climb"
        private const val KEY_CACHE_APEX = "lb_cache_apex"
        private const val KEY_PENDING_QUEUE = "lb_pending_queue"

        fun isLegacyJwtKey(key: String): Boolean {
            val trimmed = key.trim()
            return trimmed.isNotEmpty() && !trimmed.startsWith("sb_") && trimmed.count { it == '.' } == 2
        }

        fun sanitizeNickname(raw: String): String {
            val cleaned = buildString {
                for (ch in raw) {
                    if (ch.isISOControl()) continue
                    if (ch in "<>\"'`&;/\\") continue
                    append(ch)
                }
            }.trim().replace(Regex("\\s+"), " ").take(16).trim()
            return cleaned.ifBlank { "无名魂师" }
        }

        fun validateEntry(entry: LeaderboardEntry): Boolean {
            if (entry.playerId.length !in 6..64) return false
            if (entry.nickname.isBlank() || entry.nickname.length > 16) return false
            if (entry.martialSoul.isBlank()) return false
            if (entry.maxFloor !in 1..9999) return false
            if (entry.score < 0) return false
            if (entry.level !in 1..999) return false
            return true
        }

        fun mergeAndSortTop50(
            existing: List<LeaderboardEntry>,
            incoming: List<LeaderboardEntry>
        ): List<LeaderboardEntry> {
            val bestByKey = linkedMapOf<Pair<String, EndlessModeType>, LeaderboardEntry>()
            for (item in existing + incoming) {
                val safe = item.copy(nickname = sanitizeNickname(item.nickname))
                if (!validateEntry(safe)) continue
                val key = safe.playerId to safe.boardType
                val prev = bestByKey[key]
                if (prev == null || isBetterRecord(safe, prev)) {
                    bestByKey[key] = safe
                }
            }
            return bestByKey.values
                .sortedWith(
                    compareByDescending<LeaderboardEntry> { it.maxFloor }
                        .thenByDescending { it.score }
                        .thenByDescending { it.level }
                        .thenBy { it.nickname }
                )
                .take(50)
        }

        private fun isBetterRecord(candidate: LeaderboardEntry, current: LeaderboardEntry): Boolean {
            if (candidate.maxFloor != current.maxFloor) return candidate.maxFloor > current.maxFloor
            if (candidate.score != current.score) return candidate.score > current.score
            if (candidate.level != current.level) return candidate.level > current.level
            if (candidate.updatedAt.isBlank() || current.updatedAt.isBlank()) {
                return candidate.updatedAt.isNotBlank() && current.updatedAt.isBlank()
            }
            return candidate.updatedAt > current.updatedAt
        }

        private fun utcNowIso(): String =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())

        fun entryToPayloadJson(entry: LeaderboardEntry, clientVersion: String = "11.0"): JSONObject {
            val resolvedSoulId = GameData.martialSouls.firstOrNull { it.name == entry.martialSoul }?.id ?: entry.martialSoul
            return JSONObject().apply {
                put("player_id", entry.playerId)
                put("nickname", sanitizeNickname(entry.nickname))
                put("board_type", entry.boardType.name)
                put("martial_soul_id", resolvedSoulId)
                put("martial_soul_name", entry.martialSoul)
                put("max_floor", entry.maxFloor)
                put("score", entry.score)
                put("player_level", entry.level)
                put("ring_summary", entry.ringSummary)
                if (entry.godTitle.isNotBlank()) {
                    put("god_position", entry.godTitle)
                }
                put("client_version", clientVersion.ifBlank { "11.0" })
                put("updated_at", entry.updatedAt.ifBlank { utcNowIso() })
            }
        }

        private fun entryToLocalJson(entry: LeaderboardEntry): JSONObject {
            return JSONObject().apply {
                put("playerId", entry.playerId)
                put("boardType", entry.boardType.name)
                put("nickname", sanitizeNickname(entry.nickname))
                put("martialSoul", entry.martialSoul)
                put("godTitle", entry.godTitle)
                put("level", entry.level)
                put("maxFloor", entry.maxFloor)
                put("score", entry.score)
                put("ringSummary", entry.ringSummary)
                put("updatedAt", entry.updatedAt)
            }
        }

        private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
            if (!has(key) || isNull(key)) return fallback
            val raw = optString(key, "").trim()
            return if (raw.isEmpty() || raw == "null") fallback else raw
        }

        fun parseEntriesJson(
            arr: JSONArray,
            defaultBoardType: EndlessModeType = EndlessModeType.ROGUELIKE_CLIMB
        ): List<LeaderboardEntry> {
            val result = mutableListOf<LeaderboardEntry>()
            for (i in 0 until arr.length()) {
                val j = arr.optJSONObject(i) ?: continue
                val boardRaw = j.optCleanString("board_type", j.optCleanString("boardType", defaultBoardType.name))
                val board = runCatching { EndlessModeType.valueOf(boardRaw) }.getOrDefault(defaultBoardType)
                val playerId = j.optCleanString("player_id", j.optCleanString("playerId", ""))
                val nick = sanitizeNickname(j.optCleanString("nickname", "无名魂师"))
                val soul = j.optCleanString("martial_soul_name", j.optCleanString("martialSoul", "蓝银草"))
                val godTitle = j.optCleanString("god_position", j.optCleanString("godTitle", ""))
                val level = j.optInt("player_level", j.optInt("level", 1)).coerceIn(1, 999)
                val maxFloor = j.optInt("max_floor", j.optInt("maxFloor", 1)).coerceIn(1, 9999)
                val score = j.optInt("score", 0).coerceAtLeast(0)
                val ringSummary = j.optCleanString("ring_summary", j.optCleanString("ringSummary", ""))
                val updatedAt = j.optCleanString("updated_at", j.optCleanString("updatedAt", ""))
                val entry = LeaderboardEntry(
                    playerId = playerId,
                    boardType = board,
                    nickname = nick,
                    martialSoul = soul,
                    godTitle = godTitle,
                    level = level,
                    maxFloor = maxFloor,
                    score = score,
                    ringSummary = ringSummary,
                    updatedAt = updatedAt
                )
                if (validateEntry(entry)) result += entry
            }
            return result
        }
    }
}
