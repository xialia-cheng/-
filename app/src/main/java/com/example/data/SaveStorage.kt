package com.example.data

import android.content.Context
import android.util.Base64
import com.example.model.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure local offline persistence using SharedPreferences + portable JSON save code export/import.
 */
class SaveStorage(context: Context) {
    private val prefs = context.getSharedPreferences("douluo_god_king_save", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_RUN_JSON = "active_run_json"
        private const val KEY_ENDLESS_JSON = "active_endless_json"
        private const val KEY_META_JSON = "meta_talents_json"
        private const val KEY_ENDLESS_BEST_CLIMB = "endless_best_climb_meta"
        private const val KEY_ENDLESS_BEST_APEX = "endless_best_apex_meta"
        private const val KEY_AUDIO_MUTED = "audio_muted"
        private const val KEY_AUDIO_BGM_ENABLED = "audio_bgm_enabled"
        private const val KEY_AUDIO_BGM_VOL = "audio_bgm_vol"
        private const val KEY_AUDIO_SFX_VOL = "audio_sfx_vol"
        private const val KEY_AUDIO_STYLE = "audio_style"
    }

    fun getEndlessBestClimb(): Int = prefs.getInt(KEY_ENDLESS_BEST_CLIMB, 0).coerceAtLeast(0)

    fun getEndlessBestApex(): Int = prefs.getInt(KEY_ENDLESS_BEST_APEX, 0).coerceAtLeast(0)

    private fun updateEndlessBestMeta(player: PlayerState?) {
        if (player == null) return
        val prevClimb = getEndlessBestClimb()
        val prevApex = getEndlessBestApex()
        val nextClimb = maxOf(prevClimb, player.endlessBestClimb)
        val nextApex = maxOf(prevApex, player.endlessBestApex)
        if (nextClimb != prevClimb || nextApex != prevApex) {
            prefs.edit()
                .putInt(KEY_ENDLESS_BEST_CLIMB, nextClimb)
                .putInt(KEY_ENDLESS_BEST_APEX, nextApex)
                .apply()
        }
    }

    data class StoredAudioSettings(
        val isMuted: Boolean = false,
        val isBgmEnabled: Boolean = true,
        val bgmVolume: Float = 0.75f,
        val sfxVolume: Float = 0.90f,
        val styleName: String = "XIANXIA_HYBRID"
    )

    fun loadAudioSettings(): StoredAudioSettings = StoredAudioSettings(
        isMuted = prefs.getBoolean(KEY_AUDIO_MUTED, false),
        isBgmEnabled = prefs.getBoolean(KEY_AUDIO_BGM_ENABLED, true),
        bgmVolume = prefs.getFloat(KEY_AUDIO_BGM_VOL, 0.75f).coerceIn(0f, 1f),
        sfxVolume = prefs.getFloat(KEY_AUDIO_SFX_VOL, 0.90f).coerceIn(0f, 1f),
        styleName = prefs.getString(KEY_AUDIO_STYLE, "XIANXIA_HYBRID") ?: "XIANXIA_HYBRID"
    )

    fun saveAudioSettings(
        isMuted: Boolean,
        isBgmEnabled: Boolean,
        bgmVolume: Float,
        sfxVolume: Float,
        styleName: String
    ) {
        prefs.edit()
            .putBoolean(KEY_AUDIO_MUTED, isMuted)
            .putBoolean(KEY_AUDIO_BGM_ENABLED, isBgmEnabled)
            .putFloat(KEY_AUDIO_BGM_VOL, bgmVolume.coerceIn(0f, 1f))
            .putFloat(KEY_AUDIO_SFX_VOL, sfxVolume.coerceIn(0f, 1f))
            .putString(KEY_AUDIO_STYLE, styleName)
            .apply()
    }

    fun hasActiveRun(): Boolean = !prefs.getString(KEY_RUN_JSON, null).isNullOrBlank()

    fun clearActiveRun() {
        prefs.edit().remove(KEY_RUN_JSON).apply()
    }

    fun saveAll(player: PlayerState?, talents: ReincarnationTalents) {
        updateEndlessBestMeta(player)
        val editor = prefs.edit()
        editor.putString(KEY_META_JSON, encodeTalents(talents).toString())
        if (player != null) {
            editor.putString(KEY_RUN_JSON, encodePlayer(player).toString())
        }
        editor.apply()
    }

    fun loadTalents(): ReincarnationTalents {
        val raw = prefs.getString(KEY_META_JSON, null) ?: return ReincarnationTalents()
        return try {
            decodeTalents(JSONObject(raw))
        } catch (_: Throwable) {
            ReincarnationTalents()
        }
    }

    fun loadPlayer(): PlayerState? {
        val raw = prefs.getString(KEY_RUN_JSON, null) ?: return null
        return try {
            decodePlayer(JSONObject(raw))
        } catch (_: Throwable) {
            null
        }
    }

    fun exportSaveCode(player: PlayerState?, talents: ReincarnationTalents): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("talents", encodeTalents(talents))
        if (player != null) {
            root.put("player", encodePlayer(player))
        }
        val jsonBytes = root.toString().toByteArray(Charsets.UTF_8)
        return "DLK1:" + Base64.encodeToString(jsonBytes, Base64.NO_WRAP)
    }

    fun importSaveCode(code: String): Pair<PlayerState?, ReincarnationTalents>? {
        return try {
            val trimmed = code.trim()
            val jsonStr = if (trimmed.startsWith("DLK1:")) {
                String(Base64.decode(trimmed.removePrefix("DLK1:"), Base64.DEFAULT), Charsets.UTF_8)
            } else {
                trimmed
            }
            val root = JSONObject(jsonStr)
            val version = root.optInt("version", 1)
            if (version > 2) return null
            if (!root.has("talents") && !root.has("player")) return null
            if (root.has("talents") && root.optJSONObject("talents") == null) return null
            if (root.has("player") && root.optJSONObject("player") == null) return null
            val talents = root.optJSONObject("talents")?.let { decodeTalents(it) } ?: ReincarnationTalents()
            val player = root.optJSONObject("player")?.let { pj ->
                if (pj.length() == 0) return null
                decodePlayer(pj)
            }
            if (player == null) {
                clearActiveRun()
            }
            saveAll(player, talents)
            player to talents
        } catch (_: Throwable) {
            null
        }
    }

    private fun JSONObject.optFiniteFloat(key: String, default: Float): Float {
        val d = optDouble(key, default.toDouble())
        return if (d.isFinite()) d.toFloat() else default
    }

    private fun encodeTalents(t: ReincarnationTalents): JSONObject = JSONObject().apply {
        put("divinityPoints", t.divinityPoints)
        put("totalGodAscensions", t.totalGodAscensions)
        put("innateBoostLv", t.innateBoostLv)
        put("safeLimitLv", t.safeLimitLv)
        put("startingGoldLv", t.startingGoldLv)
        put("gearResonanceLv", t.gearResonanceLv)
        put("critMasteryLv", t.critMasteryLv)
        put("elemAffinityLv", t.elemAffinityLv)
        put("armorBreakLv", t.armorBreakLv)
        put("soulPoolLv", t.soulPoolLv)
        put("spiritCostCtrlLv", t.spiritCostCtrlLv)
        put("ironBodyLv", t.ironBodyLv)
        put("agilityStepLv", t.agilityStepLv)
        put("fortuneHunterLv", t.fortuneHunterLv)
    }

    private fun decodeTalents(j: JSONObject): ReincarnationTalents = ReincarnationTalents(
        divinityPoints = j.optInt("divinityPoints", 0).coerceAtLeast(0),
        totalGodAscensions = j.optInt("totalGodAscensions", 0).coerceAtLeast(0),
        innateBoostLv = j.optInt("innateBoostLv", 0).coerceIn(0, 3),
        safeLimitLv = j.optInt("safeLimitLv", 0).coerceIn(0, 5),
        startingGoldLv = j.optInt("startingGoldLv", 0).coerceIn(0, 5),
        gearResonanceLv = j.optInt("gearResonanceLv", 0).coerceIn(0, 5),
        critMasteryLv = j.optInt("critMasteryLv", 0).coerceIn(0, 5),
        elemAffinityLv = j.optInt("elemAffinityLv", 0).coerceIn(0, 5),
        armorBreakLv = j.optInt("armorBreakLv", 0).coerceIn(0, 5),
        soulPoolLv = j.optInt("soulPoolLv", 0).coerceIn(0, 5),
        spiritCostCtrlLv = j.optInt("spiritCostCtrlLv", 0).coerceIn(0, 4),
        ironBodyLv = j.optInt("ironBodyLv", 0).coerceIn(0, 5),
        agilityStepLv = j.optInt("agilityStepLv", 0).coerceIn(0, 5),
        fortuneHunterLv = j.optInt("fortuneHunterLv", 0).coerceIn(0, 5)
    )

    private fun encodeSkill(s: SpiritSkill): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("name", s.name)
        put("description", s.description)
        put("element", s.element.name)
        put("multiplier", s.multiplier.toDouble())
        put("mpCost", s.mpCost)
        put("effectType", s.effectType.name)
        put("hitCount", s.hitCount)
        put("statusChance", s.statusChance.toDouble())
        put("shieldPct", s.shieldPct.toDouble())
        put("healPct", s.healPct.toDouble())
        put("armorPenPct", s.armorPenPct.toDouble())
        put("baseName", s.baseName)
    }

    private fun decodeSkill(j: JSONObject): SpiritSkill {
        val nm = j.optString("name", "魂技")
        return SpiritSkill(
            id = j.optString("id", "sk"),
            name = nm,
            description = j.optString("description", ""),
            element = runCatching { ElementType.valueOf(j.getString("element")) }.getOrDefault(ElementType.GRASS),
            multiplier = j.optDouble("multiplier", 1.4).toFloat(),
            mpCost = j.optInt("mpCost", 16),
            effectType = runCatching { SkillEffectType.valueOf(j.getString("effectType")) }.getOrDefault(SkillEffectType.DAMAGE),
            hitCount = j.optInt("hitCount", 1),
            statusChance = j.optDouble("statusChance", 0.0).toFloat(),
            shieldPct = j.optDouble("shieldPct", 0.0).toFloat(),
            healPct = j.optDouble("healPct", 0.0).toFloat(),
            armorPenPct = j.optDouble("armorPenPct", 0.0).toFloat(),
            baseName = j.optString("baseName", nm)
        )
    }

    private fun encodeRing(r: SpiritRing): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("slotIndex", r.slotIndex)
        put("years", r.years)
        put("element", r.element.name)
        r.secondaryElement?.let { put("secondaryElement", it.name) }
        put("sourceBeast", r.sourceBeast)
        put("skill", encodeSkill(r.skill))
        r.bonusSkill?.let { put("bonusSkill", encodeSkill(it)) }
    }

    private fun decodeRing(j: JSONObject): SpiritRing = SpiritRing(
        id = j.optString("id", "ring"),
        slotIndex = j.optInt("slotIndex", 0).coerceIn(0, 8),
        years = j.optInt("years", 100).coerceAtLeast(10),
        element = runCatching { ElementType.valueOf(j.optString("element", "GRASS")) }.getOrDefault(ElementType.GRASS),
        secondaryElement = if (!j.isNull("secondaryElement")) runCatching { ElementType.valueOf(j.getString("secondaryElement")) }.getOrNull() else null,
        sourceBeast = j.optString("sourceBeast", "魂兽"),
        skill = decodeSkill(j.getJSONObject("skill")),
        bonusSkill = j.optJSONObject("bonusSkill")?.let { decodeSkill(it) }
    )

    private fun encodeBone(b: SpiritBone): JSONObject = JSONObject().apply {
        put("id", b.id)
        put("name", b.name)
        put("slot", b.slot.name)
        put("years", b.years)
        put("element", b.element.name)
        put("hpBonus", b.hpBonus)
        put("atkBonus", b.atkBonus)
        put("defBonus", b.defBonus)
        put("spdBonus", b.spdBonus)
        put("critBonus", b.critBonus.toDouble())
        put("dodgeBonus", b.dodgeBonus.toDouble())
        put("skillDmgBonus", b.skillDmgBonus.toDouble())
        put("enhanceLevel", b.enhanceLevel)
        put("blessing", b.blessing)
    }

    private fun decodeBone(j: JSONObject): SpiritBone = SpiritBone(
        id = j.optString("id", "bone"),
        name = j.optString("name", "魂骨"),
        slot = runCatching { BoneSlot.valueOf(j.optString("slot", "HEAD")) }.getOrDefault(BoneSlot.HEAD),
        years = j.optInt("years", 1000).coerceAtLeast(100),
        element = runCatching { ElementType.valueOf(j.optString("element", "METAL")) }.getOrDefault(ElementType.METAL),
        hpBonus = j.optInt("hpBonus", 0).coerceAtLeast(0),
        atkBonus = j.optInt("atkBonus", 0).coerceAtLeast(0),
        defBonus = j.optInt("defBonus", 0).coerceAtLeast(0),
        spdBonus = j.optInt("spdBonus", 0).coerceAtLeast(0),
        critBonus = j.optFiniteFloat("critBonus", 0f).coerceIn(0f, 0.5f),
        dodgeBonus = j.optFiniteFloat("dodgeBonus", 0f).coerceIn(0f, 0.5f),
        skillDmgBonus = j.optFiniteFloat("skillDmgBonus", 0f).coerceIn(0f, 1.5f),
        enhanceLevel = j.optInt("enhanceLevel", 0).coerceIn(0, 15),
        blessing = j.optInt("blessing", 0).coerceIn(0, 100)
    )

    private fun encodeSoulGuide(g: SoulGuide): JSONObject = JSONObject().apply {
        put("id", g.id)
        put("name", g.name)
        put("slot", g.slot.name)
        put("grade", g.grade)
        put("quality", g.quality.name)
        put("atkBonus", g.atkBonus)
        put("defBonus", g.defBonus)
        put("hpBonus", g.hpBonus)
        put("spdBonus", g.spdBonus)
        put("armorPenPct", g.armorPenPct.toDouble())
        put("shieldBoostPct", g.shieldBoostPct.toDouble())
        put("mpRegenPerTurn", g.mpRegenPerTurn)
        put("critBonus", g.critBonus.toDouble())
        put("skillDmgBonus", g.skillDmgBonus.toDouble())
        put("enhanceLevel", g.enhanceLevel)
        put("blessing", g.blessing)
    }

    private fun decodeSoulGuide(j: JSONObject): SoulGuide = SoulGuide(
        id = j.optString("id", "sg"),
        name = j.optString("name", "魂导器"),
        slot = runCatching { SoulGuideSlot.valueOf(j.optString("slot", "ATTACK")) }.getOrDefault(SoulGuideSlot.ATTACK),
        grade = j.optInt("grade", 1).coerceIn(1, 9),
        quality = runCatching { SoulGuideQuality.valueOf(j.optString("quality", "COMMON")) }.getOrDefault(SoulGuideQuality.COMMON),
        atkBonus = j.optInt("atkBonus", 0).coerceAtLeast(0),
        defBonus = j.optInt("defBonus", 0).coerceAtLeast(0),
        hpBonus = j.optInt("hpBonus", 0).coerceAtLeast(0),
        spdBonus = j.optInt("spdBonus", 0).coerceAtLeast(0),
        armorPenPct = j.optFiniteFloat("armorPenPct", 0f).coerceIn(0f, 0.40f),
        shieldBoostPct = j.optFiniteFloat("shieldBoostPct", 0f).coerceIn(0f, 0.90f),
        mpRegenPerTurn = j.optInt("mpRegenPerTurn", 0).coerceAtLeast(0),
        critBonus = j.optFiniteFloat("critBonus", 0f).coerceIn(0f, 0.40f),
        skillDmgBonus = j.optFiniteFloat("skillDmgBonus", 0f).coerceIn(0f, 1.20f),
        enhanceLevel = j.optInt("enhanceLevel", 0).coerceIn(0, 15),
        blessing = j.optInt("blessing", 0).coerceIn(0, 100)
    )

    private fun encodePlayer(p: PlayerState): JSONObject = JSONObject().apply {
        put("martialSoulId", p.martialSoulId)
        put("difficulty", p.difficulty.name)
        put("isEvolved", p.isEvolved)
        p.twinSoulId?.let { put("twinSoulId", it) }
        put("usingTwinSoul", p.usingTwinSoul)
        put("innatePower", p.innatePower)
        put("level", p.level)
        put("exp", p.exp)
        put("maxHp", p.maxHp)
        put("hp", p.hp)
        put("maxMp", p.maxMp)
        put("mp", p.mp)
        put("baseAtk", p.baseAtk)
        put("baseDef", p.baseDef)
        put("baseSpd", p.baseSpd)
        put("baseCrit", p.baseCrit.toDouble())
        put("gold", p.gold)
        put("potions", p.potions)
        put("rings", JSONArray().apply { p.rings.forEach { put(encodeRing(it)) } })
        put("twinRings", JSONArray().apply { p.twinRings.forEach { put(encodeRing(it)) } })
        put("bones", JSONArray().apply { p.bones.values.forEach { put(encodeBone(it)) } })
        put("soulGuides", JSONArray().apply { p.soulGuides.values.forEach { put(encodeSoulGuide(it)) } })
        put("craftForgePity", p.craftForgePity)
        put("craftLegendaryPity", p.craftLegendaryPity)
        p.externalBone?.let { eb ->
            put("externalBone", JSONObject().apply {
                put("id", eb.id)
                put("name", eb.name)
                put("elements", JSONArray().apply { eb.elements.forEach { put(it.name) } })
                put("years", eb.years)
                put("vampPct", eb.vampPct.toDouble())
                put("dodgeBonus", eb.dodgeBonus.toDouble())
                put("bonusDmgPct", eb.bonusDmgPct.toDouble())
                put("passiveDesc", eb.passiveDesc)
            })
        }
        put("heritageYears", p.heritageYears)
        put("absorbLimitBonusPct", p.absorbLimitBonusPct.toDouble())
        put("iceFireHarmonized", p.iceFireHarmonized)
        put("backlashPenaltyPct", p.backlashPenaltyPct.toDouble())
        put("currentStageIndex", p.currentStageIndex)
        put("elitesSlain", p.elitesSlain)
        put("bossesSlain", p.bossesSlain)
        p.godTrialPath?.let { put("godTrialPath", it.name) }
        put("godTrialStage", p.godTrialStage)
        put("ascendedGodKing", p.ascendedGodKing)
        put("phoenixRebirthUsed", p.phoenixRebirthUsed)
        put("seenEventIds", JSONArray().apply { p.seenEventIds.forEach { put(it) } })
        put("defeatedStoryRivals", JSONArray().apply { p.defeatedStoryRivals.forEach { put(it) } })
        p.spiritTool?.let { put("spiritTool", encodeSpiritTool(it)) }
        put("hiddenWeapons", p.hiddenWeapons)
        put("godhood", encodeGodhood(p.godhood))
        put("endlessBestClimb", p.endlessBestClimb)
        put("endlessBestApex", p.endlessBestApex)
        put("slaughterDomainUnlocked", p.slaughterDomainUnlocked)
    }

    private fun decodePlayer(j: JSONObject): PlayerState {
        val soulId = j.optString("martialSoulId", "blue_silver_grass")
        val mainSoul = GameData.soulById(soulId)
        val twinSoulId = if (!j.isNull("twinSoulId")) j.getString("twinSoulId").takeIf { it.isNotBlank() } else null
        val twinSoul = twinSoulId?.let { GameData.soulById(it) }
        val ringsArr = j.optJSONArray("rings") ?: JSONArray()
        val rawRings = (0 until ringsArr.length()).map { decodeRing(ringsArr.getJSONObject(it)) }
        val rings = GameEventsAndSkills.ensureCanonSeventhRingAndDualSkills(
            rings = rawRings,
            activeSoulElement = mainSoul.element,
            activeSoulName = mainSoul.name
        )
        val twinArr = j.optJSONArray("twinRings") ?: JSONArray()
        val rawTwinRings = (0 until twinArr.length()).map { decodeRing(twinArr.getJSONObject(it)) }
        val twinRings = GameEventsAndSkills.ensureCanonSeventhRingAndDualSkills(
            rings = rawTwinRings,
            activeSoulElement = twinSoul?.element ?: mainSoul.element,
            activeSoulName = twinSoul?.name ?: mainSoul.name
        )
        val bonesArr = j.optJSONArray("bones") ?: JSONArray()
        val bonesMap = mutableMapOf<BoneSlot, SpiritBone>()
        for (i in 0 until bonesArr.length()) {
            val b = decodeBone(bonesArr.getJSONObject(i))
            bonesMap[b.slot] = b
        }
        val guidesArr = j.optJSONArray("soulGuides") ?: JSONArray()
        val guidesMap = mutableMapOf<SoulGuideSlot, SoulGuide>()
        for (i in 0 until guidesArr.length()) {
            val g = decodeSoulGuide(guidesArr.getJSONObject(i))
            guidesMap[g.slot] = g
        }
        val extBone = j.optJSONObject("externalBone")?.let { ej ->
            val elArr = ej.optJSONArray("elements") ?: JSONArray()
            val elems = (0 until elArr.length()).mapNotNull { runCatching { ElementType.valueOf(elArr.getString(it)) }.getOrNull() }
            ExternalBone(
                id = ej.optString("id", "ext"),
                name = ej.optString("name", "外附魂骨"),
                elements = elems.ifEmpty { listOf(ElementType.GRASS, ElementType.POISON) },
                years = ej.optInt("years", 500).coerceAtLeast(100),
                vampPct = ej.optFiniteFloat("vampPct", 0.12f).coerceIn(0f, 0.5f),
                dodgeBonus = ej.optFiniteFloat("dodgeBonus", 0.05f).coerceIn(0f, 0.5f),
                bonusDmgPct = ej.optFiniteFloat("bonusDmgPct", 0.10f).coerceIn(0f, 1.5f),
                passiveDesc = ej.optString("passiveDesc", "")
            )
        }
        val seenArr = j.optJSONArray("seenEventIds") ?: JSONArray()
        val seenIds = (0 until seenArr.length()).mapNotNull { seenArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        val rivalsArr = j.optJSONArray("defeatedStoryRivals") ?: JSONArray()
        val defeatedRivals = (0 until rivalsArr.length()).mapNotNull { rivalsArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()

        return PlayerState(
            martialSoulId = soulId,
            difficulty = runCatching { GameDifficulty.valueOf(j.optString("difficulty", "NORMAL")) }.getOrDefault(GameDifficulty.NORMAL),
            isEvolved = j.optBoolean("isEvolved", false),
            twinSoulId = twinSoulId,
            usingTwinSoul = j.optBoolean("usingTwinSoul", false),
            innatePower = j.optInt("innatePower", 9).coerceIn(1, 10),
            level = j.optInt("level", 1).coerceIn(1, 200),
            exp = j.optInt("exp", 0).coerceAtLeast(0),
            maxHp = j.optInt("maxHp", 180).coerceAtLeast(60),
            hp = j.optInt("hp", 180).coerceAtLeast(1),
            maxMp = j.optInt("maxMp", 100).coerceAtLeast(60),
            mp = j.optInt("mp", 100).coerceAtLeast(0),
            baseAtk = j.optInt("baseAtk", 24).coerceAtLeast(10),
            baseDef = j.optInt("baseDef", 14).coerceAtLeast(5),
            baseSpd = j.optInt("baseSpd", 16).coerceAtLeast(5),
            baseCrit = j.optFiniteFloat("baseCrit", 0.12f).coerceIn(0.05f, 0.85f),
            gold = j.optInt("gold", 120).coerceAtLeast(0),
            potions = j.optInt("potions", 3).coerceAtLeast(0),
            rings = rings,
            twinRings = twinRings,
            bones = bonesMap,
            externalBone = extBone,
            soulGuides = guidesMap,
            craftForgePity = j.optInt("craftForgePity", 0).coerceIn(0, 20),
            craftLegendaryPity = j.optInt("craftLegendaryPity", 0).coerceIn(0, 20),
            heritageYears = j.optInt("heritageYears", 0).coerceAtLeast(0),
            absorbLimitBonusPct = j.optFiniteFloat("absorbLimitBonusPct", 0f).coerceIn(0f, 3.0f),
            iceFireHarmonized = j.optBoolean("iceFireHarmonized", false),
            backlashPenaltyPct = j.optFiniteFloat("backlashPenaltyPct", 0f).coerceIn(0f, 0.42f),
            currentStageIndex = j.optInt("currentStageIndex", 0).coerceIn(0, GameData.dungeonStages.lastIndex),
            elitesSlain = j.optInt("elitesSlain", 0).coerceAtLeast(0),
            bossesSlain = j.optInt("bossesSlain", 0).coerceAtLeast(0),
            godTrialPath = if (!j.isNull("godTrialPath")) runCatching { GodTrialPath.valueOf(j.getString("godTrialPath")) }.getOrNull() else null,
            godTrialStage = j.optInt("godTrialStage", 0).coerceIn(0, 9),
            ascendedGodKing = j.optBoolean("ascendedGodKing", false),
            phoenixRebirthUsed = j.optBoolean("phoenixRebirthUsed", false),
            seenEventIds = seenIds,
            defeatedStoryRivals = defeatedRivals,
            spiritTool = j.optJSONObject("spiritTool")?.let { decodeSpiritTool(it) },
            hiddenWeapons = j.optInt("hiddenWeapons", 0).coerceAtLeast(0),
            godhood = j.optJSONObject("godhood")?.let { decodeGodhood(it) } ?: GodhoodState(),
            endlessBestClimb = maxOf(j.optInt("endlessBestClimb", 0).coerceAtLeast(0), getEndlessBestClimb()),
            endlessBestApex = maxOf(j.optInt("endlessBestApex", 0).coerceAtLeast(0), getEndlessBestApex()),
            slaughterDomainUnlocked = j.optBoolean("slaughterDomainUnlocked", false)
        )
    }

    private fun encodeSpiritTool(t: SpiritTool): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("name", t.name)
        put("rarity", t.rarity.name)
        put("enhanceLv", t.enhanceLv)
        put("atkPct", t.atkPct.toDouble())
        put("defPct", t.defPct.toDouble())
        put("critBonus", t.critBonus.toDouble())
        put("skillDmgPct", t.skillDmgPct.toDouble())
    }

    private fun decodeSpiritTool(j: JSONObject): SpiritTool = SpiritTool(
        id = j.optString("id", "tool_saved"),
        name = j.optString("name", "定装魂导器"),
        rarity = runCatching { ToolRarity.valueOf(j.optString("rarity", "RARE")) }.getOrDefault(ToolRarity.RARE),
        enhanceLv = j.optInt("enhanceLv", 0).coerceIn(0, 20),
        atkPct = j.optFiniteFloat("atkPct", 0f).coerceIn(0f, 1.5f),
        defPct = j.optFiniteFloat("defPct", 0f).coerceIn(0f, 1.5f),
        critBonus = j.optFiniteFloat("critBonus", 0f).coerceIn(0f, 0.5f),
        skillDmgPct = j.optFiniteFloat("skillDmgPct", 0f).coerceIn(0f, 1.5f)
    )

    private fun encodeGodhood(g: GodhoodState): JSONObject = JSONObject().apply {
        put("unlocked", g.unlocked)
        put("primaryPosition", g.primaryPosition.name)
        g.secondaryPosition?.let { put("secondaryPosition", it.name) }
        put("unlockedPositions", JSONArray().apply { g.unlockedPositions.forEach { put(it.name) } })
        put("divinePower", g.divinePower)
        put("divineSense", g.divineSense)
        put("positionExp", g.positionExp)
        g.activeDomainPosition?.let { put("activeDomainPosition", it.name) }
        put("domainTurnsLeft", g.domainTurnsLeft)
        put("positionSwapCooldown", g.positionSwapCooldown)
        put("divineSkillCooldown", g.divineSkillCooldown)
        g.superArtifact?.let { put("superArtifact", it.name) }
        put("artifactSkillCounter", g.artifactSkillCounter)
        put("divineRank", g.divineRank.name)
        put("clearedDivineBossIds", JSONArray().apply { g.clearedDivineBossIds.forEach { put(it) } })
        put("claimedRankRewards", JSONArray().apply { g.claimedRankRewards.forEach { put(it) } })
    }

    private fun decodeGodhood(j: JSONObject): GodhoodState {
        val unlocked = j.optBoolean("unlocked", false)
        val posArr = j.optJSONArray("unlockedPositions") ?: JSONArray()
        val unlockedSet = (0 until posArr.length()).mapNotNull {
            runCatching { GodPosition.valueOf(posArr.getString(it)) }.getOrNull()
        }.toSet().ifEmpty { setOf(GodPosition.SEA_GOD, GodPosition.ASURA_GOD) }
        val primary = runCatching { GodPosition.valueOf(j.optString("primaryPosition", "SEA_GOD")) }.getOrDefault(GodPosition.SEA_GOD)
        val secondary = if (!j.isNull("secondaryPosition")) {
            runCatching { GodPosition.valueOf(j.getString("secondaryPosition")) }.getOrNull()
        } else null
        val activeDomain = if (!j.isNull("activeDomainPosition")) {
            runCatching { GodPosition.valueOf(j.getString("activeDomainPosition")) }.getOrNull()
        } else null
        val artifact = if (!j.isNull("superArtifact")) {
            runCatching { SuperArtifact.valueOf(j.getString("superArtifact")) }.getOrNull()
        } else null
        val defaultRank = if (unlocked) DivineRank.TIER_3_GOD else DivineRank.MORTAL
        val decodedRank = runCatching {
            DivineRank.valueOf(j.optString("divineRank", defaultRank.name))
        }.getOrDefault(defaultRank).let {
            if (unlocked && it == DivineRank.MORTAL) DivineRank.TIER_3_GOD else it
        }
        val clearedArr = j.optJSONArray("clearedDivineBossIds") ?: JSONArray()
        val clearedBosses = (0 until clearedArr.length()).mapNotNull { clearedArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        val claimedArr = j.optJSONArray("claimedRankRewards") ?: JSONArray()
        val claimedRewards = (0 until claimedArr.length()).mapNotNull { claimedArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        return GodhoodState(
            unlocked = unlocked,
            primaryPosition = primary,
            secondaryPosition = secondary,
            unlockedPositions = unlockedSet,
            divinePower = j.optInt("divinePower", 0).coerceIn(0, 100),
            divineSense = j.optInt("divineSense", 100).coerceIn(0, 9999),
            positionExp = j.optInt("positionExp", 0).coerceAtLeast(0),
            activeDomainPosition = activeDomain,
            domainTurnsLeft = j.optInt("domainTurnsLeft", 0).coerceAtLeast(0),
            positionSwapCooldown = j.optInt("positionSwapCooldown", 0).coerceAtLeast(0),
            divineSkillCooldown = j.optInt("divineSkillCooldown", 0).coerceAtLeast(0),
            superArtifact = artifact,
            artifactSkillCounter = j.optInt("artifactSkillCounter", 0).coerceAtLeast(0),
            divineRank = decodedRank,
            clearedDivineBossIds = clearedBosses,
            claimedRankRewards = claimedRewards
        )
    }

    private fun encodeBlessing(b: AbyssBlessing): JSONObject = JSONObject().apply {
        put("id", b.id)
        put("name", b.name)
        put("desc", b.desc)
        put("atkPct", b.atkPct.toDouble())
        put("defPct", b.defPct.toDouble())
        put("maxHpPct", b.maxHpPct.toDouble())
        put("critBonus", b.critBonus.toDouble())
        put("skillDmgPct", b.skillDmgPct.toDouble())
        put("mpCostReducePct", b.mpCostReducePct.toDouble())
        put("divineGainBonus", b.divineGainBonus)
    }

    private fun decodeBlessing(j: JSONObject): AbyssBlessing = AbyssBlessing(
        id = j.optString("id", "bl_unknown"),
        name = j.optString("name", "深渊赐福"),
        desc = j.optString("desc", ""),
        atkPct = j.optFiniteFloat("atkPct", 0f),
        defPct = j.optFiniteFloat("defPct", 0f),
        maxHpPct = j.optFiniteFloat("maxHpPct", 0f),
        critBonus = j.optFiniteFloat("critBonus", 0f),
        skillDmgPct = j.optFiniteFloat("skillDmgPct", 0f),
        mpCostReducePct = j.optFiniteFloat("mpCostReducePct", 0f),
        divineGainBonus = j.optInt("divineGainBonus", 0)
    )

    private fun encodeEndlessRun(e: EndlessRunState): JSONObject = JSONObject().apply {
        put("active", e.active)
        put("modeType", e.modeType.name)
        put("currentFloor", e.currentFloor)
        put("bestFloorThisRun", e.bestFloorThisRun)
        put("abyssScore", e.abyssScore)
        put("activeAffixes", JSONArray().apply { e.activeAffixes.forEach { put(it.name) } })
        put("blessings", JSONArray().apply { e.blessings.forEach { put(encodeBlessing(it)) } })
        put("pendingBlessingChoices", JSONArray().apply { e.pendingBlessingChoices.forEach { put(encodeBlessing(it)) } })
        put("restShopAvailable", e.restShopAvailable)
        put("restHealedThisFloor", e.restHealedThisFloor)
        put("restForgedThisFloor", e.restForgedThisFloor)
        put("eventExploredThisFloor", e.eventExploredThisFloor)
        put("pendingWaveCount", e.pendingWaveCount)
        put("foresightFloorsLeft", e.foresightFloorsLeft)
        put("xiaobaiAssistFloors", e.xiaobaiAssistFloors)
        put("bijiRegenFloors", e.bijiRegenFloors)
        put("affixImmuneFloors", e.affixImmuneFloors)
        put("bloodyMaryFloors", e.bloodyMaryFloors)
        put("nineTreasureScrollFloors", e.nineTreasureScrollFloors)
        put("asuraTempSwordFloors", e.asuraTempSwordFloors)
        put("reviveTalismanActive", e.reviveTalismanActive)
        put("godRuleAtkBonus", e.godRuleAtkBonus.toDouble())
        put("godRuleDefBonus", e.godRuleDefBonus.toDouble())
        put("godRuleTakenDmgMult", e.godRuleTakenDmgMult.toDouble())
        put("godRuleHealShieldBonus", e.godRuleHealShieldBonus.toDouble())
        put("goldenTridentPassive", e.goldenTridentPassive)
        put("rakshasaPactActive", e.rakshasaPactActive)
        put("crystalDragonUsedCount", e.crystalDragonUsedCount)
        put("purifiedAffixCount", e.purifiedAffixCount)
        put("seenEndlessEventIds", JSONArray().apply { e.seenEndlessEventIds.forEach { put(it) } })
    }

    private fun decodeEndlessRun(j: JSONObject): EndlessRunState {
        val affArr = j.optJSONArray("activeAffixes") ?: JSONArray()
        val affixes = (0 until affArr.length()).mapNotNull {
            runCatching { AbyssAffix.valueOf(affArr.getString(it)) }.getOrNull()
        }
        val blArr = j.optJSONArray("blessings") ?: JSONArray()
        val blessings = (0 until blArr.length()).mapNotNull { idx ->
            blArr.optJSONObject(idx)?.let { decodeBlessing(it) }
        }
        val pendArr = j.optJSONArray("pendingBlessingChoices") ?: JSONArray()
        val pending = (0 until pendArr.length()).mapNotNull { idx ->
            pendArr.optJSONObject(idx)?.let { decodeBlessing(it) }
        }
        val seenArr = j.optJSONArray("seenEndlessEventIds") ?: JSONArray()
        val seen = (0 until seenArr.length()).mapNotNull { seenArr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        return EndlessRunState(
            active = j.optBoolean("active", false),
            modeType = runCatching { EndlessModeType.valueOf(j.optString("modeType", "ROGUELIKE_CLIMB")) }.getOrDefault(EndlessModeType.ROGUELIKE_CLIMB),
            currentFloor = j.optInt("currentFloor", 1).coerceAtLeast(1),
            bestFloorThisRun = j.optInt("bestFloorThisRun", 0).coerceAtLeast(0),
            abyssScore = j.optInt("abyssScore", 0).coerceAtLeast(0),
            activeAffixes = affixes,
            blessings = blessings,
            pendingBlessingChoices = pending,
            restShopAvailable = j.optBoolean("restShopAvailable", false),
            restHealedThisFloor = j.optBoolean("restHealedThisFloor", false),
            restForgedThisFloor = j.optBoolean("restForgedThisFloor", false),
            eventExploredThisFloor = j.optBoolean("eventExploredThisFloor", false),
            pendingWaveCount = j.optInt("pendingWaveCount", 0).coerceAtLeast(0),
            foresightFloorsLeft = j.optInt("foresightFloorsLeft", 0).coerceAtLeast(0),
            xiaobaiAssistFloors = j.optInt("xiaobaiAssistFloors", 0).coerceAtLeast(0),
            bijiRegenFloors = j.optInt("bijiRegenFloors", 0).coerceAtLeast(0),
            affixImmuneFloors = j.optInt("affixImmuneFloors", 0).coerceAtLeast(0),
            bloodyMaryFloors = j.optInt("bloodyMaryFloors", 0).coerceAtLeast(0),
            nineTreasureScrollFloors = j.optInt("nineTreasureScrollFloors", 0).coerceAtLeast(0),
            asuraTempSwordFloors = j.optInt("asuraTempSwordFloors", 0).coerceAtLeast(0),
            reviveTalismanActive = j.optBoolean("reviveTalismanActive", false),
            godRuleAtkBonus = j.optFiniteFloat("godRuleAtkBonus", 0f),
            godRuleDefBonus = j.optFiniteFloat("godRuleDefBonus", 0f),
            godRuleTakenDmgMult = j.optFiniteFloat("godRuleTakenDmgMult", 1f).coerceIn(0.4f, 2.0f),
            godRuleHealShieldBonus = j.optFiniteFloat("godRuleHealShieldBonus", 0f),
            goldenTridentPassive = j.optBoolean("goldenTridentPassive", false),
            rakshasaPactActive = j.optBoolean("rakshasaPactActive", false),
            crystalDragonUsedCount = j.optInt("crystalDragonUsedCount", 0).coerceAtLeast(0),
            purifiedAffixCount = j.optInt("purifiedAffixCount", 0).coerceAtLeast(0),
            seenEndlessEventIds = seen
        )
    }

    fun saveEndlessRun(player: PlayerState, endless: EndlessRunState) {
        updateEndlessBestMeta(player)
        val root = JSONObject().apply {
            put("version", 10)
            put("player", encodePlayer(player))
            put("endless", encodeEndlessRun(endless))
        }
        prefs.edit().putString(KEY_ENDLESS_JSON, root.toString()).apply()
    }

    fun loadEndlessRun(): Pair<PlayerState, EndlessRunState>? {
        val raw = prefs.getString(KEY_ENDLESS_JSON, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val pj = root.optJSONObject("player") ?: return@runCatching null
            val ej = root.optJSONObject("endless") ?: return@runCatching null
            val player = decodePlayer(pj)
            val endless = decodeEndlessRun(ej)
            if (!endless.active) null else (player to endless)
        }.getOrNull()
    }

    fun hasActiveEndlessRun(): Boolean = loadEndlessRun() != null

    fun clearEndlessRun() {
        prefs.edit().remove(KEY_ENDLESS_JSON).apply()
    }
}
