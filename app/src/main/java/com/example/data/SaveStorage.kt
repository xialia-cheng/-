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
        private const val KEY_META_JSON = "meta_talents_json"
    }

    fun hasActiveRun(): Boolean = !prefs.getString(KEY_RUN_JSON, null).isNullOrBlank()

    fun clearActiveRun() {
        prefs.edit().remove(KEY_RUN_JSON).apply()
    }

    fun saveAll(player: PlayerState?, talents: ReincarnationTalents) {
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
            val talents = if (root.has("talents")) decodeTalents(root.getJSONObject("talents")) else ReincarnationTalents()
            val player = if (root.has("player")) decodePlayer(root.getJSONObject("player")) else null
            saveAll(player, talents)
            player to talents
        } catch (_: Throwable) {
            null
        }
    }

    private fun encodeTalents(t: ReincarnationTalents): JSONObject = JSONObject().apply {
        put("divinityPoints", t.divinityPoints)
        put("totalGodAscensions", t.totalGodAscensions)
        put("innateBoostLv", t.innateBoostLv)
        put("safeLimitLv", t.safeLimitLv)
        put("startingGoldLv", t.startingGoldLv)
        put("gearResonanceLv", t.gearResonanceLv)
        put("critMasteryLv", t.critMasteryLv)
    }

    private fun decodeTalents(j: JSONObject): ReincarnationTalents = ReincarnationTalents(
        divinityPoints = j.optInt("divinityPoints", 0),
        totalGodAscensions = j.optInt("totalGodAscensions", 0),
        innateBoostLv = j.optInt("innateBoostLv", 0),
        safeLimitLv = j.optInt("safeLimitLv", 0),
        startingGoldLv = j.optInt("startingGoldLv", 0),
        gearResonanceLv = j.optInt("gearResonanceLv", 0),
        critMasteryLv = j.optInt("critMasteryLv", 0)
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
        slotIndex = j.optInt("slotIndex", 0),
        years = j.optInt("years", 100),
        element = runCatching { ElementType.valueOf(j.getString("element")) }.getOrDefault(ElementType.GRASS),
        secondaryElement = if (j.has("secondaryElement")) runCatching { ElementType.valueOf(j.getString("secondaryElement")) }.getOrNull() else null,
        sourceBeast = j.optString("sourceBeast", "魂兽"),
        skill = decodeSkill(j.getJSONObject("skill")),
        bonusSkill = if (j.has("bonusSkill")) decodeSkill(j.getJSONObject("bonusSkill")) else null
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
    }

    private fun decodeBone(j: JSONObject): SpiritBone = SpiritBone(
        id = j.optString("id", "bone"),
        name = j.optString("name", "魂骨"),
        slot = runCatching { BoneSlot.valueOf(j.getString("slot")) }.getOrDefault(BoneSlot.HEAD),
        years = j.optInt("years", 1000),
        element = runCatching { ElementType.valueOf(j.getString("element")) }.getOrDefault(ElementType.METAL),
        hpBonus = j.optInt("hpBonus", 0),
        atkBonus = j.optInt("atkBonus", 0),
        defBonus = j.optInt("defBonus", 0),
        spdBonus = j.optInt("spdBonus", 0),
        critBonus = j.optDouble("critBonus", 0.0).toFloat(),
        dodgeBonus = j.optDouble("dodgeBonus", 0.0).toFloat(),
        skillDmgBonus = j.optDouble("skillDmgBonus", 0.0).toFloat()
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
    }

    private fun decodePlayer(j: JSONObject): PlayerState {
        val ringsArr = j.optJSONArray("rings") ?: JSONArray()
        val rings = (0 until ringsArr.length()).map { decodeRing(ringsArr.getJSONObject(it)) }
        val twinArr = j.optJSONArray("twinRings") ?: JSONArray()
        val twinRings = (0 until twinArr.length()).map { decodeRing(twinArr.getJSONObject(it)) }
        val bonesArr = j.optJSONArray("bones") ?: JSONArray()
        val bonesMap = mutableMapOf<BoneSlot, SpiritBone>()
        for (i in 0 until bonesArr.length()) {
            val b = decodeBone(bonesArr.getJSONObject(i))
            bonesMap[b.slot] = b
        }
        val extBone = if (j.has("externalBone")) {
            val ej = j.getJSONObject("externalBone")
            val elArr = ej.optJSONArray("elements") ?: JSONArray()
            val elems = (0 until elArr.length()).mapNotNull { runCatching { ElementType.valueOf(elArr.getString(it)) }.getOrNull() }
            ExternalBone(
                id = ej.optString("id", "ext"),
                name = ej.optString("name", "外附魂骨"),
                elements = elems.ifEmpty { listOf(ElementType.GRASS, ElementType.POISON) },
                years = ej.optInt("years", 500),
                vampPct = ej.optDouble("vampPct", 0.12).toFloat(),
                dodgeBonus = ej.optDouble("dodgeBonus", 0.05).toFloat(),
                bonusDmgPct = ej.optDouble("bonusDmgPct", 0.10).toFloat(),
                passiveDesc = ej.optString("passiveDesc", "")
            )
        } else null

        return PlayerState(
            martialSoulId = j.optString("martialSoulId", "blue_silver_grass"),
            difficulty = runCatching { GameDifficulty.valueOf(j.optString("difficulty", "NORMAL")) }.getOrDefault(GameDifficulty.NORMAL),
            isEvolved = j.optBoolean("isEvolved", false),
            twinSoulId = if (j.has("twinSoulId")) j.getString("twinSoulId") else null,
            usingTwinSoul = j.optBoolean("usingTwinSoul", false),
            innatePower = j.optInt("innatePower", 9),
            level = j.optInt("level", 1),
            exp = j.optInt("exp", 0),
            maxHp = j.optInt("maxHp", 190),
            hp = j.optInt("hp", 190),
            maxMp = j.optInt("maxMp", 100),
            mp = j.optInt("mp", 100),
            baseAtk = j.optInt("baseAtk", 24),
            baseDef = j.optInt("baseDef", 14),
            baseSpd = j.optInt("baseSpd", 16),
            baseCrit = j.optDouble("baseCrit", 0.12).toFloat(),
            gold = j.optInt("gold", 120),
            potions = j.optInt("potions", 3),
            rings = rings,
            twinRings = twinRings,
            bones = bonesMap,
            externalBone = extBone,
            heritageYears = j.optInt("heritageYears", 0),
            absorbLimitBonusPct = j.optDouble("absorbLimitBonusPct", 0.0).toFloat(),
            iceFireHarmonized = j.optBoolean("iceFireHarmonized", false),
            backlashPenaltyPct = j.optDouble("backlashPenaltyPct", 0.0).toFloat(),
            currentStageIndex = j.optInt("currentStageIndex", 0),
            elitesSlain = j.optInt("elitesSlain", 0),
            bossesSlain = j.optInt("bossesSlain", 0),
            godTrialPath = if (j.has("godTrialPath")) runCatching { GodTrialPath.valueOf(j.getString("godTrialPath")) }.getOrNull() else null,
            godTrialStage = j.optInt("godTrialStage", 0),
            ascendedGodKing = j.optBoolean("ascendedGodKing", false)
        )
    }
}
