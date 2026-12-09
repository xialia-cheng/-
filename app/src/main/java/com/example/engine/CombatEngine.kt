package com.example.engine

import com.example.data.GameData
import com.example.data.GameEventsAndSkills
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
    val firstStrikeCritBonus: Float = 0f,
    val shieldBoostPct: Float = 0f,
    val turnMpRegenBonus: Int = 0,
    val baseNonBurstAtk: Int = atk,
    val divineArmorDmgReduction: Float = 0f,
    val divineArmorVampPct: Float = 0f,
    val divineArmorTurnHpRegenPct: Float = 0f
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
    SUPER_ARTIFACT_SKILL,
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
    val skillLabel: String = "",
    val godPosition: GodPosition? = null,
    val superArtifact: SuperArtifact? = null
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
     * Strictly anchored Spirit Ring MP cost (Item 2):
     * Derived EXCLUSIVELY from the ring's own years, tier, slot index, and skill definition.
     * NEVER scales with player level, maxMp, Spirit Bones, or Soul Guide upgrades—only changes if
     * the ring itself is nurtured/upgraded in years.
     */
    fun anchoredRingBaseMpCost(ring: SpiritRing, skill: SpiritSkill): Int {
        val tier = ring.tier
        val yearAnchor = when (tier) {
            RingTier.TEN_YEAR -> 14 + (ring.years / 20)
            RingTier.HUNDRED_YEAR -> 24 + (ring.years / 75)
            RingTier.THOUSAND_YEAR -> 44 + (ring.years / 420)
            RingTier.TEN_THOUSAND_YEAR -> 82 + (ring.years / 2_100)
            RingTier.HUNDRED_THOUSAND_YEAR -> 152 + (ring.years / 8_500)
            RingTier.MILLION_YEAR -> 255 + ((ring.years - 1_000_000).coerceAtLeast(0) / 25_000)
            RingTier.GOD_RING -> 360 + ((ring.years - 1_000_000).coerceAtLeast(0) / 30_000)
        }
        val slotOffset = ring.slotIndex.coerceIn(0, 9) * 5
        return max(skill.mpCost, yearAnchor + slotOffset).coerceAtLeast(12)
    }

    fun effectiveMpCost(
        ring: SpiritRing,
        skill: SpiritSkill,
        @Suppress("UNUSED_PARAMETER") maxMp: Int = 0,
        iceFireClashActive: Boolean,
        isBonusSkill: Boolean = false,
        costReductionPct: Float = 0f
    ): Int {
        var cost = anchoredRingBaseMpCost(ring, skill)
        if (isBonusSkill) cost = (cost * 0.85f).roundToInt()
        if (iceFireClashActive) cost = (cost * 1.30f).roundToInt()
        cost = (cost * (1f - costReductionPct.coerceIn(0f, 0.50f))).roundToInt()
        return cost.coerceAtLeast(10)
    }

    /**
     * Unified combat MP cost shared identically between CombatScreen and GameViewModel:
     * combines anchored ring cost, Sea God domain reduction (via stats.mpCostReduction once),
     * MP_DRAIN_PRESSURE (+15%), and Avatar -15% same-element discount.
     */
    fun finalRingMpCost(
        ring: SpiritRing,
        skill: SpiritSkill,
        stats: DerivedStats,
        iceFireClashActive: Boolean,
        isBonusSkill: Boolean = false,
        avatarActive: Boolean = false,
        activeAffixes: List<AbyssAffix> = emptyList(),
        activeSoulElement: ElementType? = null
    ): Int {
        val base = effectiveMpCost(
            ring = ring,
            skill = skill,
            maxMp = stats.maxMp,
            iceFireClashActive = iceFireClashActive,
            isBonusSkill = isBonusSkill,
            costReductionPct = stats.mpCostReduction
        )
        val drainMult = if (AbyssAffix.MP_DRAIN_PRESSURE in activeAffixes) 1.15f else 1f
        val avatarDiscount = if (avatarActive && activeSoulElement != null &&
            (skill.element == activeSoulElement || ring.element == activeSoulElement)
        ) 0.85f else 1f
        return (base * drainMult * avatarDiscount).roundToInt().coerceAtLeast(10)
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

    fun ringSkillCooldown(tier: RingTier, isBonusSkill: Boolean = false, isAvatarSkill: Boolean = false): Int {
        if (isAvatarSkill && !isBonusSkill) {
            return if (tier == RingTier.MILLION_YEAR || tier == RingTier.GOD_RING) 4 else 5
        }
        return if (isBonusSkill) 3 else tier.skillCooldown
    }

    fun basicAttackMpRegen(maxMp: Int, talents: ReincarnationTalents = ReincarnationTalents()): Int {
        return max(18, (maxMp * (0.14f + talents.soulPoolLv * 0.015f)).roundToInt())
    }

    fun naturalTurnMpRegen(maxMp: Int, bonusFlatRegen: Int = 0): Int {
        return max(4, (maxMp * 0.015f).roundToInt()) + bonusFlatRegen.coerceAtLeast(0)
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
     * 10y: ~1.0x | 100y: ~1.25-1.52x | 1k: ~1.58-1.93x | 10k: ~2.05-2.50x | 100k: ~2.80-3.42x | 1M: ~3.85-4.70x | GOD: ~4.55x
     */
    fun ringYearPowerMultiplier(ringYears: Int, isGodRing: Boolean = false): Float {
        if (isGodRing) return RingTier.GOD_RING.skillPowerMult * 1.08f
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
        endless: EndlessRunState? = null,
        avatarActive: Boolean = false
    ): DerivedStats {
        val soul = GameData.soulById(player.activeSoulId)
        val rawRingBonusPct = player.activeRings.sumOf { it.tier.statBonusPct.toDouble() }.toFloat()
        val effRingBonus = if (rawRingBonusPct <= 4.5f) {
            rawRingBonusPct
        } else {
            4.5f + (rawRingBonusPct - 4.5f) * 0.35f
        }
        val heritageBonus = (player.heritageYears / 80_000f).coerceAtMost(0.85f)
        val evoBonus = if (player.isEvolved) 0.22f else 0f
        val evoDefBonus = if (player.isEvolved) 0.18f else 0f
        val evoMpMult = if (player.isEvolved) 1.12f else 1f
        val twinAtkBonus = if (player.twinSoulId != null) 0.10f else 0f
        val backlashMult = (1f - player.backlashPenaltyPct).coerceIn(0.58f, 1f)

        val effectiveBones = player.bones.values.map { CraftsmanAndGearEngine.effectiveBoneStats(it) }
        val boneHp = effectiveBones.sumOf { it.hp }
        val boneAtk = effectiveBones.sumOf { it.atk }
        val boneDef = effectiveBones.sumOf { it.def }
        val boneSpd = effectiveBones.sumOf { it.spd }
        val boneCrit = effectiveBones.sumOf { it.crit.toDouble() }.toFloat()
        val boneDodge = effectiveBones.sumOf { it.dodge.toDouble() }.toFloat()
        val boneSkillDmg = effectiveBones.sumOf { it.skillDmg.toDouble() }.toFloat()

        val effectiveGuides = player.soulGuides.values.map { CraftsmanAndGearEngine.effectiveSoulGuideStats(it) }
        val guideHp = effectiveGuides.sumOf { it.hp }
        val guideAtk = effectiveGuides.sumOf { it.atk }
        val guideDef = effectiveGuides.sumOf { it.def }
        val guideSpd = effectiveGuides.sumOf { it.spd }
        val guideCrit = effectiveGuides.sumOf { it.crit.toDouble() }.toFloat()
        val guideSkillDmg = effectiveGuides.sumOf { it.skillDmg.toDouble() }.toFloat()
        val guideArmorPen = effectiveGuides.sumOf { it.armorPenPct.toDouble() }.toFloat()
        val guideShieldBoost = effectiveGuides.sumOf { it.shieldBoostPct.toDouble() }.toFloat()
        val guideMpRegen = effectiveGuides.sumOf { it.mpRegenPerTurn }

        val extBone = player.externalBone
        val extScale = if (extBone != null) (1f + extBone.years / 20_000f).coerceAtMost(11.0f) else 0f
        val extAtk = if (extBone != null) (14 * extScale).roundToInt() else 0
        val extHp = if (extBone != null) (60 * extScale).roundToInt() else 0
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

        val nineTreasureAdd = if ((activeEndless?.nineTreasureScrollFloors ?: 0) > 0) 0.30f else 0f
        val maryAtk = if ((activeEndless?.bloodyMaryFloors ?: 0) > 0) 0.25f else 0f
        val maryDefPenalty = if ((activeEndless?.bloodyMaryFloors ?: 0) > 0) -0.20f else 0f
        val ruleAtk = activeEndless?.godRuleAtkBonus ?: 0f
        val ruleDef = activeEndless?.godRuleDefBonus ?: 0f
        val tridentSkill = if (activeEndless?.goldenTridentPassive == true) 0.15f else 0f
        val asuraCritDmg = if ((activeEndless?.asuraTempSwordFloors ?: 0) > 0) 0.50f else 0f

        val activeDomain = if (player.godhood.unlocked && player.godhood.domainTurnsLeft > 0) player.godhood.activeDomainPosition else null
        val godBaseAtkAdd = if (player.godhood.unlocked) 0.12f else 0f
        val godRankBonus = if (player.godhood.unlocked) player.godhood.divineRank.statBonusPct else 0f
        val godResonanceBonus = if (player.godhood.unlocked) player.godhood.divineResonanceLv * 0.02f else 0f
        val godDomainCrit = if (activeDomain == GodPosition.DESTRUCTION_GOD) 0.20f else 0f
        val godDomainCritDmg = if (activeDomain == GodPosition.DESTRUCTION_GOD) 0.40f else 0f
        val godDomainMpRed = if (activeDomain == GodPosition.SEA_GOD) 0.30f else 0f
        val slaughterDomainBonus = if (player.slaughterDomainUnlocked) 0.10f else 0f

        // Form multipliers moved into additive base pool (no gear inflation)
        val formHpAdd = when (soul.form) {
            SoulForm.BEAST -> 0.10f
            SoulForm.PLANT -> 0.08f
            else -> 0f
        }
        val formAtkAdd = if (soul.form == SoulForm.BEAST) 0.08f else 0f
        val formMpMult = if (soul.form == SoulForm.SPECIAL) 1.12f else 1f
        val formCritBonus = if (soul.form == SoulForm.TOOL) 0.08f else 0f

        // Divine Armor additive budget (100% primary + 30% secondary resonance when Dual-God is unlocked)
        val primaryArmor = if (player.godhood.unlocked) player.godhood.divineArmor else null
        val secondaryArmor = if (player.godhood.unlocked && player.godhood.secondaryLocked) player.godhood.secondaryDivineArmor else null
        val armorHpAdd = (primaryArmor?.hpPct ?: 0f) + (secondaryArmor?.hpPct ?: 0f) * 0.30f
        val armorAtkAdd = (primaryArmor?.atkPct ?: 0f) + (secondaryArmor?.atkPct ?: 0f) * 0.30f
        val armorDefAdd = (primaryArmor?.defPct ?: 0f) + (secondaryArmor?.defPct ?: 0f) * 0.30f
        val armorCritAdd = (primaryArmor?.critBonus ?: 0f) + (secondaryArmor?.critBonus ?: 0f) * 0.30f
        val armorCritDmgAdd = (primaryArmor?.critDmgBonus ?: 0f) + (secondaryArmor?.critDmgBonus ?: 0f) * 0.30f
        val armorDodgeAdd = 0f
        val armorPenAdd = (primaryArmor?.armorPenBonus ?: 0f) + (secondaryArmor?.armorPenBonus ?: 0f) * 0.30f
        val armorDmgRed = ((primaryArmor?.dmgReductionPct ?: 0f) + (secondaryArmor?.dmgReductionPct ?: 0f) * 0.30f).coerceAtMost(0.32f)
        val armorVamp = ((primaryArmor?.vampPct ?: 0f) + (secondaryArmor?.vampPct ?: 0f) * 0.30f).coerceAtMost(0.25f)
        val armorTurnRegen = ((primaryArmor?.turnHpRegenPct ?: 0f) + (secondaryArmor?.turnHpRegenPct ?: 0f) * 0.30f).coerceAtMost(0.15f)
        val armorSkillDmg = (primaryArmor?.skillDmgBonus ?: 0f) + (secondaryArmor?.skillDmgBonus ?: 0f) * 0.30f

        // Unique Martial Soul Passives
        val dragonizationAdd = if (soul.id == "blue_lightning_dragon") {
            when {
                player.level >= 90 -> 0.25f
                player.level >= 60 -> 0.16f
                player.level >= 30 -> 0.08f
                else -> 0f
            }
        } else 0f
        val dragonShieldBreakAdd = if (soul.id == "blue_lightning_dragon") {
            when {
                player.level >= 90 -> 0.30f
                player.level >= 60 -> 0.20f
                player.level >= 30 -> 0.10f
                else -> 0f
            }
        } else 0f
        val luanPiFengAdd = if (soul.id == "clear_sky_hammer") {
            luanPiFengStacks.coerceIn(0, 5) * 0.06f
        } else 0f
        val blueSilverPen = if (soul.id == "blue_silver_grass") 0.06f else 0f
        val spiritEyesCrit = if (soul.id == "spirit_eyes") 0.10f else 0f
        val spiritEyesCritDmg = if (soul.id == "spirit_eyes") 0.20f else 0f
        val swiftSwallowDodge = if (soul.id == "swift_swallow") 0.14f else 0f
        val activeEvasionBonus = if (evasionBoostTurns > 0) 0.45f else 0f
        val shatterAtkAdd = if (shatterBuffTurns > 0 && soul.canShatterRings) 0.65f else 0f
        val avatarAtkAdd = if (avatarActive) 0.50f else 0f

        val talentHpAdd = talents.ironBodyLv * 0.06f
        val talentDefAdd = talents.ironBodyLv * 0.05f
        val talentMpMult = 1f + talents.soulPoolLv * 0.06f
        val ringMpMult = 1f + (rawRingBonusPct * 0.16f).coerceAtMost(1.35f)

        val endlessHpAdd = (blessHp + nineTreasureAdd).coerceAtLeast(-0.5f)
        val endlessAtkAdd = (toolAtkPct + blessAtk + nineTreasureAdd + maryAtk + ruleAtk + slaughterDomainBonus).coerceAtLeast(-0.5f)
        val endlessDefAdd = (toolDefPct + blessDef + nineTreasureAdd + maryDefPenalty + ruleDef).coerceAtLeast(-0.5f)

        // Decoupled Base Additive Pool (applied to hero level stats; Divine Armor stays strictly additive!)
        val baseHpMult = (1f + effRingBonus * 0.55f + heritageBonus + evoBonus + formHpAdd + talentHpAdd + godRankBonus + godResonanceBonus + armorHpAdd + endlessHpAdd).coerceAtLeast(0.6f)
        val baseAtkMult = (1f + effRingBonus * 0.60f + heritageBonus + evoBonus + formAtkAdd + twinAtkBonus + dragonizationAdd + godBaseAtkAdd + godRankBonus + godResonanceBonus + armorAtkAdd + endlessAtkAdd).coerceAtLeast(0.6f)
        val baseDefMult = (1f + effRingBonus * 0.45f + evoDefBonus + talentDefAdd + godRankBonus + godResonanceBonus * 0.6f + armorDefAdd + endlessDefAdd).coerceAtLeast(0.55f)

        // Dampened Gear Resonance Multiplier (applied to flat bone/guide/ext bonuses, prevents 400x runaway)
        val gearResonance = (1f + minOf(0.85f, effRingBonus * 0.10f + heritageBonus * 0.25f) + godRankBonus * 0.45f + endlessHpAdd * 0.25f).coerceIn(1f, 2.5f)
        val gearAtkResonance = (1f + minOf(0.85f, effRingBonus * 0.10f + heritageBonus * 0.25f) + godRankBonus * 0.45f + (toolAtkPct + blessAtk + nineTreasureAdd + ruleAtk) * 0.25f).coerceIn(1f, 2.5f)
        val gearDefResonance = (1f + minOf(0.70f, effRingBonus * 0.08f + heritageBonus * 0.20f) + godRankBonus * 0.35f).coerceIn(1f, 2.2f)

        val rawMaxHp = (player.maxHp * baseHpMult + (boneHp + guideHp + extHp) * gearResonance) * backlashMult * (if (avatarActive) 1.50f else 1f)
        val maxHp = rawMaxHp.roundToInt().coerceAtLeast(60)
        val maxMp = ((player.maxMp * ringMpMult) * evoMpMult * formMpMult * talentMpMult * (1f + nineTreasureAdd))
            .roundToInt().coerceAtLeast(60)

        val nonBurstAtk = (player.baseAtk * baseAtkMult + (boneAtk + guideAtk + extAtk) * gearAtkResonance)
            .roundToInt().coerceAtLeast(10)
        val burstAtkAdd = luanPiFengAdd + shatterAtkAdd + avatarAtkAdd
        val atk = (nonBurstAtk * (1f + burstAtkAdd)).roundToInt().coerceAtLeast(10)

        val def = ((player.baseDef * baseDefMult + (boneDef + guideDef) * gearDefResonance) * (if (avatarActive) 1.50f else 1f))
            .roundToInt().coerceAtLeast(5)
        val spdRaw = player.baseSpd + boneSpd + guideSpd + (player.activeRings.size * 2) + talents.agilityStepLv * 2
        val spd = if (avatarActive) (spdRaw * 1.50f).roundToInt() else spdRaw

        val rawCrit = player.baseCrit + formCritBonus + spiritEyesCrit + boneCrit + guideCrit + toolCrit + blessCrit + godDomainCrit + armorCritAdd +
            (if (avatarActive) 0.15f else 0f) + talents.critMasteryLv * 0.035f
        val crit = rawCrit.coerceIn(0.05f, 0.92f)
        val critOverflow = (rawCrit - 0.92f).coerceAtLeast(0f)
        val critMult = 1.65f + spiritEyesCritDmg + asuraCritDmg + godDomainCritDmg + armorCritDmgAdd +
            (if (avatarActive) 0.25f else 0f) + talents.critMasteryLv * 0.08f + critOverflow * 1.20f

        val dodge = (0.05f + boneDodge + extDodge + swiftSwallowDodge + activeEvasionBonus + armorDodgeAdd +
            (if (avatarActive) 0.08f else 0f) + talents.agilityStepLv * 0.02f).coerceIn(0f, 0.68f)
        val skillBonus = boneSkillDmg + guideSkillDmg + extDmg + toolSkillDmg + blessSkill + tridentSkill + armorSkillDmg + talents.gearResonanceLv * 0.06f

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
            extraArmorPen = ((talents.armorBreakLv * 0.03f + guideArmorPen + armorPenAdd + blueSilverPen).coerceAtMost(0.45f) + (if (activeEndless?.rakshasaPactActive == true) 0.15f else 0f)).coerceAtMost(0.60f),
            shieldBreakBonus = talents.armorBreakLv * 0.10f + dragonShieldBreakAdd,
            elemAffinityBonus = talents.elemAffinityLv * 0.04f,
            dotDmgBonus = talents.elemAffinityLv * 0.06f + (if (activeEndless?.rakshasaPactActive == true) 0.50f else 0f),
            mpCostReduction = (talents.spiritCostCtrlLv * 0.04f + blessMpRed + godDomainMpRed).coerceAtMost(0.50f),
            openingShieldPct = talents.ironBodyLv * 0.03f,
            firstStrikeCritBonus = talents.agilityStepLv * 0.02f,
            shieldBoostPct = guideShieldBoost.coerceAtMost(0.60f),
            turnMpRegenBonus = guideMpRegen,
            baseNonBurstAtk = nonBurstAtk,
            divineArmorDmgReduction = armorDmgRed,
            divineArmorVampPct = armorVamp,
            divineArmorTurnHpRegenPct = armorTurnRegen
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
        val levelBase = (template.fixedLevel ?: when {
            template.isBoss -> max(playerLevel + 2, (stageIndex + 1) * 14)
            template.isElite -> max(playerLevel + 1, stageIndex * 13 + 6)
            else -> max(playerLevel, stageIndex * 12 + 3)
        }).coerceIn(1, 108)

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

        // Calibrated enemy tier scaling matching v11 progression
        val tierHpMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.15f
            RingTier.THOUSAND_YEAR -> 1.50f
            RingTier.TEN_THOUSAND_YEAR -> 2.10f
            RingTier.HUNDRED_THOUSAND_YEAR -> 3.15f
            RingTier.MILLION_YEAR -> 4.65f
            RingTier.GOD_RING -> 5.40f
        }
        val tierAtkMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.10f
            RingTier.THOUSAND_YEAR -> 1.32f
            RingTier.TEN_THOUSAND_YEAR -> 1.62f
            RingTier.HUNDRED_THOUSAND_YEAR -> 2.02f
            RingTier.MILLION_YEAR -> 2.52f
            RingTier.GOD_RING -> 2.85f
        }
        val tierDefMult = when (intendedTier) {
            RingTier.TEN_YEAR -> 1.00f
            RingTier.HUNDRED_YEAR -> 1.10f
            RingTier.THOUSAND_YEAR -> 1.28f
            RingTier.TEN_THOUSAND_YEAR -> 1.56f
            RingTier.HUNDRED_THOUSAND_YEAR -> 1.92f
            RingTier.MILLION_YEAR -> 2.35f
            RingTier.GOD_RING -> 2.65f
        }

        val earlyRamp = when (stageIndex) {
            0 -> 0.50f
            1 -> 0.75f
            else -> 1.00f
        }
        val effectiveHpMult = 1f + (difficulty.enemyHpMult - 1f) * earlyRamp
        val effectiveAtkMult = 1f + (difficulty.enemyAtkMult - 1f) * earlyRamp

        // Intra-tier year progress so 31.5万年 God Trial Bosses clearly scale above 10万年 bosses
        val minY = intendedTier.minYears.coerceAtLeast(10).toDouble()
        val maxY = intendedTier.maxYears.coerceAtLeast(intendedTier.minYears + 1).toDouble()
        val intraYearProgress = (kotlin.math.ln(years.toDouble().coerceIn(minY, maxY) / minY) /
            kotlin.math.ln(maxY / minY)).toFloat().coerceIn(0f, 1f)
        val yearIntraHpMult = 1f + intraYearProgress * 0.42f
        val yearIntraAtkMult = 1f + intraYearProgress * 0.34f
        val yearIntraDefMult = 1f + intraYearProgress * 0.28f

        val growth = 1f + levelBase * 0.20f + (levelBase * levelBase) * 0.0062f
        val endgameScale = 1f + ((levelBase - 45).coerceAtLeast(0) / 55f) * 0.65f
        val maxHp = (142f * growth * endgameScale * template.hpScale * tierHpMult * yearIntraHpMult * effectiveHpMult)
            .roundToInt().coerceAtLeast(65)
        val atk = (16f * growth * endgameScale * 0.72f * template.atkScale * tierAtkMult * yearIntraAtkMult * effectiveAtkMult)
            .roundToInt().coerceAtLeast(10)
        val def = (9.5f * growth * 0.66f * template.defScale * tierDefMult * yearIntraDefMult)
            .roundToInt().coerceAtLeast(6)
        val initialShield = when {
            template.isBoss -> (maxHp * 0.22f).roundToInt()
            template.isSpiritMaster && template.presetRingYears.size >= 7 -> (maxHp * 0.14f).roundToInt()
            else -> 0
        }

        val spiritRings = if (template.isSpiritMaster && template.presetRingYears.isNotEmpty()) {
            val usedNames = mutableSetOf<String>()
            template.presetRingYears.mapIndexed { idx, rYears ->
                val presetPrimary = template.presetSkills.getOrNull(idx)
                val rElem = presetPrimary?.element
                    ?: if (idx % 2 == 1 && template.secondaryElement != null) template.secondaryElement else template.element
                val primary = if (presetPrimary != null) {
                    usedNames += presetPrimary.baseName
                    GameEventsAndSkills.refreshSkillForRingYears(presetPrimary, rYears, idx, false)
                } else if (idx == 6) {
                    val mElem = template.martialSoulId?.let { GameData.soulById(it).element } ?: rElem
                    GameEventsAndSkills.createMartialSoulAvatarSkill(mElem, rYears).also { usedNames += it.baseName }
                } else {
                    GameData.generateSkillForElement(
                        element = rElem,
                        years = rYears,
                        slotIndex = idx,
                        isBonus = false,
                        excludeBaseNames = usedNames
                    ).also { usedNames += it.baseName }
                }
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
                    element = primary.element,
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
        isSacrifice: Boolean = false,
        activeSoulElement: ElementType? = null,
        activeSoulName: String = ""
    ): PendingRingDrop {
        val years = if (isSacrifice) 100_000 else enemy.ringYears
        val isSeventh = slotHint == 6 && activeSoulElement != null
        val primary = if (slotHint == 6 && activeSoulElement != null) activeSoulElement else enemy.template.element
        val secondary = when {
            isSeventh && years >= 100_000 && enemy.template.element != primary -> enemy.template.element
            isSeventh && years >= 100_000 -> enemy.template.secondaryElement?.takeIf { it != primary }
            else -> enemy.template.secondaryElement
        }
        val skill = if (isSeventh) {
            GameEventsAndSkills.createMartialSoulAvatarSkill(primary, years, activeSoulName)
        } else {
            GameData.generateSkillForElement(
                element = primary,
                years = years,
                slotIndex = slotHint,
                isBonus = false,
                excludeBaseNames = ownedSkillBaseNames
            )
        }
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
        affinityBonusPct: Float = 0f,
        enemyLevel: Int = 1,
        isGodRing: Boolean = false
    ): Pair<Int, Boolean> {
        val tier = when {
            isGodRing -> RingTier.GOD_RING
            ringYears > 0 -> RingTier.fromYears(ringYears)
            else -> RingTier.TEN_YEAR
        }
        val affinityMult = if (isSameElement) (1.25f + affinityBonusPct) else 1.0f
        val yearMult = ringYearPowerMultiplier(ringYears, isGodRing)
        val base = atk * skillMultiplier * yearMult * affinityMult * (1f + skillBonusPct)

        val totalPen = (armorPenPct + tier.extraArmorPen + if (enemyArmorShred) 0.25f else 0f).coerceIn(0f, 0.75f)
        val effectiveDef = (enemyDef * (1f - totalPen)).coerceAtLeast(0f)
        val playerArmorK = max(110f, atk * 0.42f + enemyLevel * 6.5f)
        val mitigation = (playerArmorK / (playerArmorK + effectiveDef)).coerceIn(0.14f, 1.0f)

        val isCrit = Random.nextFloat() < critChance
        val appliedCrit = if (isCrit) critMult + (if (tier.ordinal >= RingTier.THOUSAND_YEAR.ordinal) 0.10f else 0f) else 1f
        val variance = 0.95f + Random.nextFloat() * 0.10f
        val normalPart = base * (1f - tier.trueDmgPct) * mitigation * appliedCrit * variance
        val truePart = base * tier.trueDmgPct * appliedCrit * variance
        val finalDmg = max(1, (normalPart + truePart).roundToInt())
        return finalDmg to isCrit
    }

    /**
     * Calibrated diminishing-returns enemy damage formula (Item 1):
     * - Armor constant K scales with enemy threat (enemyAtk + enemyLevel) so stacking DEF/Shield yields
     *   clear, tangible mitigation without letting endgame defense collapse a 31.5万年 Boss down to 3% damage.
     * - High-year beasts & Bosses gain inherent armor penetration and a guaranteed breach floor.
     */
    fun calculateEnemyDamage(
        enemyAtk: Int,
        isSpecial: Boolean,
        playerDef: Int,
        enemyCursed: Boolean,
        isEnraged: Boolean = false,
        enemyLevel: Int = 1,
        enemyRingYears: Int = 100,
        isBoss: Boolean = false
    ): Int {
        val atkMult = (if (isSpecial) 1.92f else 1.0f) *
            (if (enemyCursed) 0.72f else 1f) *
            (if (isEnraged) 1.22f else 1f)
        val tier = RingTier.fromYears(enemyRingYears.coerceAtLeast(10))
        val tierPen = when (tier) {
            RingTier.TEN_YEAR -> 0.00f
            RingTier.HUNDRED_YEAR -> 0.02f
            RingTier.THOUSAND_YEAR -> 0.06f
            RingTier.TEN_THOUSAND_YEAR -> 0.12f
            RingTier.HUNDRED_THOUSAND_YEAR -> 0.22f
            RingTier.MILLION_YEAR -> 0.30f
            RingTier.GOD_RING -> 0.34f
        }
        val enemyPen = (tierPen + if (isBoss) 0.10f else 0f).coerceAtMost(0.42f)
        val safeDef = playerDef.coerceAtLeast(0)
        val effectiveDef = safeDef * (1f - enemyPen)
        val armorK = max(95f, enemyAtk * 0.72f + enemyLevel * 10f)
        val minPassThrough = when {
            isBoss && enemyRingYears >= 100_000 -> 0.34f
            isBoss -> 0.28f
            enemyRingYears >= 10_000 -> 0.24f
            else -> 0.20f
        }
        val mitigation = (armorK / (armorK + effectiveDef)).coerceIn(minPassThrough, 1.0f)
        val variance = 0.94f + Random.nextFloat() * 0.12f
        return max(1, (enemyAtk * atkMult * mitigation * variance).roundToInt())
    }

    /**
     * Calibrated Spirit Master Bot skill damage formula using matching diminishing armor-K mitigation:
     * Bounded strictly below boss one-shot territory so multi-ring AI duels feel authentic and fair.
     */
    fun calculateBotSkillDamage(
        enemyAtk: Int,
        ring: SpiritRing,
        skill: SpiritSkill,
        playerDef: Int,
        enemyCursed: Boolean,
        isEnraged: Boolean = false,
        enemyLevel: Int = 40
    ): Int {
        val tierScale = when (ring.tier) {
            RingTier.TEN_YEAR -> 1.12f
            RingTier.HUNDRED_YEAR -> 1.24f
            RingTier.THOUSAND_YEAR -> 1.38f
            RingTier.TEN_THOUSAND_YEAR -> 1.56f
            RingTier.HUNDRED_THOUSAND_YEAR -> 1.78f
            RingTier.MILLION_YEAR -> 1.92f
            RingTier.GOD_RING -> 2.08f
        }
        val hitScale = if (skill.hitCount > 1) skill.multiplier * skill.hitCount else skill.multiplier
        val skillFactor = (0.90f + (hitScale - 1.2f).coerceIn(0f, 0.8f) * 0.22f)
        val pen = (skill.armorPenPct * 0.45f).coerceIn(0f, 0.25f)
        val effectiveDef = (playerDef.coerceAtLeast(0) * (1f - pen)).coerceAtLeast(0f)
        val armorK = max(100f, enemyAtk * 0.65f + enemyLevel * 8f)
        val mitigation = (armorK / (armorK + effectiveDef)).coerceIn(0.22f, 1.0f)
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
        RingTier.HUNDRED_THOUSAND_YEAR, RingTier.MILLION_YEAR, RingTier.GOD_RING -> 4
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
        // Prioritize 7th-ring Martial Soul Avatar when below 78% HP if not active
        val avatarReady = ready.firstOrNull {
            it.skill.effectType == SkillEffectType.MARTIAL_SOUL_AVATAR && enemy.avatarTurns <= 0 && hpPct < 0.78f
        }
        val chosenRing = if (avatarReady != null) {
            avatarReady
        } else if (hpPct < 0.45f) {
            ready.firstOrNull { it.skill.healPct > 0f || it.skill.shieldPct > 0f || (it.bonusSkill?.healPct ?: 0f) > 0f || (it.bonusSkill?.shieldPct ?: 0f) > 0f }
                ?: ready.maxByOrNull { it.years }!!
        } else if (playerShield > 0) {
            ready.lastOrNull { it.skill.armorPenPct > 0f || it.skill.effectType == SkillEffectType.ARMOR_SHRED }
                ?: ready.maxByOrNull { it.years }!!
        } else {
            val sorted = ready.sortedByDescending { it.years }
            if (sorted.size >= 2 && enemy.turnCounter % 2 == 1) sorted[1] else sorted[0]
        }

        val chosenSkill = if (chosenRing.bonusSkill != null &&
            chosenRing.skill.effectType != SkillEffectType.MARTIAL_SOUL_AVATAR &&
            ((hpPct < 0.45f && (chosenRing.bonusSkill.healPct > 0f || chosenRing.bonusSkill.shieldPct > 0f)) || enemy.turnCounter % 2 == 1)
        ) {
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
