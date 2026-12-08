package com.example.engine

import com.example.model.BoneSlot
import com.example.model.SoulGuide
import com.example.model.SoulGuideQuality
import com.example.model.SoulGuideSlot
import com.example.model.SpiritBone
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

data class EffectiveBoneStats(
    val hp: Int,
    val atk: Int,
    val def: Int,
    val spd: Int,
    val crit: Float,
    val dodge: Float,
    val skillDmg: Float
)

data class EffectiveSoulGuideStats(
    val atk: Int,
    val def: Int,
    val hp: Int,
    val spd: Int,
    val armorPenPct: Float,
    val shieldBoostPct: Float,
    val mpRegenPerTurn: Int,
    val crit: Float,
    val skillDmg: Float
)

data class EnhanceOutcome(
    val succeeded: Boolean,
    val guaranteedByPity: Boolean,
    val cost: Int,
    val effectiveChancePct: Int,
    val newLevel: Int,
    val newBlessing: Int
)

/**
 * Pure domain engine for the Soul Guide (魂导器) equipment system and Craftsman (工匠) enhancement & forging.
 *
 * Key design invariants:
 * - Enhancement stat gain per gold spent is strictly proportional (no late-game diminishing flat returns).
 * - Failure NEVER destroys or downgrades an item; it accumulates Craftsman Blessing up to 100% guaranteed pity.
 * - Enhancing Spirit Bones or Soul Guides ONLY boosts player/equipment stats and NEVER modifies Spirit Ring
 *   base skill damage multipliers or MP costs.
 */
object CraftsmanAndGearEngine {

    const val MAX_ENHANCE_LEVEL = 10
    const val BLESSING_MAX = 100
    const val EPIC_PITY_THRESHOLD = 5
    const val LEGENDARY_PITY_THRESHOLD = 10

    // Base gold cost per enhancement step (index = current enhanceLevel 0..9 -> upgrading to 1..10)
    private val baseStepGoldCosts = intArrayOf(
        70,   // +0 -> +1
        95,   // +1 -> +2
        125,  // +2 -> +3
        160,  // +3 -> +4
        200,  // +4 -> +5
        260,  // +5 -> +6
        330,  // +6 -> +7
        410,  // +7 -> +8
        510,  // +8 -> +9
        630   // +9 -> +10
    )

    // Tiered success rates (%) for target level 1..10 (+1..+5 guaranteed 100%)
    private val baseSuccessRates = intArrayOf(
        100, // +1
        100, // +2
        100, // +3
        100, // +4
        100, // +5
        72,  // +6
        64,  // +7
        56,  // +8
        48,  // +9
        42   // +10
    )

    /**
     * Cumulative flat-stat bonus multiplier for a given enhance level (0..10, smoothly preserving legacy 11..15).
     * Each step adds `baseStepGoldCosts[lv] / 2250f`, making every step's stat gain strictly
     * proportional to its gold cost. Sample totals: +0 = 1.00x, +5 = 1.29x, +10 = 2.24x.
     */
    fun flatEnhanceMultiplier(enhanceLevel: Int): Float {
        val safe = enhanceLevel.coerceAtLeast(0)
        val clamped = safe.coerceAtMost(MAX_ENHANCE_LEVEL)
        var bonus = 0f
        for (i in 0 until clamped) {
            bonus += baseStepGoldCosts[i] / 2250f
        }
        val legacyExtra = (safe.coerceAtMost(15) - MAX_ENHANCE_LEVEL).coerceAtLeast(0) * 0.08f
        return 1f + bonus + legacyExtra
    }

    /**
     * Cumulative percentage-affix bonus multiplier for crit / armorPen / shieldBoost / skillDmg.
     * Strictly proportional to step cost as well. Sample totals: +0 = 1.00x, +5 = 1.14x, +10 = 1.61x.
     */
    fun pctEnhanceMultiplier(enhanceLevel: Int): Float {
        val safe = enhanceLevel.coerceAtLeast(0)
        val clamped = safe.coerceAtMost(MAX_ENHANCE_LEVEL)
        var bonus = 0f
        for (i in 0 until clamped) {
            bonus += baseStepGoldCosts[i] / 4600f
        }
        val legacyExtra = (safe.coerceAtMost(15) - MAX_ENHANCE_LEVEL).coerceAtLeast(0) * 0.04f
        return 1f + bonus + legacyExtra
    }

    /** Incremental flat-multiplier delta gained when upgrading from [currentLevel] to [currentLevel + 1]. */
    fun stepFlatDeltaRatio(currentLevel: Int): Float {
        if (currentLevel !in 0 until MAX_ENHANCE_LEVEL) return 0f
        return baseStepGoldCosts[currentLevel] / 2250f
    }

    fun boneEnhanceCost(bone: SpiritBone): Int {
        if (bone.enhanceLevel >= MAX_ENHANCE_LEVEL) return 0
        val safeLv = bone.enhanceLevel.coerceAtLeast(0)
        val tierWeight = 0.72f + (bone.years / 35_000f).coerceIn(0f, 1.55f)
        return (baseStepGoldCosts[safeLv] * tierWeight).roundToInt().coerceAtLeast(35)
    }

    fun soulGuideEnhanceCost(guide: SoulGuide): Int {
        if (guide.enhanceLevel >= MAX_ENHANCE_LEVEL) return 0
        val safeLv = guide.enhanceLevel.coerceAtLeast(0)
        val gradeWeight = 0.62f + guide.grade * 0.16f
        val qualityWeight = when (guide.quality) {
            SoulGuideQuality.COMMON -> 0.85f
            SoulGuideQuality.RARE -> 1.00f
            SoulGuideQuality.EPIC -> 1.16f
            SoulGuideQuality.LEGENDARY -> 1.32f
        }
        return (baseStepGoldCosts[safeLv] * gradeWeight * qualityWeight).roundToInt().coerceAtLeast(35)
    }

    fun baseSuccessRatePct(currentLevel: Int): Int {
        if (currentLevel !in 0 until MAX_ENHANCE_LEVEL) return 0
        return baseSuccessRates[currentLevel]
    }

    fun effectiveSuccessRatePct(currentLevel: Int, blessing: Int): Int {
        if (currentLevel !in 0 until MAX_ENHANCE_LEVEL) return 0
        if (blessing >= BLESSING_MAX) return 100
        val base = baseSuccessRates[currentLevel]
        if (base >= 100) return 100
        val blessingBonus = (blessing.coerceIn(0, BLESSING_MAX) * 0.25f).roundToInt()
        return (base + blessingBonus).coerceAtMost(99)
    }

    fun blessingGainOnFailure(currentLevel: Int): Int = when {
        currentLevel < 5 -> 50
        else -> 50 // +6..+10: 2 failures guarantee 100% pity
    }

    fun attemptEnhance(
        currentLevel: Int,
        currentBlessing: Int,
        cost: Int,
        rollPct: Int = Random.nextInt(1, 101)
    ): EnhanceOutcome {
        if (currentLevel >= MAX_ENHANCE_LEVEL) {
            return EnhanceOutcome(
                succeeded = false,
                guaranteedByPity = false,
                cost = 0,
                effectiveChancePct = 0,
                newLevel = currentLevel,
                newBlessing = currentBlessing
            )
        }
        val safeLevel = currentLevel.coerceAtLeast(0)
        val guaranteed = currentBlessing >= BLESSING_MAX
        val chance = effectiveSuccessRatePct(safeLevel, currentBlessing)
        val succeeded = guaranteed || rollPct <= chance
        return if (succeeded) {
            EnhanceOutcome(
                succeeded = true,
                guaranteedByPity = guaranteed,
                cost = cost,
                effectiveChancePct = chance,
                newLevel = (safeLevel + 1).coerceAtMost(MAX_ENHANCE_LEVEL),
                newBlessing = 0
            )
        } else {
            EnhanceOutcome(
                succeeded = false,
                guaranteedByPity = false,
                cost = cost,
                effectiveChancePct = chance,
                newLevel = safeLevel, // Never downgrades or destroys!
                newBlessing = (currentBlessing + blessingGainOnFailure(safeLevel)).coerceAtMost(BLESSING_MAX)
            )
        }
    }

    /** Compute effective Spirit Bone stats at its current (or previewed) enhancement level. */
    fun effectiveBoneStats(bone: SpiritBone, levelOverride: Int = bone.enhanceLevel): EffectiveBoneStats {
        val fm = flatEnhanceMultiplier(levelOverride)
        val pm = pctEnhanceMultiplier(levelOverride)
        return EffectiveBoneStats(
            hp = if (bone.hpBonus > 0) (bone.hpBonus * fm).roundToInt() else 0,
            atk = if (bone.atkBonus > 0) (bone.atkBonus * fm).roundToInt() else 0,
            def = if (bone.defBonus > 0) (bone.defBonus * fm).roundToInt() else 0,
            spd = if (bone.spdBonus > 0) (bone.spdBonus * (1f + (fm - 1f) * 0.45f)).roundToInt() else 0,
            crit = if (bone.critBonus > 0f) (bone.critBonus * pm).coerceAtMost(0.35f) else 0f,
            dodge = if (bone.dodgeBonus > 0f) (bone.dodgeBonus * pm).coerceAtMost(0.35f) else 0f,
            skillDmg = if (bone.skillDmgBonus > 0f) (bone.skillDmgBonus * pm).coerceAtMost(1.20f) else 0f
        )
    }

    /** Compute effective Soul Guide stats at its current (or previewed) enhancement level. */
    fun effectiveSoulGuideStats(guide: SoulGuide, levelOverride: Int = guide.enhanceLevel): EffectiveSoulGuideStats {
        val fm = flatEnhanceMultiplier(levelOverride)
        val pm = pctEnhanceMultiplier(levelOverride)
        return EffectiveSoulGuideStats(
            atk = if (guide.atkBonus > 0) (guide.atkBonus * fm).roundToInt() else 0,
            def = if (guide.defBonus > 0) (guide.defBonus * fm).roundToInt() else 0,
            hp = if (guide.hpBonus > 0) (guide.hpBonus * fm).roundToInt() else 0,
            spd = if (guide.spdBonus > 0) (guide.spdBonus * (1f + (fm - 1f) * 0.45f)).roundToInt() else 0,
            armorPenPct = if (guide.armorPenPct > 0f) (guide.armorPenPct * pm).coerceAtMost(0.32f) else 0f,
            shieldBoostPct = if (guide.shieldBoostPct > 0f) (guide.shieldBoostPct * pm).coerceAtMost(0.60f) else 0f,
            mpRegenPerTurn = if (guide.mpRegenPerTurn > 0) (guide.mpRegenPerTurn * (1f + (fm - 1f) * 0.40f)).roundToInt() else 0,
            crit = if (guide.critBonus > 0f) (guide.critBonus * pm).coerceAtMost(0.28f) else 0f,
            skillDmg = if (guide.skillDmgBonus > 0f) (guide.skillDmgBonus * pm).coerceAtMost(0.95f) else 0f
        )
    }

    fun forgeGoldCost(stageIndex: Int): Int = 130 + stageIndex.coerceIn(0, 6) * 95

    /** Roll Soul Guide quality using public weights plus Epic (5) and Legendary (10) pity guarantees. */
    fun rollForgeQuality(
        epicPityCount: Int,
        legendaryPityCount: Int,
        roll0To99: Int = Random.nextInt(100)
    ): Pair<SoulGuideQuality, Pair<Int, Int>> {
        val quality = when {
            legendaryPityCount >= LEGENDARY_PITY_THRESHOLD - 1 -> SoulGuideQuality.LEGENDARY
            epicPityCount >= EPIC_PITY_THRESHOLD - 1 -> {
                if (roll0To99 < 22) SoulGuideQuality.LEGENDARY else SoulGuideQuality.EPIC
            }
            else -> {
                var acc = 0
                var picked = SoulGuideQuality.COMMON
                for (q in SoulGuideQuality.entries) {
                    acc += q.forgeWeight
                    if (roll0To99 < acc) {
                        picked = q
                        break
                    }
                }
                picked
            }
        }
        val nextEpicPity = if (quality == SoulGuideQuality.EPIC || quality == SoulGuideQuality.LEGENDARY) 0 else epicPityCount + 1
        val nextLegPity = if (quality == SoulGuideQuality.LEGENDARY) 0 else legendaryPityCount + 1
        return quality to (nextEpicPity to nextLegPity)
    }

    /** Power score used to compare Soul Guide effective strength (or unenhanced base when levelOverride = 0). */
    fun soulGuidePowerScore(guide: SoulGuide, levelOverride: Int = guide.enhanceLevel): Int {
        val s = effectiveSoulGuideStats(guide, levelOverride)
        return s.atk * 4 + s.def * 4 + s.hp + s.spd * 18 +
            (s.armorPenPct * 2200).roundToInt() +
            (s.shieldBoostPct * 1600).roundToInt() +
            s.mpRegenPerTurn * 16 +
            (s.crit * 2600).roundToInt() +
            (s.skillDmg * 1800).roundToInt()
    }

    /** Unenhanced (+0) base power score so high-quality drops never get auto-salvaged by a +10 starter item. */
    fun soulGuideBasePowerScore(guide: SoulGuide): Int = soulGuidePowerScore(guide, levelOverride = 0)

    fun bonePowerScore(bone: SpiritBone, levelOverride: Int = bone.enhanceLevel): Int {
        val s = effectiveBoneStats(bone, levelOverride)
        return s.atk * 4 + s.def * 4 + s.hp + s.spd * 18 +
            (s.crit * 2600).roundToInt() +
            (s.dodge * 2200).roundToInt() +
            (s.skillDmg * 1800).roundToInt()
    }

    /** Unenhanced (+0) base power score for Spirit Bones. */
    fun boneBasePowerScore(bone: SpiritBone): Int = bonePowerScore(bone, levelOverride = 0)

    /** 100% lossless enhancement & blessing inheritance when upgrading an occupied bone slot. */
    fun inheritBoneEnhancement(newBone: SpiritBone, existing: SpiritBone?): SpiritBone {
        if (existing == null) return newBone
        return newBone.copy(
            enhanceLevel = maxOf(existing.enhanceLevel, newBone.enhanceLevel).coerceAtLeast(0),
            blessing = existing.blessing.coerceIn(0, BLESSING_MAX)
        )
    }

    /** 100% lossless enhancement & blessing inheritance when upgrading an occupied Soul Guide slot. */
    fun inheritSoulGuideEnhancement(newGuide: SoulGuide, existing: SoulGuide?): SoulGuide {
        if (existing == null) return newGuide
        return newGuide.copy(
            enhanceLevel = maxOf(existing.enhanceLevel, newGuide.enhanceLevel).coerceAtLeast(0),
            blessing = existing.blessing.coerceIn(0, BLESSING_MAX)
        )
    }

    private val attackNames = listOf("连发诸葛神弩", "烈阳定装炮", "审判之刃", "破军射线管", "龙吟星辰炮", "弑神湮灭炮")
    private val defenseNames = listOf("玄龟护身障", "苍穹无敌罩", "星光圣盾核", "极光金钟罩", "不朽御神壁", "瀚海乾坤盾")
    private val supportNames = listOf("高阶魂力奶瓶", "聚灵储能核心", "碧波回蓝瓶", "圣泉虹吸核", "日月潮汐核心", "永恒神源瓶")
    private val specialNames = listOf("疾风飞行推进器", "虚空洞察之眼", "灵犀破界仪", "星轨跃迁环", "时空感知罗盘", "神王星域仪")

    fun generateSoulGuide(
        stageIndex: Int,
        slotOverride: SoulGuideSlot? = null,
        qualityOverride: SoulGuideQuality? = null,
        rng: Random = Random.Default
    ): SoulGuide {
        val clampedStage = stageIndex.coerceIn(0, 6)
        val slot = slotOverride ?: SoulGuideSlot.entries[rng.nextInt(SoulGuideSlot.entries.size)]
        val minGrade = (clampedStage + 1).coerceIn(1, 8)
        val maxGrade = (clampedStage + 3).coerceIn(minGrade, 9)
        val grade = rng.nextInt(minGrade, maxGrade + 1)

        val quality = qualityOverride ?: run {
            val roll = rng.nextInt(100)
            when {
                roll < 5 + clampedStage * 2 -> SoulGuideQuality.LEGENDARY
                roll < 22 + clampedStage * 4 -> SoulGuideQuality.EPIC
                roll < 58 -> SoulGuideQuality.RARE
                else -> SoulGuideQuality.COMMON
            }
        }

        // Dampened grade curve calibrated against rebalanced base stats (prevents 40x flat runaway)
        val gradeScale = grade.toFloat().pow(1.22f)
        val qMult = quality.statMultiplier
        val power = gradeScale * qMult
        val rollSub = rng.nextFloat()

        var atk = 0
        var def = 0
        var hp = 0
        var spd = 0
        var armorPen = 0f
        var shieldBoost = 0f
        var mpRegen = 0
        var crit = 0f
        var skillDmg = 0f

        when (slot) {
            SoulGuideSlot.ATTACK -> {
                atk = (22f * power).roundToInt().coerceAtLeast(18)
                armorPen = (0.03f + grade * 0.011f) * (0.85f + qMult * 0.25f)
                if (rollSub < 0.55f) {
                    crit = ((0.025f + grade * 0.006f) * (0.8f + qMult * 0.25f)).coerceAtMost(0.16f)
                } else {
                    skillDmg = ((0.06f + grade * 0.022f) * (0.8f + qMult * 0.28f)).coerceAtMost(0.45f)
                }
            }
            SoulGuideSlot.DEFENSE -> {
                def = (18f * power).roundToInt().coerceAtLeast(15)
                hp = (95f * power).roundToInt().coerceAtLeast(85)
                shieldBoost = ((0.06f + grade * 0.022f) * (0.85f + qMult * 0.20f)).coerceAtMost(0.38f)
            }
            SoulGuideSlot.SUPPORT -> {
                mpRegen = (6f + grade * 3.8f * qMult).roundToInt().coerceAtLeast(8)
                hp = (65f * power).roundToInt().coerceAtLeast(60)
                if (rollSub < 0.50f) {
                    skillDmg = ((0.05f + grade * 0.020f) * (0.8f + qMult * 0.25f)).coerceAtMost(0.40f)
                } else {
                    def = (12f * power).roundToInt().coerceAtLeast(10)
                }
            }
            SoulGuideSlot.SPECIAL -> {
                spd = (3f + grade * 2.0f * (0.75f + qMult * 0.25f)).roundToInt().coerceAtLeast(3)
                crit = ((0.03f + grade * 0.007f) * (0.85f + qMult * 0.25f)).coerceAtMost(0.18f)
                if (rollSub < 0.34f) {
                    armorPen = ((0.025f + grade * 0.009f) * (0.85f + qMult * 0.22f)).coerceAtMost(0.18f)
                } else if (rollSub < 0.68f) {
                    mpRegen = (5f + grade * 2.6f * qMult).roundToInt().coerceAtLeast(6)
                } else {
                    atk = (14f * power).roundToInt().coerceAtLeast(12)
                }
            }
        }

        val namePool = when (slot) {
            SoulGuideSlot.ATTACK -> attackNames
            SoulGuideSlot.DEFENSE -> defenseNames
            SoulGuideSlot.SUPPORT -> supportNames
            SoulGuideSlot.SPECIAL -> specialNames
        }
        val poolIdx = ((grade - 1) * namePool.lastIndex / 8f).roundToInt().coerceIn(0, namePool.lastIndex)
        val baseName = namePool[(poolIdx + rng.nextInt(2)).coerceAtMost(namePool.lastIndex)]

        return SoulGuide(
            id = "sg_${System.currentTimeMillis()}_${rng.nextInt(1000, 9999)}",
            name = "${grade}级·$baseName",
            slot = slot,
            grade = grade,
            quality = quality,
            atkBonus = atk,
            defBonus = def,
            hpBonus = hp,
            spdBonus = spd,
            armorPenPct = armorPen.coerceAtMost(0.22f),
            shieldBoostPct = shieldBoost.coerceAtMost(0.42f),
            mpRegenPerTurn = mpRegen,
            critBonus = crit,
            skillDmgBonus = skillDmg,
            enhanceLevel = 0,
            blessing = 0
        )
    }

    /** Formats only non-zero stat pills for a SpiritBone (Item 3 & 11: strictly hides 0 values). */
    fun nonZeroBoneStatPills(bone: SpiritBone, levelOverride: Int = bone.enhanceLevel): List<String> {
        val s = effectiveBoneStats(bone, levelOverride)
        val out = mutableListOf<String>()
        if (s.hp > 0) out += "生命+${s.hp}"
        if (s.atk > 0) out += "攻击+${s.atk}"
        if (s.def > 0) out += "防御+${s.def}"
        if (s.spd > 0) out += "速度+${s.spd}"
        if (s.crit >= 0.005f) out += "暴击+${(s.crit * 100).roundToInt()}%"
        if (s.dodge >= 0.005f) out += "闪避+${(s.dodge * 100).roundToInt()}%"
        if (s.skillDmg >= 0.005f) out += "技伤+${(s.skillDmg * 100).roundToInt()}%"
        return out
    }

    /** Unified Chinese year formatter across the entire game: <10,000 -> xxxx年, >=10,000 -> x.x万年 (truncated cleanly to tenths) */
    fun formatYearsChinese(years: Int): String {
        val safe = years.coerceAtLeast(0)
        return if (safe >= 10_000) {
            val tenths = safe / 1_000
            if (tenths % 10 == 0) "${tenths / 10}万年"
            else "${tenths / 10}.${tenths % 10}万年"
        } else {
            "${safe}年"
        }
    }

    /** Formats only non-zero stat pills for a SoulGuide (Item 12: strictly hides 0 values). */
    fun nonZeroSoulGuideStatPills(guide: SoulGuide, levelOverride: Int = guide.enhanceLevel): List<String> {
        val s = effectiveSoulGuideStats(guide, levelOverride)
        val out = mutableListOf<String>()
        if (s.atk > 0) out += "攻击+${s.atk}"
        if (s.def > 0) out += "防御+${s.def}"
        if (s.hp > 0) out += "生命+${s.hp}"
        if (s.spd > 0) out += "速度+${s.spd}"
        if (s.armorPenPct >= 0.005f) out += "穿甲+${(s.armorPenPct * 100).roundToInt()}%"
        if (s.shieldBoostPct >= 0.005f) out += "护盾+${(s.shieldBoostPct * 100).roundToInt()}%"
        if (s.mpRegenPerTurn > 0) out += "回蓝+${s.mpRegenPerTurn}/回合"
        if (s.crit >= 0.005f) out += "暴击+${(s.crit * 100).roundToInt()}%"
        if (s.skillDmg >= 0.005f) out += "技伤+${(s.skillDmg * 100).roundToInt()}%"
        return out
    }

    /** Computes concise Before -> After stat delta labels for Craftsman enhancement preview. */
    fun boneEnhanceDeltaPreview(bone: SpiritBone): List<String> {
        if (bone.enhanceLevel >= MAX_ENHANCE_LEVEL) return emptyList()
        val cur = effectiveBoneStats(bone, bone.enhanceLevel)
        val nxt = effectiveBoneStats(bone, bone.enhanceLevel + 1)
        val out = mutableListOf<String>()
        if (nxt.hp > cur.hp) out += "生命 ${cur.hp}→${nxt.hp} (+${nxt.hp - cur.hp})"
        if (nxt.atk > cur.atk) out += "攻击 ${cur.atk}→${nxt.atk} (+${nxt.atk - cur.atk})"
        if (nxt.def > cur.def) out += "防御 ${cur.def}→${nxt.def} (+${nxt.def - cur.def})"
        if (nxt.spd > cur.spd) out += "速度 ${cur.spd}→${nxt.spd} (+${nxt.spd - cur.spd})"
        val c0 = (cur.crit * 100).roundToInt()
        val c1 = (nxt.crit * 100).roundToInt()
        if (c1 > c0) out += "暴击 +${c0}%→+${c1}%"
        val d0 = (cur.dodge * 100).roundToInt()
        val d1 = (nxt.dodge * 100).roundToInt()
        if (d1 > d0) out += "闪避 +${d0}%→+${d1}%"
        val sd0 = (cur.skillDmg * 100).roundToInt()
        val sd1 = (nxt.skillDmg * 100).roundToInt()
        if (sd1 > sd0) out += "技伤 +${sd0}%→+${sd1}%"
        return out
    }

    fun soulGuideEnhanceDeltaPreview(guide: SoulGuide): List<String> {
        if (guide.enhanceLevel >= MAX_ENHANCE_LEVEL) return emptyList()
        val cur = effectiveSoulGuideStats(guide, guide.enhanceLevel)
        val nxt = effectiveSoulGuideStats(guide, guide.enhanceLevel + 1)
        val out = mutableListOf<String>()
        if (nxt.atk > cur.atk) out += "攻击 ${cur.atk}→${nxt.atk} (+${nxt.atk - cur.atk})"
        if (nxt.def > cur.def) out += "防御 ${cur.def}→${nxt.def} (+${nxt.def - cur.def})"
        if (nxt.hp > cur.hp) out += "生命 ${cur.hp}→${nxt.hp} (+${nxt.hp - cur.hp})"
        if (nxt.spd > cur.spd) out += "速度 ${cur.spd}→${nxt.spd} (+${nxt.spd - cur.spd})"
        val ap0 = (cur.armorPenPct * 100).roundToInt()
        val ap1 = (nxt.armorPenPct * 100).roundToInt()
        if (ap1 > ap0) out += "穿甲 +${ap0}%→+${ap1}%"
        val sb0 = (cur.shieldBoostPct * 100).roundToInt()
        val sb1 = (nxt.shieldBoostPct * 100).roundToInt()
        if (sb1 > sb0) out += "护盾 +${sb0}%→+${sb1}%"
        if (nxt.mpRegenPerTurn > cur.mpRegenPerTurn) {
            out += "回蓝 ${cur.mpRegenPerTurn}→${nxt.mpRegenPerTurn}/T (+${nxt.mpRegenPerTurn - cur.mpRegenPerTurn})"
        }
        val c0 = (cur.crit * 100).roundToInt()
        val c1 = (nxt.crit * 100).roundToInt()
        if (c1 > c0) out += "暴击 +${c0}%→+${c1}%"
        val sd0 = (cur.skillDmg * 100).roundToInt()
        val sd1 = (nxt.skillDmg * 100).roundToInt()
        if (sd1 > sd0) out += "技伤 +${sd0}%→+${sd1}%"
        return out
    }
}
