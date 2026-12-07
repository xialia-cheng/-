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

    fun computeDerivedStats(
        player: PlayerState,
        talents: ReincarnationTalents,
        shatterBuffTurns: Int = 0
    ): DerivedStats {
        val soul = GameData.soulById(player.activeSoulId)
        val ringBonusPct = player.activeRings.sumOf { it.tier.statBonusPct.toDouble() }.toFloat()
        val heritageBonus = (player.heritageYears / 80_000f).coerceAtMost(0.65f)
        val evoMult = if (player.isEvolved) 1.22f else 1f
        val twinAtkMult = if (player.twinSoulId != null) 1.12f else 1f
        val backlashMult = (1f - player.backlashPenaltyPct).coerceIn(0.6f, 1f)

        val boneHp = player.bones.values.sumOf { it.hpBonus }
        val boneAtk = player.bones.values.sumOf { it.atkBonus }
        val boneDef = player.bones.values.sumOf { it.defBonus }
        val boneSpd = player.bones.values.sumOf { it.spdBonus }
        val boneCrit = player.bones.values.sumOf { it.critBonus.toDouble() }.toFloat()
        val boneDodge = player.bones.values.sumOf { it.dodgeBonus.toDouble() }.toFloat()
        val boneSkillDmg = player.bones.values.sumOf { it.skillDmgBonus.toDouble() }.toFloat()

        val extBone = player.externalBone
        val extScale = if (extBone != null) (1f + extBone.years / 20_000f).coerceAtMost(3.5f) else 0f
        val extAtk = if (extBone != null) (8 * extScale).roundToInt() else 0
        val extHp = if (extBone != null) (35 * extScale).roundToInt() else 0
        val extDodge = extBone?.dodgeBonus ?: 0f
        val extDmg = extBone?.bonusDmgPct ?: 0f

        val formHpMult = if (soul.form == SoulForm.BEAST) 1.15f else 1f
        val formAtkMult = if (soul.form == SoulForm.BEAST) 1.12f else 1f
        val formCritBonus = if (soul.form == SoulForm.TOOL) 0.08f else 0f

        val shatterAtkMult = if (shatterBuffTurns > 0) {
            if (soul.id == "clear_sky_hammer") 2.65f else 2.25f
        } else 1f

        val maxHp = (((player.maxHp + boneHp + extHp) * (1f + ringBonusPct * 0.65f + heritageBonus) * evoMult * formHpMult) * backlashMult)
            .roundToInt().coerceAtLeast(60)
        val maxMp = ((player.maxMp * (1f + ringBonusPct * 0.35f)) * evoMult).roundToInt().coerceAtLeast(60)
        val atk = ((player.baseAtk + boneAtk + extAtk) * (1f + ringBonusPct * 0.72f + heritageBonus) * evoMult * formAtkMult * twinAtkMult * shatterAtkMult)
            .roundToInt().coerceAtLeast(10)
        val def = ((player.baseDef + boneDef) * (1f + ringBonusPct * 0.55f) * evoMult).roundToInt().coerceAtLeast(5)
        val spd = (player.baseSpd + boneSpd + (player.activeRings.size * 2))
        val crit = (player.baseCrit + formCritBonus + boneCrit + talents.critMasteryLv * 0.04f).coerceIn(0.05f, 0.85f)
        val critMult = 1.65f + talents.critMasteryLv * 0.10f
        val dodge = (0.05f + boneDodge + extDodge + if (soul.element == ElementType.WIND) 0.10f else 0f).coerceIn(0f, 0.58f)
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
     * Exact over-limit absorption formula from the design doc:
     * clamp(85% - ((ringYears - safeLimit) / safeLimit) * 60% + physiqueBonus, 10%, 98%)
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
        val formBonus = if (soul.form == SoulForm.SPECIAL) 10f else 0f
        if (ringYears <= safeLimit) {
            return (95f + formBonus * 0.3f).roundToInt().coerceIn(92, 99)
        }
        val excessRatio = (ringYears - safeLimit) / safeLimit
        val raw = 85f - excessRatio * 60f + formBonus
        return raw.roundToInt().coerceIn(10, 98)
    }

    fun spawnEnemy(
        template: EnemyTemplate,
        playerLevel: Int,
        stageIndex: Int,
        difficulty: GameDifficulty = GameDifficulty.NORMAL
    ): CombatEnemy {
        val levelBase = when {
            template.isBoss -> max(playerLevel + 1, (stageIndex + 1) * 13)
            template.isElite -> max(playerLevel, stageIndex * 13 + 5)
            else -> max(playerLevel - 1, stageIndex * 12 + 2)
        }.coerceIn(1, 108)

        val growth = 1f + levelBase * 0.16f + (levelBase * levelBase) * 0.0045f
        val maxHp = (115f * growth * template.hpScale * difficulty.enemyHpMult).roundToInt()
        val atk = (14f * growth * 0.62f * template.atkScale * difficulty.enemyAtkMult).roundToInt().coerceAtLeast(8)
        val def = (8f * growth * 0.55f * template.defScale).roundToInt().coerceAtLeast(4)

        val jitter = Random.nextFloat() * 0.25f + 0.90f
        val years = (template.baseYears * jitter).roundToInt().coerceAtLeast(25)

        return CombatEnemy(
            template = template,
            level = levelBase,
            ringYears = years,
            maxHp = maxHp,
            hp = maxHp,
            atk = atk,
            def = def,
            spd = template.spdBase + stageIndex * 2,
            intentText = if (template.isBoss) "蓄力：${template.specialSkillName}" else "凶猛扑击"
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
     * Core combat damage calculation matching design doc section 3.3:
     * Base = (ATK * SkillMult) * (1 + RingYears / 50000) * ElementAffinity
     * Mitigation = 100 / (100 + EffectiveDEF)
     * Final = max(1, Base * Mitigation * CritMult * Random(0.95..1.05))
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
        val affinityMult = if (isSameElement) 1.25f else 1.0f
        val yearMult = 1f + (ringYears / 50_000f).coerceAtMost(2.5f)
        val base = atk * skillMultiplier * yearMult * affinityMult * (1f + skillBonusPct)

        val totalPen = (armorPenPct + if (enemyArmorShred) 0.30f else 0f).coerceIn(0f, 0.85f)
        val effectiveDef = enemyDef * (1f - totalPen)
        val mitigation = 100f / (100f + effectiveDef)

        val isCrit = Random.nextFloat() < critChance
        val appliedCrit = if (isCrit) critMult else 1f
        val variance = 0.95f + Random.nextFloat() * 0.10f
        val finalDmg = max(1, (base * mitigation * appliedCrit * variance).roundToInt())
        return finalDmg to isCrit
    }

    fun calculateEnemyDamage(
        enemyAtk: Int,
        isSpecial: Boolean,
        playerDef: Int,
        enemyCursed: Boolean
    ): Int {
        val atkMult = (if (isSpecial) 1.48f else 1.0f) * (if (enemyCursed) 0.72f else 1f)
        val mitigation = 100f / (100f + playerDef * 1.15f)
        val variance = 0.94f + Random.nextFloat() * 0.12f
        return max(1, (enemyAtk * atkMult * mitigation * variance).roundToInt())
    }
}
