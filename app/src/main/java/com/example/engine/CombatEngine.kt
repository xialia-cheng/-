package com.example.engine

import com.example.data.GameData
import com.example.model.*
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

data class DerivedStats(
    val maxHp: Int,
    val maxMp: Int,
    val atk: Int,
    val def: Int,
    val spd: Int,
    val critChance: Float,
    val critMultiplier: Float,
    val dodgeChance: Float,
    val skillDmgBonus: Float,
    val activeSynergies: List<SynergyId>
)

enum class VfxKind {
    ELEMENT_STRIKE,
    RING_CAST_RISE,
    RING_SHATTER,
    ENEMY_ATTACK,
    HEAL_BURST,
    SHIELD_UP,
    STATUS_TICK,
    LEVEL_UP
}

data class FloatingNumberEvent(
    val id: Long,
    val text: String,
    val isOnEnemy: Boolean,
    val isCrit: Boolean = false,
    val colorHex: Long
)

data class VfxBurstEvent(
    val id: Long,
    val kind: VfxKind,
    val element: ElementType,
    val ringSlotIndex: Int = -1,
    val ringTier: RingTier? = null,
    val toEnemy: Boolean = true,
    val intensity: Float = 1f
)

object CombatEngine {

    fun computeSynergies(player: PlayerState): List<SynergyId> {
        val soul = GameData.soulById(player.activeSoulId)
        val elements = mutableSetOf(soul.element)
        player.activeRings.forEach { ring ->
            elements += ring.element
            ring.secondaryElement?.let { elements += it }
        }
        player.externalBone?.elements?.let { elements.addAll(it) }

        val active = mutableListOf<SynergyId>()
        if (ElementType.GRASS in elements && ElementType.EARTH in elements) active += SynergyId.ROOT_GUARD
        if (ElementType.GRASS in elements && ElementType.ICE in elements) active += SynergyId.VITAL_SPRING
        if (ElementType.FIRE in elements && ElementType.WIND in elements) active += SynergyId.WIND_FLAME
        if (ElementType.EARTH in elements && ElementType.FIRE in elements) active += SynergyId.MAGMA_CRUSH
        if (ElementType.THUNDER in elements && ElementType.POISON in elements) active += SynergyId.NEURO_SHOCK
        if (ElementType.ICE in elements && ElementType.FIRE in elements) {
            if (player.iceFireHarmonized) active += SynergyId.ICE_FIRE_DUAL
            else active += SynergyId.ICE_FIRE_CLASH
        }
        return active
    }

    fun effectiveMpCost(skill: SpiritSkill, iceFireClashActive: Boolean): Int {
        return if (iceFireClashActive) (skill.mpCost * 1.30f).roundToInt() else skill.mpCost
    }

    /**
     * Dramatic cross-tier + logarithmic intra-tier power multiplier:
     * 10y: ~1.0x | 100y: ~1.35-1.82x | 1k: ~1.85-2.50x | 10k: ~2.65-3.58x | 100k: ~4.10-5.53x | 1M: ~6.50-8.77x
     */
    fun ringYearPowerMultiplier(ringYears: Int): Float {
        if (ringYears <= 0) return 1.0f
        val tier = RingTier.fromYears(ringYears)
        val minY = tier.minYears.coerceAtLeast(10).toDouble()
        val maxY = tier.maxYears.coerceAtLeast(tier.minYears + 1).toDouble()
        val clamped = ringYears.toDouble().coerceIn(minY, maxY)
        val intraProgress = (kotlin.math.ln(clamped / minY) / kotlin.math.ln(maxY / minY))
            .toFloat()
            .coerceIn(0f, 1f)
        return tier.skillPowerMult * (1f + intraProgress * 0.35f)
    }

    fun computeDerivedStats(
        player: PlayerState,
        talents: ReincarnationTalents,
        shatterBuffTurns: Int = 0,
        luanPiFengStacks: Int = 0,
        evasionBoostTurns: Int = 0
    ): DerivedStats {
        val soul = GameData.soulById(player.activeSoulId)
        val ringBonusPct = player.activeRings.sumOf { it.tier.statBonusPct.toDouble() }.toFloat()
        val heritageBonus = (player.heritageYears / 80_000f).coerceAtMost(0.85f)
        val evoMult = if (player.isEvolved) 1.25f else 1f
        val twinAtkMult = if (player.twinSoulId != null) 1.12f else 1f
        val backlashMult = (1f - player.backlashPenaltyPct).coerceIn(0.58f, 1f)

        val boneHp = player.bones.values.sumOf { it.hpBonus }
        val boneAtk = player.bones.values.sumOf { it.atkBonus }
        val boneDef = player.bones.values.sumOf { it.defBonus }
        val boneSpd = player.bones.values.sumOf { it.spdBonus }
        val boneCrit = player.bones.values.sumOf { it.critBonus.toDouble() }.toFloat()
        val boneDodge = player.bones.values.sumOf { it.dodgeBonus.toDouble() }.toFloat()
        val boneSkillDmg = player.bones.values.sumOf { it.skillDmgBonus.toDouble() }.toFloat()

        val extBone = player.externalBone
        val extScale = if (extBone != null) (1f + extBone.years / 20_000f).coerceAtMost(11.0f) else 0f
        val extAtk = if (extBone != null) (10 * extScale).roundToInt() else 0
        val extHp = if (extBone != null) (45 * extScale).roundToInt() else 0
        val extDodge = extBone?.dodgeBonus ?: 0f
        val extDmg = extBone?.bonusDmgPct ?: 0f

        val formHpMult = if (soul.form == SoulForm.BEAST) 1.15f else 1f
        val formAtkMult = if (soul.form == SoulForm.BEAST) 1.12f else 1f
        val formMpMult = if (soul.form == SoulForm.SPECIAL) 1.18f else 1f
        val formCritBonus = if (soul.form == SoulForm.TOOL) 0.08f else 0f

        // Unique Martial Soul Passives
        val dragonizationMult = if (soul.id == "blue_lightning_dragon") {
            when {
                player.level >= 90 -> 1.25f
                player.level >= 60 -> 1.16f
                player.level >= 30 -> 1.08f
                else -> 1f
            }
        } else 1f
        val luanPiFengMult = if (soul.id == "clear_sky_hammer") {
            1f + luanPiFengStacks.coerceIn(0, 5) * 0.10f
        } else 1f
        val spiritEyesCrit = if (soul.id == "spirit_eyes") 0.10f else 0f
        val spiritEyesCritDmg = if (soul.id == "spirit_eyes") 0.20f else 0f
        val swiftSwallowDodge = if (soul.id == "swift_swallow") 0.14f else 0f
        val activeEvasionBonus = if (evasionBoostTurns > 0) 0.45f else 0f

        val shatterAtkMult = if (shatterBuffTurns > 0 && soul.canShatterRings) 2.85f else 1f

        val maxHp = (((player.maxHp + boneHp + extHp) * (1f + ringBonusPct * 0.60f + heritageBonus) * evoMult * formHpMult) * backlashMult)
            .roundToInt().coerceAtLeast(60)
        val maxMp = ((player.maxMp * (1f + ringBonusPct * 0.75f)) * evoMult * formMpMult)
            .roundToInt().coerceAtLeast(60)
        val atk = ((player.baseAtk + boneAtk + extAtk) * (1f + ringBonusPct * 0.65f + heritageBonus) * evoMult * formAtkMult * twinAtkMult * dragonizationMult * luanPiFengMult * shatterAtkMult)
            .roundToInt().coerceAtLeast(10)
        val def = ((player.baseDef + boneDef) * (1f + ringBonusPct * 0.50f) * evoMult)
            .roundToInt().coerceAtLeast(5)
        val spd = (player.baseSpd + boneSpd + (player.activeRings.size * 2))
        val crit = (player.baseCrit + formCritBonus + spiritEyesCrit + boneCrit + talents.critMasteryLv * 0.04f).coerceIn(0.05f, 0.90f)
        val critMult = 1.65f + spiritEyesCritDmg + talents.critMasteryLv * 0.10f
        val dodge = (0.05f + boneDodge + extDodge + swiftSwallowDodge + activeEvasionBonus).coerceIn(0f, 0.75f)
        val skillBonus = boneSkillDmg + extDmg + talents.gearResonanceLv * 0.08f

        return DerivedStats(
            maxHp = maxHp,
            maxMp = maxMp,
            atk = atk,
            def = def,
            spd = spd,
            critChance = crit,
            critMultiplier = critMult,
            dodgeChance = dodge,
            skillDmgBonus = skillBonus,
            activeSynergies = computeSynergies(player)
        )
    }

    /**
     * Smooth absorption formula anchored to Grandmaster Theory safe limit:
     * - Within safeLimit (or sacrifice): 100% guaranteed!
     * - Beyond safeLimit: smooth drop from 92% downward, boosted by SPECIAL form (+10%).
     */
    fun calculateAbsorptionSuccessRate(
        player: PlayerState,
        ringYears: Int,
        targetSlotIndex: Int,
        isSacrifice: Boolean = false
    ): Int {
        if (isSacrifice) return 100
        val soul = GameData.soulById(player.activeSoulId)
        val safeLimit = player.safeAbsorptionLimit(targetSlotIndex).toFloat()
        if (ringYears <= safeLimit) return 100
        val formBonus = if (soul.form == SoulForm.SPECIAL) 10f else 0f
        val excessRatio = (ringYears - safeLimit) / safeLimit
        val raw = 92f - excessRatio * 58f + formBonus
        return raw.roundToInt().coerceIn(10, 96)
    }

    fun spawnEnemy(
        template: EnemyTemplate,
        playerLevel: Int,
        stageIndex: Int,
        difficulty: GameDifficulty = GameDifficulty.NORMAL
    ): CombatEnemy {
        val levelBase = when {
            template.isBoss -> max(playerLevel + 2, (stageIndex + 1) * 14)
            template.isElite -> max(playerLevel + 1, stageIndex * 13 + 6)
            else -> max(playerLevel, stageIndex * 12 + 3)
        }.coerceIn(1, 108)

        // Keep ring years strictly inside the template's intended RingTier (never downgrade 100k/1M bosses!)
        val intendedTier = RingTier.fromYears(template.baseYears)
        val jitter = if (template.baseYears >= 100_000) {
            1.0f + Random.nextFloat() * 0.15f
        } else {
            0.92f + Random.nextFloat() * 0.20f
        }
        val years = (template.baseYears * jitter).roundToInt()
            .coerceIn(intendedTier.minYears, intendedTier.maxYears)
            .coerceAtLeast(25)

        // Strengthen enemies dramatically by their own spirit-beast tier to match upgraded rings
        val tierHpMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.18f
            RingTier.THOUSAND_YEAR -> 1.62f
            RingTier.TEN_THOUSAND_YEAR -> 2.45f
            RingTier.HUNDRED_THOUSAND_YEAR -> 4.10f
            RingTier.MILLION_YEAR -> 6.80f
        }
        val tierAtkMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.12f
            RingTier.THOUSAND_YEAR -> 1.36f
            RingTier.TEN_THOUSAND_YEAR -> 1.72f
            RingTier.HUNDRED_THOUSAND_YEAR -> 2.25f
            RingTier.MILLION_YEAR -> 2.95f
        }
        val tierDefMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.10f
            RingTier.THOUSAND_YEAR -> 1.28f
            RingTier.TEN_THOUSAND_YEAR -> 1.56f
            RingTier.HUNDRED_THOUSAND_YEAR -> 1.92f
            RingTier.MILLION_YEAR -> 2.35f
        }

        val earlyRamp = when (stageIndex) {
            0 -> 0.50f
            1 -> 0.75f
            else -> 1.00f
        }
        val effectiveHpMult = 1f + (difficulty.enemyHpMult - 1f) * earlyRamp
        val effectiveAtkMult = 1f + (difficulty.enemyAtkMult - 1f) * earlyRamp

        val growth = 1f + levelBase * 0.18f + (levelBase * levelBase) * 0.0052f
        val maxHp = (125f * growth * template.hpScale * tierHpMult * effectiveHpMult).roundToInt().coerceAtLeast(60)
        val atk = (15f * growth * 0.64f * template.atkScale * tierAtkMult * effectiveAtkMult).roundToInt().coerceAtLeast(9)
        val def = (9f * growth * 0.56f * template.defScale * tierDefMult).roundToInt().coerceAtLeast(5)
        val initialShield = if (template.isBoss) (maxHp * 0.18f).roundToInt() else 0

        return CombatEnemy(
            template = template,
            level = levelBase,
            ringYears = years,
            maxHp = maxHp,
            hp = maxHp,
            atk = atk,
            def = def,
            spd = template.spdBase + stageIndex * 2,
            shield = initialShield,
            maxShield = initialShield,
            intentText = if (template.isBoss) "兽王威压 · 准备进攻" else "凶猛扑击"
        )
    }

    fun createRingDropFromEnemy(
        enemy: CombatEnemy,
        slotHint: Int,
        ownedSkillBaseNames: Set<String> = emptySet(),
        isSacrifice: Boolean = false
    ): PendingRingDrop {
        val primary = enemy.template.element
        val secondary = enemy.template.secondaryElement
        val years = if (isSacrifice) 100_000 else enemy.ringYears
        val skill = GameData.generateSkillForElement(
            element = primary,
            years = years,
            slotIndex = slotHint,
            isBonus = false,
            excludeBaseNames = ownedSkillBaseNames
        )
        val bonusSkill = if (years >= 100_000) {
            GameData.generateSkillForElement(
                element = secondary ?: primary,
                years = years,
                slotIndex = slotHint,
                isBonus = true,
                excludeBaseNames = ownedSkillBaseNames + skill.baseName
            )
        } else null
        return PendingRingDrop(
            years = years,
            element = primary,
            secondaryElement = secondary,
            sourceBeast = enemy.template.name,
            skill = skill,
            bonusSkill = bonusSkill,
            isSacrifice = isSacrifice
        )
    }

    /**
     * Core combat damage calculation with dramatic cross-tier ring scaling & true-damage penetration:
     * - Ring power scales by RingTier.skillPowerMult * intra-tier log progress (1.0x -> 6.5x+)
     * - Higher tiers add extra armor penetration and unmitigated true damage (10k: 8%, 100k: 15%, 1M: 25%)
     */
    fun calculateSkillHitDamage(
        atk: Int,
        skillMultiplier: Float,
        ringYears: Int,
        isSameElement: Boolean,
        skillBonusPct: Float,
        enemyDef: Int,
        armorPenPct: Float,
        enemyArmorShred: Boolean,
        critChance: Float,
        critMult: Float
    ): Pair<Int, Boolean> {
        val tier = if (ringYears > 0) RingTier.fromYears(ringYears) else RingTier.TEN_YEAR
        val affinityMult = if (isSameElement) 1.25f else 1.0f
        val yearMult = ringYearPowerMultiplier(ringYears)
        val base = atk * skillMultiplier * yearMult * affinityMult * (1f + skillBonusPct)

        val totalPen = (armorPenPct + tier.extraArmorPen + if (enemyArmorShred) 0.30f else 0f).coerceIn(0f, 0.90f)
        val effectiveDef = (enemyDef * (1f - totalPen)).coerceAtLeast(0f)
        val mitigation = 100f / (100f + effectiveDef)

        val isCrit = Random.nextFloat() < critChance
        val appliedCrit = if (isCrit) critMult + (if (tier.ordinal >= RingTier.THOUSAND_YEAR.ordinal) 0.10f else 0f) else 1f
        val variance = 0.95f + Random.nextFloat() * 0.10f
        val normalPart = base * mitigation * appliedCrit * variance
        val truePart = base * tier.trueDmgPct * appliedCrit
        val finalDmg = max(1, (normalPart + truePart).roundToInt())
        return finalDmg to isCrit
    }

    fun calculateEnemyDamage(
        enemyAtk: Int,
        isSpecial: Boolean,
        playerDef: Int,
        enemyCursed: Boolean,
        isEnraged: Boolean = false
    ): Int {
        val atkMult = (if (isSpecial) 1.92f else 1.0f) *
            (if (enemyCursed) 0.72f else 1f) *
            (if (isEnraged) 1.25f else 1f)
        val safeDef = playerDef.coerceAtLeast(0)
        val mitigation = 100f / (100f + safeDef * 1.10f)
        val variance = 0.94f + Random.nextFloat() * 0.12f
        return max(1, (enemyAtk * atkMult * mitigation * variance).roundToInt())
    }
}
