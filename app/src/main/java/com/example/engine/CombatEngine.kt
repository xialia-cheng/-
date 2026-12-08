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
    val activeSynergies: List<SynergyId>,
    val extraArmorPen: Float = 0f,
    val shieldBreakBonus: Float = 0f,
    val elemAffinityBonus: Float = 0f,
    val dotDmgBonus: Float = 0f,
    val mpCostReduction: Float = 0f,
    val openingShieldPct: Float = 0f,
    val firstStrikeCritBonus: Float = 0f
)

enum class VfxKind {
    ELEMENT_STRIKE,
    RING_CAST_RISE,
    RING_SHATTER,
    SIGNATURE_ART,
    ENEMY_ATTACK,
    HEAL_BURST,
    SHIELD_UP,
    STATUS_TICK,
    LEVEL_UP,
    DIVINE_SKILL,
    SUPER_ARTIFACT_FOLLOWUP,
    DOMAIN_EXPAND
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
    val intensity: Float = 1f,
    val soulId: String = "",
    val skillLabel: String = ""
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
     * Real-time dynamic MP cost tied to the ring's current tier (so nurturing a ring across tiers
     * immediately scales its MP demand) and the player's current maxMp pool.
     */
    fun effectiveMpCost(
        ring: SpiritRing,
        skill: SpiritSkill,
        maxMp: Int,
        iceFireClashActive: Boolean,
        isBonusSkill: Boolean = false,
        costReductionPct: Float = 0f
    ): Int {
        val tier = ring.tier
        val pctCost = (maxMp * (tier.mpCostPct + ring.slotIndex * 0.015f)).roundToInt()
        var cost = max(tier.baseMpCost, pctCost)
        if (isBonusSkill) cost = (cost * 0.85f).roundToInt()
        if (iceFireClashActive) cost = (cost * 1.30f).roundToInt()
        cost = (cost * (1f - costReductionPct.coerceIn(0f, 0.50f))).roundToInt()
        return cost.coerceAtLeast(16)
    }

    fun innateSkillMpCost(maxMp: Int, costReductionPct: Float = 0f): Int {
        val raw = max(24, (maxMp * 0.18f).roundToInt())
        return (raw * (1f - costReductionPct.coerceIn(0f, 0.50f))).roundToInt().coerceAtLeast(16)
    }

    fun signatureArtMpCost(soul: MartialSoul, maxMp: Int, costReductionPct: Float = 0f): Int {
        if (soul.canShatterRings) return 0
        val raw = when (soul.id) {
            "blue_silver_grass" -> max(20, (maxMp * 0.12f).roundToInt())
            "swift_swallow" -> max(28, (maxMp * 0.18f).roundToInt())
            else -> max(36, (maxMp * 0.24f).roundToInt())
        }
        return (raw * (1f - costReductionPct.coerceIn(0f, 0.50f))).roundToInt().coerceAtLeast(14)
    }

    fun ringSkillCooldown(tier: RingTier, isBonusSkill: Boolean = false): Int {
        return if (isBonusSkill) 3 else tier.skillCooldown
    }

    fun basicAttackMpRegen(maxMp: Int, talents: ReincarnationTalents = ReincarnationTalents()): Int {
        return max(18, (maxMp * (0.14f + talents.soulPoolLv * 0.015f)).roundToInt())
    }

    fun naturalTurnMpRegen(maxMp: Int): Int {
        return max(4, (maxMp * 0.015f).roundToInt())
    }

    fun spiritSpringCultivateExp(
        stageIndex: Int,
        difficulty: GameDifficulty,
        talents: ReincarnationTalents = ReincarnationTalents()
    ): Int {
        return ((240 + stageIndex * 360) * difficulty.expMult * (1f + talents.fortuneHunterLv * 0.08f)).roundToInt()
    }

    /**
     * Calibrated cross-tier + logarithmic intra-tier power multiplier:
     * 10y: ~1.0x | 100y: ~1.25-1.52x | 1k: ~1.58-1.93x | 10k: ~2.05-2.50x | 100k: ~2.80-3.42x | 1M: ~3.85-4.70x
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
        return tier.skillPowerMult * (1f + intraProgress * 0.22f)
    }

    fun computeDerivedStats(
        player: PlayerState,
        talents: ReincarnationTalents,
        shatterBuffTurns: Int = 0,
        luanPiFengStacks: Int = 0,
        evasionBoostTurns: Int = 0,
        endless: EndlessRunState? = null
    ): DerivedStats {
        val soul = GameData.soulById(player.activeSoulId)
        val ringBonusPct = player.activeRings.sumOf { it.tier.statBonusPct.toDouble() }.toFloat()
        val heritageBonus = (player.heritageYears / 80_000f).coerceAtMost(0.85f)
        val evoMult = if (player.isEvolved) 1.25f else 1f
        val evoMpMult = if (player.isEvolved) 1.12f else 1f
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

        val tool = player.spiritTool
        val toolScale = tool?.effectiveMult ?: 1f
        val toolAtkPct = (tool?.atkPct ?: 0f) * toolScale
        val toolDefPct = (tool?.defPct ?: 0f) * toolScale
        val toolCrit = (tool?.critBonus ?: 0f) * toolScale
        val toolSkillDmg = (tool?.skillDmgPct ?: 0f) * toolScale

        val activeEndless = endless?.takeIf { it.active }
        val blessAtk = activeEndless?.blessings?.sumOf { it.atkPct.toDouble() }?.toFloat() ?: 0f
        val blessDef = activeEndless?.blessings?.sumOf { it.defPct.toDouble() }?.toFloat() ?: 0f
        val blessHp = activeEndless?.blessings?.sumOf { it.maxHpPct.toDouble() }?.toFloat() ?: 0f
        val blessCrit = activeEndless?.blessings?.sumOf { it.critBonus.toDouble() }?.toFloat() ?: 0f
        val blessSkill = activeEndless?.blessings?.sumOf { it.skillDmgPct.toDouble() }?.toFloat() ?: 0f
        val blessMpRed = activeEndless?.blessings?.sumOf { it.mpCostReducePct.toDouble() }?.toFloat() ?: 0f

        val nineTreasureMult = if ((activeEndless?.nineTreasureScrollFloors ?: 0) > 0) 0.30f else 0f
        val maryAtk = if ((activeEndless?.bloodyMaryFloors ?: 0) > 0) 0.25f else 0f
        val maryDefPenalty = if ((activeEndless?.bloodyMaryFloors ?: 0) > 0) -0.20f else 0f
        val ruleAtk = activeEndless?.godRuleAtkBonus ?: 0f
        val ruleDef = activeEndless?.godRuleDefBonus ?: 0f
        val tridentSkill = if (activeEndless?.goldenTridentPassive == true) 0.15f else 0f
        val asuraCritDmg = if ((activeEndless?.asuraTempSwordFloors ?: 0) > 0) 0.50f else 0f

        val activeDomain = if (player.godhood.unlocked && player.godhood.domainTurnsLeft > 0) player.godhood.activeDomainPosition else null
        val godPositionAtkMult = if (player.godhood.unlocked) 1.15f else 1f
        val godDomainCrit = if (activeDomain == GodPosition.DESTRUCTION_GOD) 0.20f else 0f
        val godDomainCritDmg = if (activeDomain == GodPosition.DESTRUCTION_GOD) 0.40f else 0f
        val godDomainMpRed = if (activeDomain == GodPosition.SEA_GOD) 0.30f else 0f
        val godRuleHpBonus = if ((activeEndless?.godRuleHealShieldBonus ?: 0f) > 0f && activeEndless?.godRuleTakenDmgMult == 1f) 0.20f else 0f
        val slaughterDomainBonus = if (player.slaughterDomainUnlocked) 0.12f else 0f

        val formHpMult = if (soul.form == SoulForm.BEAST) 1.15f else 1f
        val formAtkMult = if (soul.form == SoulForm.BEAST) 1.12f else 1f
        val formMpMult = if (soul.form == SoulForm.SPECIAL) 1.12f else 1f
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

        val shatterAtkMult = if (shatterBuffTurns > 0 && soul.canShatterRings) 1.85f else 1f

        val talentHpMult = 1f + talents.ironBodyLv * 0.06f
        val talentDefMult = 1f + talents.ironBodyLv * 0.05f
        val talentMpMult = 1f + talents.soulPoolLv * 0.06f
        val ringMpMult = 1f + (ringBonusPct * 0.16f).coerceAtMost(1.35f)

        val endlessHpMult = (1f + blessHp + nineTreasureMult + godRuleHpBonus).coerceAtLeast(0.5f)
        val endlessAtkMult = (1f + toolAtkPct + blessAtk + nineTreasureMult + maryAtk + ruleAtk + slaughterDomainBonus).coerceAtLeast(0.5f)
        val endlessDefMult = (1f + toolDefPct + blessDef + nineTreasureMult + maryDefPenalty + ruleDef).coerceAtLeast(0.45f)

        val maxHp = (((player.maxHp + boneHp + extHp) * (1f + ringBonusPct * 0.60f + heritageBonus) * evoMult * formHpMult * talentHpMult * endlessHpMult) * backlashMult)
            .roundToInt().coerceAtLeast(60)
        val maxMp = ((player.maxMp * ringMpMult) * evoMpMult * formMpMult * talentMpMult * (1f + nineTreasureMult))
            .roundToInt().coerceAtLeast(60)
        val atk = ((player.baseAtk + boneAtk + extAtk) * (1f + ringBonusPct * 0.65f + heritageBonus) * evoMult * formAtkMult * twinAtkMult * dragonizationMult * luanPiFengMult * shatterAtkMult * endlessAtkMult * godPositionAtkMult)
            .roundToInt().coerceAtLeast(10)
        val def = ((player.baseDef + boneDef) * (1f + ringBonusPct * 0.50f) * evoMult * talentDefMult * endlessDefMult)
            .roundToInt().coerceAtLeast(5)
        val spd = (player.baseSpd + boneSpd + (player.activeRings.size * 2) + talents.agilityStepLv * 2)
        val crit = (player.baseCrit + formCritBonus + spiritEyesCrit + boneCrit + toolCrit + blessCrit + godDomainCrit + talents.critMasteryLv * 0.035f).coerceIn(0.05f, 0.92f)
        val critMult = 1.65f + spiritEyesCritDmg + asuraCritDmg + godDomainCritDmg + talents.critMasteryLv * 0.08f
        val dodge = (0.05f + boneDodge + extDodge + swiftSwallowDodge + activeEvasionBonus + talents.agilityStepLv * 0.02f).coerceIn(0f, 0.75f)
        val skillBonus = boneSkillDmg + extDmg + toolSkillDmg + blessSkill + tridentSkill + talents.gearResonanceLv * 0.06f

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
            activeSynergies = computeSynergies(player),
            extraArmorPen = talents.armorBreakLv * 0.03f + (if (activeEndless?.rakshasaPactActive == true) 0.15f else 0f),
            shieldBreakBonus = talents.armorBreakLv * 0.10f,
            elemAffinityBonus = talents.elemAffinityLv * 0.04f,
            dotDmgBonus = talents.elemAffinityLv * 0.06f + (if (activeEndless?.rakshasaPactActive == true) 0.50f else 0f),
            mpCostReduction = (talents.spiritCostCtrlLv * 0.04f + blessMpRed + godDomainMpRed).coerceAtMost(0.50f),
            openingShieldPct = talents.ironBodyLv * 0.03f,
            firstStrikeCritBonus = talents.agilityStepLv * 0.02f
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

        // Calibrated enemy tier scaling matching v9.0 ring progression
        val tierHpMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.15f
            RingTier.THOUSAND_YEAR -> 1.50f
            RingTier.TEN_THOUSAND_YEAR -> 2.10f
            RingTier.HUNDRED_THOUSAND_YEAR -> 3.15f
            RingTier.MILLION_YEAR -> 4.65f
        }
        val tierAtkMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.10f
            RingTier.THOUSAND_YEAR -> 1.32f
            RingTier.TEN_THOUSAND_YEAR -> 1.62f
            RingTier.HUNDRED_THOUSAND_YEAR -> 2.02f
            RingTier.MILLION_YEAR -> 2.52f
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
        val maxHp = (138f * growth * template.hpScale * tierHpMult * effectiveHpMult).roundToInt().coerceAtLeast(65)
        val atk = (15f * growth * 0.71f * template.atkScale * tierAtkMult * effectiveAtkMult).roundToInt().coerceAtLeast(10)
        val def = (9f * growth * 0.63f * template.defScale * tierDefMult).roundToInt().coerceAtLeast(6)
        val initialShield = when {
            template.isBoss -> (maxHp * 0.22f).roundToInt()
            template.isSpiritMaster && template.presetRingYears.size >= 7 -> (maxHp * 0.14f).roundToInt()
            else -> 0
        }

        val spiritRings = if (template.isSpiritMaster && template.presetRingYears.isNotEmpty()) {
            val usedNames = mutableSetOf<String>()
            template.presetRingYears.mapIndexed { idx, rYears ->
                val rElem = if (idx % 2 == 1 && template.secondaryElement != null) template.secondaryElement else template.element
                val primary = GameData.generateSkillForElement(
                    element = rElem,
                    years = rYears,
                    slotIndex = idx,
                    isBonus = false,
                    excludeBaseNames = usedNames
                ).also { usedNames += it.baseName }
                val bonus = if (rYears >= 100_000) {
                    GameData.generateSkillForElement(
                        element = template.secondaryElement ?: rElem,
                        years = rYears,
                        slotIndex = idx,
                        isBonus = true,
                        excludeBaseNames = usedNames,
                        avoidEffectType = primary.effectType
                    ).also { usedNames += it.baseName }
                } else null
                SpiritRing(
                    id = "bot_ring_${template.id}_$idx",
                    slotIndex = idx,
                    years = rYears,
                    element = rElem,
                    secondaryElement = if (rYears >= 100_000) template.secondaryElement else null,
                    sourceBeast = template.name,
                    skill = primary,
                    bonusSkill = bonus
                )
            }
        } else emptyList()

        val botMaxMp = if (template.isSpiritMaster) (160 + levelBase * 8 + spiritRings.size * 28) else 0

        val baseEnemy = CombatEnemy(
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
            intentText = if (template.isBoss) "兽王威压 · 准备进攻" else "凶猛扑击",
            isSpiritMaster = template.isSpiritMaster,
            martialSoulId = template.martialSoulId,
            maxMp = botMaxMp,
            mp = botMaxMp,
            rings = spiritRings
        )
        return if (baseEnemy.isSpiritMaster) {
            baseEnemy.copy(intentText = SpiritMasterBotAi.predictNextIntent(baseEnemy))
        } else baseEnemy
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
                excludeBaseNames = ownedSkillBaseNames + skill.baseName,
                avoidEffectType = skill.effectType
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
     * Core combat damage calculation with calibrated cross-tier ring scaling & true-damage conversion:
     * - Ring power scales by RingTier.skillPowerMult * intra-tier log progress (1.0x -> 4.7x)
     * - Higher tiers add extra armor penetration (applied ONCE here) and convert a share to true damage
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
        critMult: Float,
        affinityBonusPct: Float = 0f
    ): Pair<Int, Boolean> {
        val tier = if (ringYears > 0) RingTier.fromYears(ringYears) else RingTier.TEN_YEAR
        val affinityMult = if (isSameElement) (1.25f + affinityBonusPct) else 1.0f
        val yearMult = ringYearPowerMultiplier(ringYears)
        val base = atk * skillMultiplier * yearMult * affinityMult * (1f + skillBonusPct)

        val totalPen = (armorPenPct + tier.extraArmorPen + if (enemyArmorShred) 0.25f else 0f).coerceIn(0f, 0.75f)
        val effectiveDef = (enemyDef * (1f - totalPen)).coerceAtLeast(0f)
        val mitigation = 100f / (100f + effectiveDef)

        val isCrit = Random.nextFloat() < critChance
        val appliedCrit = if (isCrit) critMult + (if (tier.ordinal >= RingTier.THOUSAND_YEAR.ordinal) 0.10f else 0f) else 1f
        val variance = 0.95f + Random.nextFloat() * 0.10f
        val normalPart = base * (1f - tier.trueDmgPct) * mitigation * appliedCrit * variance
        val truePart = base * tier.trueDmgPct * appliedCrit * variance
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
        val atkMult = (if (isSpecial) 2.02f else 1.0f) *
            (if (enemyCursed) 0.72f else 1f) *
            (if (isEnraged) 1.25f else 1f)
        val safeDef = playerDef.coerceAtLeast(0)
        val mitigation = 100f / (100f + safeDef * 1.10f)
        val variance = 0.94f + Random.nextFloat() * 0.12f
        return max(1, (enemyAtk * atkMult * mitigation * variance).roundToInt())
    }

    /**
     * Calibrated Spirit Master Bot skill damage formula:
     * Bounded strictly below boss one-shot territory (1.12x..1.88x) so multi-ring AI duels
     * feel strategic, authentic, and well-balanced across all 7 chapters.
     */
    fun calculateBotSkillDamage(
        enemyAtk: Int,
        ring: SpiritRing,
        skill: SpiritSkill,
        playerDef: Int,
        enemyCursed: Boolean,
        isEnraged: Boolean = false
    ): Int {
        val tierScale = when (ring.tier) {
            RingTier.TEN_YEAR -> 1.12f
            RingTier.HUNDRED_YEAR -> 1.24f
            RingTier.THOUSAND_YEAR -> 1.38f
            RingTier.TEN_THOUSAND_YEAR -> 1.56f
            RingTier.HUNDRED_THOUSAND_YEAR -> 1.78f
            RingTier.MILLION_YEAR -> 1.92f
        }
        val skillFactor = (0.90f + (skill.multiplier - 1.2f).coerceIn(0f, 0.8f) * 0.22f)
        val pen = (skill.armorPenPct * 0.45f).coerceIn(0f, 0.25f)
        val effectiveDef = (playerDef * (1f - pen)).coerceAtLeast(0f)
        val mitigation = 100f / (100f + effectiveDef * 1.10f)
        val debuffMult = (if (enemyCursed) 0.72f else 1f) * (if (isEnraged) 1.20f else 1f)
        val variance = 0.94f + Random.nextFloat() * 0.12f
        return max(1, (enemyAtk * tierScale * skillFactor * debuffMult * mitigation * variance).roundToInt())
    }
}

sealed class BotDecision {
    data class CastRingSkill(
        val ring: SpiritRing,
        val skill: SpiritSkill,
        val mpCost: Int,
        val cooldownTurns: Int
    ) : BotDecision()

    data class BasicAttack(val mpRegen: Int) : BotDecision()
}

object SpiritMasterBotAi {

    fun skillMpCost(ring: SpiritRing, maxMp: Int): Int {
        val pct = (0.16f + ring.tier.ordinal * 0.045f).coerceIn(0.16f, 0.38f)
        return max(20, (maxMp * pct).roundToInt())
    }

    fun skillCooldown(ring: SpiritRing): Int = when (ring.tier) {
        RingTier.TEN_YEAR, RingTier.HUNDRED_YEAR -> 2
        RingTier.THOUSAND_YEAR, RingTier.TEN_THOUSAND_YEAR -> 3
        RingTier.HUNDRED_THOUSAND_YEAR, RingTier.MILLION_YEAR -> 4
    }

    fun decideAction(
        enemy: CombatEnemy,
        playerShield: Int = 0
    ): BotDecision {
        val mpRegen = max(18, (enemy.maxMp * 0.16f).roundToInt())
        if (enemy.rings.isEmpty() || enemy.maxMp <= 0) return BotDecision.BasicAttack(mpRegen)

        val ready = enemy.rings.filter { r ->
            (enemy.ringCooldowns[r.slotIndex] ?: 0) <= 0 && enemy.mp >= skillMpCost(r, enemy.maxMp)
        }
        if (ready.isEmpty()) return BotDecision.BasicAttack(mpRegen)

        val hpPct = enemy.hp.toFloat() / enemy.maxHp.coerceAtLeast(1)
        // 1. Low HP: prioritize defensive shield / heal ring skill
        val chosenRing = if (hpPct < 0.45f) {
            ready.firstOrNull { it.skill.healPct > 0f || it.skill.shieldPct > 0f || (it.bonusSkill?.healPct ?: 0f) > 0f || (it.bonusSkill?.shieldPct ?: 0f) > 0f }
                ?: ready.maxByOrNull { it.years }!!
        } else if (playerShield > 0) {
            // 2. Player shielded: prefer armor-pen / armor-shred skill if available
            ready.lastOrNull { it.skill.armorPenPct > 0f || it.skill.effectType == SkillEffectType.ARMOR_SHRED }
                ?: ready.maxByOrNull { it.years }!!
        } else {
            // 3. Standard tactical rotation: pick from top 2 highest-tier ready rings
            val sorted = ready.sortedByDescending { it.years }
            if (sorted.size >= 2 && enemy.turnCounter % 2 == 1) sorted[1] else sorted[0]
        }

        // For 100k+ rings, alternate between primary and complementary 2nd skill tactically
        val chosenSkill = if (chosenRing.bonusSkill != null && (hpPct < 0.45f && (chosenRing.bonusSkill.healPct > 0f || chosenRing.bonusSkill.shieldPct > 0f) || enemy.turnCounter % 2 == 1)) {
            chosenRing.bonusSkill
        } else {
            chosenRing.skill
        }

        return BotDecision.CastRingSkill(
            ring = chosenRing,
            skill = chosenSkill,
            mpCost = skillMpCost(chosenRing, enemy.maxMp),
            cooldownTurns = skillCooldown(chosenRing)
        )
    }

    fun predictNextIntent(enemy: CombatEnemy, playerShield: Int = 0): String {
        val next = decideAction(enemy, playerShield)
        return when (next) {
            is BotDecision.CastRingSkill -> {
                val tierTag = if (next.ring.years >= 100_000) "⚠ 十万年魂技" else "第${next.ring.slotIndex + 1}魂技"
                "$tierTag · 准备施放【${next.skill.name}】"
            }
            is BotDecision.BasicAttack -> "魂力调息 · 即将武魂普攻回蓝"
        }
    }
}
