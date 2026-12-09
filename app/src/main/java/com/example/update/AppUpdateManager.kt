package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

enum class UpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR
}

data class AppUpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val status: UpdateStatus = UpdateStatus.IDLE,
    val releaseInfo: ReleaseUpdateInfo? = null,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val activeMirrorLabel: String = "",
    val downloadedApkPath: String? = null,
    val message: String? = null,
    val showDialog: Boolean = false
)

/**
 * Zero-dependency in-app auto-updater backed by GitHub Releases with Mainland China mirror failover.
 */
object AppUpdateManager {

    private const val REPO_LATEST_API = "https://api.github.com/repos/xialia-cheng/-/releases/latest"
    private const val DEFAULT_RELEASES_URL = "https://github.com/xialia-cheng/-/releases"

    private val apiCandidates = listOf(
        REPO_LATEST_API,
        "https://gh-proxy.com/$REPO_LATEST_API",
        "https://ghfast.top/$REPO_LATEST_API"
    )

    private val downloadMirrors = listOf(
        "gh-proxy" to "https://gh-proxy.com/",
        "ghproxy.net" to "https://ghproxy.net/",
        "ghfast.top" to "https://ghfast.top/",
        "akams.cn" to "https://github.akams.cn/",
        "GitHub 直连" to ""
    )

    private val allowedDownloadHosts = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "gh-proxy.com",
        "ghproxy.net",
        "ghfast.top",
        "github.akams.cn"
    )

    fun sanitizeTagName(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "latest" }
    }

    fun isAllowedDownloadUrl(rawUrl: String): Boolean {
        val parsed = runCatching { URL(rawUrl.trim()) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host?.lowercase() ?: return false
        return host in allowedDownloadHosts
    }

    fun getInstalledVersionName(context: Context): String {
        return runCatching {
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pInfo.versionName ?: BuildConfig.VERSION_NAME
        }.getOrDefault(BuildConfig.VERSION_NAME)
    }

    /**
     * Semantic version comparator: returns true iff [remoteVersion] is strictly newer than [localVersion].
     * Handles leading 'v'/'V', multi-segment numbers (e.g. "11.0" > "10.2"), and prerelease suffixes
     * (e.g. "11.0" > "11.0-beta.1").
     */
    fun isNewerVersion(remoteVersion: String, localVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteVersion)
        val localParts = parseVersionParts(localVersion)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        val remotePre = parsePrereleaseTag(remoteVersion)
        val localPre = parsePrereleaseTag(localVersion)
        if (remotePre == localPre) return false
        if (remotePre == null) return true // stable > prerelease
        if (localPre == null) return false // prerelease < stable
        return remotePre > localPre
    }

    internal fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        return cleaned.split(".")
            .map { seg -> seg.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
            .ifEmpty { listOf(0) }
    }

    private fun parsePrereleaseTag(raw: String): String? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        val idx = cleaned.indexOf('-')
        return if (idx >= 0 && idx + 1 < cleaned.length) cleaned.substring(idx + 1).lowercase() else null
    }

    fun buildMirrorDownloadUrls(rawGithubUrl: String): List<Pair<String, String>> {
        return downloadMirrors.map { (label, prefix) ->
            label to if (prefix.isEmpty()) rawGithubUrl else "$prefix$rawGithubUrl"
        }
    }

    private fun openValidatedConnection(
        initialUrl: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        acceptHeader: String? = null
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects <= 5) {
            require(isAllowedDownloadUrl(currentUrl)) { "不受信任的更新地址" }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "DouluoGodKing-Android")
                if (acceptHeader != null) setRequestProperty("Accept", acceptHeader)
            }
            val code = conn.responseCode
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IllegalStateException("重定向缺少目标地址")
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            return conn
        }
        throw IllegalStateException("重定向次数过多")
    }

    suspend fun fetchLatestRelease(): Result<ReleaseUpdateInfo> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (endpoint in apiCandidates) {
            var conn: HttpURLConnection? = null
            try {
                conn = openValidatedConnection(
                    initialUrl = endpoint,
                    connectTimeoutMs = 6500,
                    readTimeoutMs = 6500,
                    acceptHeader = "application/vnd.github+json"
                )
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val parsed = parseReleaseJson(body)
                    if (parsed != null) return@withContext Result.success(parsed)
                } else {
                    lastError = IllegalStateException("HTTP $code")
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                lastError = t
            } finally {
                conn?.disconnect()
            }
        }
        Result.failure(lastError ?: IllegalStateException("无法连接更新服务器"))
    }

    internal fun parseReleaseJson(jsonStr: String): ReleaseUpdateInfo? {
        val root = JSONObject(jsonStr)
        val tag = root.optString("tag_name", "").trim()
        if (tag.isBlank()) return null
        val versionName = tag.removePrefix("v").removePrefix("V")
        val title = root.optString("name", "逗罗大陆：神王之路 $tag").ifBlank { "逗罗大陆：神王之路 $tag" }
        val notes = root.optString("body", "").trim()
        val rawHtmlUrl = root.optString("html_url", "https://github.com/xialia-cheng/-/releases/tag/$tag")
        val htmlUrl = if (isAllowedDownloadUrl(rawHtmlUrl)) rawHtmlUrl else DEFAULT_RELEASES_URL

        var apkUrl = ""
        var apkSize = 0L
        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
        }
        if (apkUrl.isBlank() || !isAllowedDownloadUrl(apkUrl)) return null

        return ReleaseUpdateInfo(
            versionName = versionName,
            tagName = tag,
            title = title,
            releaseNotes = notes.ifBlank { "包含最新玩法优化、平衡性调整与体验升级，固定签名可直接覆盖安装。" },
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            htmlUrl = htmlUrl
        )
    }

    internal fun isValidApkZipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            val magic = ByteArray(4)
            FileInputStream(file).use { it.read(magic) == 4 } &&
                magic[0] == 0x50.toByte() &&
                magic[1] == 0x4B.toByte() &&
                magic[2] == 0x03.toByte() &&
                magic[3] == 0x04.toByte()
        }.getOrDefault(false)
    }

    suspend fun downloadApkWithMirrors(
        context: Context,
        release: ReleaseUpdateInfo,
        onProgress: (mirrorLabel: String, progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeTag = sanitizeTagName(release.tagName)
        val targetFile = File(dir, "douluo-$safeTag.apk")
        val tempFile = File(dir, "douluo-$safeTag.apk.part")
        val canonicalDir = dir.canonicalPath + File.separator
        if (!targetFile.canonicalPath.startsWith(canonicalDir) || !tempFile.canonicalPath.startsWith(canonicalDir)) {
            return@withContext Result.failure(IllegalArgumentException("非法更新文件路径"))
        }

        // Clean stale cached APKs from older releases
        dir.listFiles()?.forEach { f ->
            if (f.name != targetFile.name && f.name != tempFile.name &&
                (f.name.endsWith(".apk") || f.name.endsWith(".part"))
            ) {
                runCatching { f.delete() }
            }
        }

        // Reuse valid already-downloaded APK if size and ZIP/APK magic header match
        if (targetFile.exists() && targetFile.length() > 1_000_000L &&
            (release.apkSizeBytes <= 0L || targetFile.length() == release.apkSizeBytes) &&
            isValidApkZipHeader(targetFile)
        ) {
            onProgress("本地缓存", 1f, targetFile.length(), targetFile.length())
            return@withContext Result.success(targetFile)
        } else if (targetFile.exists()) {
            targetFile.delete()
        }

        var lastError: Throwable? = null
        val mirrors = buildMirrorDownloadUrls(release.apkDownloadUrl)
        for ((label, url) in mirrors) {
            currentCoroutineContext().ensureActive()
            var conn: HttpURLConnection? = null
            try {
                onProgress(label, 0f, 0L, release.apkSizeBytes)
                conn = openValidatedConnection(
                    initialUrl = url,
                    connectTimeoutMs = 9000,
                    readTimeoutMs = 15000
                )
                val code = conn.responseCode
                if (code !in 200..299) {
                    lastError = IllegalStateException("$label 返回 HTTP $code")
                    continue
                }
                val expectedTotal = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                if (tempFile.exists()) tempFile.delete()
                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                lastEmit = now
                                val pct = if (expectedTotal > 0L) {
                                    (downloaded.toFloat() / expectedTotal.toFloat()).coerceIn(0f, 0.99f)
                                } else 0f
                                onProgress(label, pct, downloaded, expectedTotal)
                            }
                        }
                        output.flush()
                    }
                }
                val sizeMismatch = release.apkSizeBytes > 0L && tempFile.length() != release.apkSizeBytes
                if (tempFile.length() < 1_000_000L || sizeMismatch || !isValidApkZipHeader(tempFile)) {
                    tempFile.delete()
                    lastError = IllegalStateException("$label 下载校验失败或文件不完整")
                    continue
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(label, 1f, targetFile.length(), targetFile.length())
                return@withContext Result.success(targetFile)
            } catch (t: Throwable) {
                if (tempFile.exists()) tempFile.delete()
                if (t is CancellationException) throw t
                lastError = t
            } finally {
                conn?.disconnect()
            }
        }
        Result.failure(lastError ?: IllegalStateException("所有镜像线路下载失败，请稍后重试"))
    }

    /**
     * Launches Android's package installer for [apkFile] after verifying packageName matches this app,
     * or opens the "Install unknown apps" settings page on Android 8.0+ if permission hasn't been granted yet.
     */
    fun installDownloadedApk(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || !isValidApkZipHeader(apkFile)) return false
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        }.getOrNull()
        if (archiveInfo != null && archiveInfo.packageName != context.packageName) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settingsIntent) }
            return false
        }
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }

    fun openReleaseInBrowser(context: Context, release: ReleaseUpdateInfo) {
        val candidate = release.htmlUrl.ifBlank { DEFAULT_RELEASES_URL }
        val targetUrl = if (isAllowedDownloadUrl(candidate)) candidate else DEFAULT_RELEASES_URL
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
