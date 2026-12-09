package com.example.engine

import com.example.data.GameData
import com.example.data.GameEventsAndSkills
import com.example.model.*
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure domain engine for Endless Abyss scaling, Affixes, Blessings, Spirit Tools,
 * Godhood combat mechanics (Divine Power, Dual God Positions, Divine Domains, Super Artifacts,
 * Divine Sense Interrupts, Million-Year Ring Sublimation), and Scroll offset helpers.
 */
object EndlessAndGodhoodEngine {

    /**
     * Endless scaling curve: Scale(F) = 1 + 0.18*F + 0.012*F^1.65.
     * Computed in Double and bounded safely to prevent overflow at extreme floors.
     */
    fun floorScale(floor: Int): Float {
        val f = floor.coerceAtLeast(1).toDouble()
        val raw = 1.0 + 0.18 * f + 0.012 * f.pow(1.65)
        return raw.coerceIn(1.0, 2500.0).toFloat()
    }

    fun isBossFloor(floor: Int): Boolean = floor > 0 && floor % 10 == 0

    fun isEliteFloor(floor: Int): Boolean = floor > 0 && floor % 5 == 0 && floor % 10 != 0

    fun rollAffixesForFloor(
        floor: Int,
        current: List<AbyssAffix>,
        purifiedCount: Int = 0
    ): List<AbyssAffix> {
        if (floor < 11) return emptyList()
        val rawTarget = ((floor - 1) / 10).coerceIn(1, 3)
        val targetCount = (rawTarget - purifiedCount.coerceAtLeast(0)).coerceIn(0, 3)
        if (current.size >= targetCount) return current.take(targetCount)
        val result = current.toMutableList()
        val candidates = AbyssAffix.entries.filter { it !in result }.shuffled()
        for (affix in candidates) {
            if (result.size >= targetCount) break
            result += affix
        }
        return result
    }

    val allBlessings: List<AbyssBlessing> = listOf(
        AbyssBlessing("blessing_haotian", "昊天破城势", "攻击 +14%，主动魂技伤害 +18%", atkPct = 0.14f, skillDmgPct = 0.18f),
        AbyssBlessing("blessing_glaze", "九宝护体诀", "生命上限 +18%，防御 +16%", defPct = 0.16f, maxHpPct = 0.18f),
        AbyssBlessing("blessing_purple_eye", "紫极魔瞳意", "暴击率 +9%，魂技伤害 +12%", critBonus = 0.09f, skillDmgPct = 0.12f),
        AbyssBlessing("blessing_sea_heart", "瀚海乾坤息", "魂技耗蓝 -14%，神力获取 +6", mpCostReducePct = 0.14f, divineGainBonus = 6),
        AbyssBlessing("blessing_asura_fury", "修罗杀神意", "攻击 +18%，暴击率 +5%", atkPct = 0.18f, critBonus = 0.05f),
        AbyssBlessing("blessing_life_spring", "生命女神赐福", "生命上限 +22%，神力获取 +4", maxHpPct = 0.22f, divineGainBonus = 4),
        AbyssBlessing("blessing_titan_core", "泰坦不动身", "防御 +22%，生命上限 +12%", defPct = 0.22f, maxHpPct = 0.12f),
        AbyssBlessing("blessing_angel_grace", "六翼圣光印", "攻击 +10%，防御 +10%，暴击率 +6%", atkPct = 0.10f, defPct = 0.10f, critBonus = 0.06f),
        AbyssBlessing("blessing_dragon_soul", "龙神共鸣纹", "魂技伤害 +24%，神力获取 +8", skillDmgPct = 0.24f, divineGainBonus = 8),
        AbyssBlessing("blessing_phantom_step", "鬼影迷踪步", "暴击率 +8%，防御 +12%，耗蓝 -8%", defPct = 0.12f, critBonus = 0.08f, mpCostReducePct = 0.08f)
    )

    fun rollBlessingChoices(existing: List<AbyssBlessing>): List<AbyssBlessing> {
        val existingIds = existing.map { it.id }.toSet()
        val unpicked = allBlessings.filter { it.id !in existingIds }.shuffled()
        return if (unpicked.size >= 3) unpicked.take(3) else allBlessings.shuffled().take(3)
    }

    private val toolPrefixes = listOf("明德七级", "聚能定装", "诸葛神弩式", "虚空烈焰", "银月沉星", "星斗镇魂")
    private val toolNames = listOf("魂导炮心", "护体魂导盾", "破甲魂导刃", "增幅魂导核心", "雷霆连发匣")

    fun generateSpiritTool(floor: Int, minRarity: ToolRarity = ToolRarity.RARE): SpiritTool {
        val rolledRarity = when {
            floor >= 35 -> listOf(ToolRarity.EPIC, ToolRarity.LEGENDARY, ToolRarity.MYTHIC).random()
            floor >= 15 -> listOf(ToolRarity.RARE, ToolRarity.EPIC, ToolRarity.LEGENDARY).random()
            else -> listOf(ToolRarity.RARE, ToolRarity.EPIC).random()
        }
        val rarity = if (rolledRarity.ordinal < minRarity.ordinal) minRarity else rolledRarity
        val s = rarity.scaleMult
        return SpiritTool(
            id = "tool_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
            name = "${toolPrefixes.random()} · ${toolNames.random()}",
            rarity = rarity,
            enhanceLv = 0,
            atkPct = 0.06f * s,
            defPct = 0.05f * s,
            critBonus = 0.03f * s,
            skillDmgPct = 0.08f * s
        )
    }

    fun reforgeSpiritTool(tool: SpiritTool): SpiritTool {
        val nextRarity = when (tool.rarity) {
            ToolRarity.RARE -> ToolRarity.EPIC
            ToolRarity.EPIC -> ToolRarity.LEGENDARY
            ToolRarity.LEGENDARY -> ToolRarity.MYTHIC
            ToolRarity.MYTHIC -> ToolRarity.MYTHIC
        }
        val upgraded = nextRarity.ordinal > tool.rarity.ordinal
        val ratio = nextRarity.scaleMult / tool.rarity.scaleMult
        return tool.copy(
            rarity = nextRarity,
            enhanceLv = maxOf(
                tool.enhanceLv,
                (tool.enhanceLv + if (upgraded) 1 else 2).coerceAtMost(CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL)
            ),
            atkPct = tool.atkPct * ratio + 0.02f,
            defPct = tool.defPct * ratio + 0.02f,
            critBonus = (tool.critBonus * ratio + 0.01f).coerceAtMost(0.28f),
            skillDmgPct = tool.skillDmgPct * ratio + 0.03f
        )
    }

    fun computeEndlessScore(floor: Int, player: PlayerState): Int {
        val safeFloor = floor.coerceAtLeast(1)
        val count100k = player.activeRings.count { !it.isGodRing && it.years in 100_000 until 1_000_000 }
        val count1m = player.activeRings.count { !it.isGodRing && it.years >= 1_000_000 }
        val godBonus = if (player.godhood.unlocked) 1200 else 0
        return safeFloor * 1000 + player.level * 15 + count100k * 350 + count1m * 800 + godBonus
    }

    fun buildRingSummary(player: PlayerState): String {
        val rings = player.activeRings
        if (rings.isEmpty()) return "0环·初醒"
        val groups = rings.groupingBy { it.tier }.eachCount()
        val parts = listOf(
            RingTier.GOD_RING to "神",
            RingTier.MILLION_YEAR to "金",
            RingTier.HUNDRED_THOUSAND_YEAR to "红",
            RingTier.TEN_THOUSAND_YEAR to "黑",
            RingTier.THOUSAND_YEAR to "紫",
            RingTier.HUNDRED_YEAR to "黄",
            RingTier.TEN_YEAR to "白"
        ).mapNotNull { (tier, ch) ->
            val cnt = groups[tier] ?: 0
            if (cnt > 0) "$cnt$ch" else null
        }
        return "${rings.size}环(${parts.joinToString("")})"
    }

    fun createRoguelikeStartPlayer(
        soulId: String,
        talents: ReincarnationTalents = ReincarnationTalents()
    ): PlayerState {
        val soul = GameData.soulById(soulId)
        val starterYears = listOf(420, 880, 2_100)
        val used = mutableSetOf<String>()
        val starterRings = starterYears.mapIndexed { idx, yrs ->
            val sk = GameEventsAndSkills.generateUniqueSkillForElement(
                element = soul.element,
                years = yrs,
                slotIndex = idx,
                isBonus = false,
                excludeBaseNames = used
            ).also { used += it.baseName }
            SpiritRing(
                id = "endless_init_${idx}_${System.currentTimeMillis()}",
                slotIndex = idx,
                years = yrs,
                element = soul.element,
                sourceBeast = "深渊初始试炼兽",
                skill = sk
            )
        }
        // SoulForm multipliers are applied once inside CombatEngine.computeDerivedStats (no double stacking)
        val startHp = (soul.baseHp * 5.2f).roundToInt().coerceAtLeast(920)
        val startMp = 260
        val basePlayer = PlayerState(
            martialSoulId = soul.id,
            difficulty = GameDifficulty.NORMAL,
            innatePower = (8 + talents.innateBoostLv).coerceAtMost(10),
            level = 30,
            maxHp = startHp,
            hp = startHp,
            maxMp = startMp,
            mp = startMp,
            baseAtk = (soul.baseAtk * 3.1f).roundToInt().coerceAtLeast(75),
            baseDef = (soul.baseDef * 2.8f).roundToInt().coerceAtLeast(40),
            baseSpd = (soul.baseSpd + 6).coerceAtLeast(18),
            baseCrit = (soul.baseCrit + 0.04f).coerceIn(0.10f, 0.22f),
            gold = 220 + talents.startingGoldLv * 50,
            potions = 4,
            rings = starterRings,
            soulGuides = emptyMap(),
            spiritTool = generateSpiritTool(1, ToolRarity.RARE),
            currentStageIndex = 2
        )
        val derived = CombatEngine.computeDerivedStats(basePlayer, talents)
        return basePlayer.copy(hp = derived.maxHp, mp = derived.maxMp)
    }

    /** Creates the 10th Innate God Ring (slotIndex = 9, isGodRing = true) bound to the player's primary GodPosition. */
    fun createInnateGodRing(
        primary: GodPosition,
        secondary: GodPosition? = null
    ): SpiritRing {
        val (primarySkill, bonusSkill) = when (primary) {
            GodPosition.SEA_GOD -> SpiritSkill(
                id = "god_ring_sea_1", name = "神环·沧海镇魂潮",
                description = "本命神环神技：唤起瀚海神潮贯穿敌阵，高概率冰封并削减护甲",
                element = ElementType.ICE, multiplier = 1.62f, mpCost = 370,
                effectType = SkillEffectType.FREEZE_STRIKE, hitCount = 1,
                statusChance = 0.72f, armorPenPct = 0.28f, baseName = "沧海镇魂潮"
            ) to SpiritSkill(
                id = "god_ring_sea_2", name = "神环·瀚海神盾障",
                description = "神环附技：凝聚神圣瀚海壁垒重击敌人并获26%神盾",
                element = ElementType.ICE, multiplier = 1.44f, mpCost = 320,
                effectType = SkillEffectType.SHIELD_SLAM, hitCount = 1,
                shieldPct = 0.26f, armorPenPct = 0.20f, baseName = "瀚海神盾障"
            )
            GodPosition.ASURA_GOD -> SpiritSkill(
                id = "god_ring_asura_1", name = "神环·修罗灭魂斩",
                description = "本命神环神技：凝聚修罗杀意三连血斩，附带极高破甲",
                element = ElementType.METAL, multiplier = 0.62f, mpCost = 390,
                effectType = SkillEffectType.MULTI_HIT, hitCount = 3,
                armorPenPct = 0.36f, baseName = "修罗灭魂斩"
            ) to SpiritSkill(
                id = "god_ring_asura_2", name = "神环·血狱断罪破",
                description = "神环附技：重击并施加深度破甲与血狱诅咒",
                element = ElementType.DARK, multiplier = 1.50f, mpCost = 330,
                effectType = SkillEffectType.ARMOR_SHRED, hitCount = 1,
                statusChance = 0.78f, armorPenPct = 0.30f, baseName = "血狱断罪破"
            )
            GodPosition.ANGEL_GOD -> SpiritSkill(
                id = "god_ring_angel_1", name = "神环·炽阳圣炎劫",
                description = "本命神环神技：神圣烈日焚世重击，叠加炽热灼烧并净化自身",
                element = ElementType.LIGHT, multiplier = 1.58f, mpCost = 370,
                effectType = SkillEffectType.HOLY_PURIFY_STRIKE, hitCount = 1,
                statusChance = 0.72f, shieldPct = 0.22f, armorPenPct = 0.24f, baseName = "炽阳圣炎劫"
            ) to SpiritSkill(
                id = "god_ring_angel_2", name = "神环·六翼真火斩",
                description = "神环附技：炽金圣焰斩击并附着高概率灼烧",
                element = ElementType.FIRE, multiplier = 1.50f, mpCost = 320,
                effectType = SkillEffectType.BURN_STRIKE, hitCount = 1,
                statusChance = 0.78f, armorPenPct = 0.22f, baseName = "六翼真火斩"
            )
            GodPosition.RAKSHASA_GOD -> SpiritSkill(
                id = "god_ring_rakshasa_1", name = "神环·紫冥噬魂毒",
                description = "本命神环神技：罗刹神毒侵蚀灵魂并高额吸血",
                element = ElementType.POISON, multiplier = 1.56f, mpCost = 370,
                effectType = SkillEffectType.POISON_BLAST, hitCount = 1,
                statusChance = 0.80f, healPct = 0.18f, armorPenPct = 0.26f, baseName = "紫冥噬魂毒"
            ) to SpiritSkill(
                id = "god_ring_rakshasa_2", name = "神环·怨念冥镰吸",
                description = "神环附技：幽冥咒镰斩击并诅咒削弱目标攻击",
                element = ElementType.DARK, multiplier = 1.46f, mpCost = 320,
                effectType = SkillEffectType.CURSE_SIPHON, hitCount = 1,
                statusChance = 0.76f, healPct = 0.16f, armorPenPct = 0.22f, baseName = "怨念冥镰吸"
            )
            GodPosition.LIFE_GOD -> SpiritSkill(
                id = "god_ring_life_1", name = "神环·翡翠创生藤",
                description = "本命神环神技：远古神木贯穿敌阵并汲取24%生命精华",
                element = ElementType.GRASS, multiplier = 1.52f, mpCost = 360,
                effectType = SkillEffectType.DRAIN_VAMP, hitCount = 1,
                statusChance = 0.72f, healPct = 0.24f, armorPenPct = 0.20f, baseName = "翡翠创生藤"
            ) to SpiritSkill(
                id = "god_ring_life_2", name = "神环·森罗神木盾",
                description = "神环附技：生命神木镇压敌人并凝结28%圣木护盾",
                element = ElementType.GRASS, multiplier = 1.40f, mpCost = 310,
                effectType = SkillEffectType.SHIELD_SLAM, hitCount = 1,
                shieldPct = 0.28f, healPct = 0.14f, baseName = "森罗神木盾"
            )
            GodPosition.DESTRUCTION_GOD -> SpiritSkill(
                id = "god_ring_dest_1", name = "神环·紫霄灭世雷",
                description = "本命神环神技：毁灭神雷撕裂苍穹，高概率震晕并破甲",
                element = ElementType.THUNDER, multiplier = 1.66f, mpCost = 390,
                effectType = SkillEffectType.STUN_THUNDER, hitCount = 1,
                statusChance = 0.72f, armorPenPct = 0.34f, baseName = "紫霄灭世雷"
            ) to SpiritSkill(
                id = "god_ring_dest_2", name = "神环·九雷断界破",
                description = "神环附技：双段毁灭雷链贯穿护甲并施加破甲",
                element = ElementType.THUNDER, multiplier = 0.84f, mpCost = 335,
                effectType = SkillEffectType.MULTI_HIT, hitCount = 2,
                statusChance = 0.65f, armorPenPct = 0.30f, baseName = "九雷断界破"
            )
        }
        return SpiritRing(
            id = "innate_god_ring_${primary.name}",
            slotIndex = 9,
            years = 10_000_000,
            element = primary.element,
            secondaryElement = secondary?.element,
            sourceBeast = "${primary.displayName}·本命神环",
            skill = primarySkill,
            bonusSkill = bonusSkill,
            isGodRing = true,
            godPosition = primary,
            secondaryGodPosition = secondary
        )
    }

    /**
     * Activates Godhood with strictly locked single Primary GodPosition, canonical DivineArmor,
     * SuperArtifact, and the 10th Innate God Ring (does NOT auto-grant a 2nd GodPosition!).
     * Preserves existing unlocked godhood state if already unlocked (prevents overwrite bugs).
     */
    fun activateGodhoodForPlayer(
        player: PlayerState,
        @Suppress("UNUSED_PARAMETER") talents: ReincarnationTalents = ReincarnationTalents(),
        forcedPrimary: GodPosition? = null
    ): PlayerState {
        if (player.godhood.unlocked && forcedPrimary == null) {
            val g = player.godhood
            val ensuredPrimary = g.primaryPosition
            val ensuredArmor = g.divineArmor ?: DivineArmor.forPosition(ensuredPrimary)
            val ensuredSecArmor = g.secondaryPosition?.let { DivineArmor.forPosition(it) }
            val ensuredArtifact = g.superArtifact ?: artifactForPosition(ensuredPrimary)
            val ensuredRings = ensureInnateGodRing(player.rings, ensuredPrimary, g.secondaryPosition)
            return player.copy(
                rings = ensuredRings,
                godhood = g.copy(
                    primaryLocked = true,
                    unlockedPositions = setOfNotNull(ensuredPrimary, g.secondaryPosition),
                    divineArmor = ensuredArmor,
                    secondaryDivineArmor = ensuredSecArmor,
                    superArtifact = ensuredArtifact,
                    divineRank = if (g.divineRank == DivineRank.MORTAL) DivineRank.TIER_3_GOD else g.divineRank
                )
            )
        }
        val primary = forcedPrimary ?: player.godTrialPath?.toGodPosition() ?: GodPosition.SEA_GOD
        val artifact = artifactForPosition(primary)
        val armor = DivineArmor.forPosition(primary)
        val sense = 120 + player.level + player.activeRings.count { !it.isGodRing && it.years >= 100_000 } * 15
        val existingRank = player.godhood.divineRank
        val god = GodhoodState(
            unlocked = true,
            primaryPosition = primary,
            primaryLocked = true,
            secondaryPosition = null,
            secondaryLocked = false,
            pendingDualGodTarget = null,
            unlockedPositions = setOf(primary),
            divinePower = 50,
            divineSense = max(sense, player.godhood.divineSense),
            positionExp = player.godhood.positionExp,
            superArtifact = artifact,
            divineArmor = armor,
            secondaryDivineArmor = null,
            divineRank = if (existingRank == DivineRank.MORTAL) DivineRank.TIER_3_GOD else existingRank,
            clearedDivineBossIds = player.godhood.clearedDivineBossIds,
            claimedRankRewards = player.godhood.claimedRankRewards
        )
        val updatedRings = ensureInnateGodRing(player.rings, primary, null)
        return player.copy(rings = updatedRings, godhood = god)
    }

    fun ensureInnateGodRing(
        rings: List<SpiritRing>,
        primary: GodPosition,
        secondary: GodPosition?
    ): List<SpiritRing> {
        val existingIdx = rings.indexOfFirst { it.isGodRing }
        return if (existingIdx >= 0) {
            rings.mapIndexed { idx, r ->
                if (idx == existingIdx) {
                    r.copy(
                        slotIndex = 9,
                        isGodRing = true,
                        godPosition = r.godPosition ?: primary,
                        secondaryGodPosition = secondary ?: r.secondaryGodPosition,
                        secondaryElement = secondary?.element ?: r.secondaryElement
                    )
                } else r
            }
        } else {
            rings + createInnateGodRing(primary, secondary)
        }
    }

    fun artifactForPosition(position: GodPosition): SuperArtifact = when (position) {
        GodPosition.SEA_GOD -> SuperArtifact.SEA_GOD_TRIDENT
        GodPosition.ASURA_GOD -> SuperArtifact.ASURA_DEMON_SWORD
        GodPosition.ANGEL_GOD -> SuperArtifact.ANGEL_HOLY_SWORD
        GodPosition.RAKSHASA_GOD -> SuperArtifact.RAKSHASA_SCYTHE
        GodPosition.LIFE_GOD -> SuperArtifact.LIFE_ANCIENT_TREE
        GodPosition.DESTRUCTION_GOD -> SuperArtifact.DESTRUCTION_SCEPTER
    }

    fun lockDualGodTarget(g: GodhoodState, target: GodPosition): GodhoodState {
        if (!g.canChallengeDualGodTrial || target == g.primaryPosition) return g
        if (g.pendingDualGodTarget != null) return g // Already locked for this run!
        return g.copy(pendingDualGodTarget = target)
    }

    fun completeDualGodTrial(player: PlayerState, secondGod: GodPosition): PlayerState {
        val g = player.godhood
        if (!g.unlocked || secondGod == g.primaryPosition) return player
        val nextGodhood = g.copy(
            secondaryPosition = secondGod,
            secondaryLocked = true,
            pendingDualGodTarget = secondGod,
            unlockedPositions = setOf(g.primaryPosition, secondGod),
            secondaryDivineArmor = DivineArmor.forPosition(secondGod),
            divineSense = g.divineSense + 40,
            positionExp = g.positionExp + 180
        )
        val upgradedRings = ensureInnateGodRing(player.rings, g.primaryPosition, secondGod)
        return player.copy(rings = upgradedRings, godhood = nextGodhood)
    }

    /** Creates the two-phase "双神同堂 · 终极对战考核" Boss fusing Primary + Target Secondary God wills. */
    fun createDualGodTrialBoss(primary: GodPosition, secondary: GodPosition): EnemyTemplate {
        val mechanicForGod = { pos: GodPosition ->
            when (pos) {
                GodPosition.SEA_GOD -> "TIDAL_PRESSURE"
                GodPosition.ASURA_GOD -> "ASURA_SHIELD_SUNDER"
                GodPosition.ANGEL_GOD -> "SOLAR_PURGE"
                GodPosition.RAKSHASA_GOD -> "LIFE_DESTRUCTION_CYCLE"
                GodPosition.LIFE_GOD -> "LIFE_DESTRUCTION_CYCLE"
                GodPosition.DESTRUCTION_GOD -> "THUNDER_OVERCHARGE"
            }
        }
        val spriteKey = when (secondary) {
            GodPosition.SEA_GOD -> "whale"
            GodPosition.ASURA_GOD -> "story_bibi_dong"
            GodPosition.ANGEL_GOD -> "story_qian_renxue"
            GodPosition.RAKSHASA_GOD -> "empress"
            GodPosition.LIFE_GOD -> "human_slaughter_contra"
            GodPosition.DESTRUCTION_GOD -> "dragon"
        }
        return EnemyTemplate(
            id = "dual_god_trial_${primary.name}_${secondary.name}",
            name = "双神同堂 · ${secondary.displayName}试炼真身",
            stageIndex = 6,
            isElite = true,
            isBoss = true,
            element = secondary.element,
            secondaryElement = primary.element,
            baseYears = 1_350_000,
            hpScale = 14.5f,
            atkScale = 2.02f,
            defScale = 1.42f,
            spdBase = 41,
            spriteKey = spriteKey,
            specialSkillName = "${primary.displayName}×${secondary.displayName}·双神裁决",
            introQuote = "“欲以凡躯同掌【${primary.displayName}】与【${secondary.displayName}】双神位？先接下吾双神意志融合之劫！”",
            fixedLevel = 106,
            divineBossMechanic = mechanicForGod(secondary),
            dualGodPrimary = primary,
            dualGodSecondary = secondary
        )
    }

    fun gainDivinePower(current: Int, delta: Int, bonus: Int = 0): Int =
        (current + delta + bonus).coerceIn(0, 100)

    fun planarSuppressionMultipliers(player: PlayerState, enemy: CombatEnemy): Pair<Float, Float> {
        val active = player.godhood.unlocked && enemy.ringYears < 100_000 && !enemy.template.isBoss
        return if (active) 1.30f to 0.75f else 1.0f to 1.0f
    }

    fun tryDivineSenseInterrupt(
        player: PlayerState,
        enemy: CombatEnemy,
        roll: Float = Random.nextFloat()
    ): Boolean {
        if (!player.godhood.unlocked) return false
        if (player.godhood.divineSense <= enemy.enemyDivineSense) return false
        if (!enemy.isChargingSpecial && !enemy.isSpiritMaster) return false
        val chance = ((player.godhood.divineSense - enemy.enemyDivineSense) * 0.008f).coerceIn(0.12f, 0.42f)
        return roll < chance
    }

    fun calculateDivineSkillDamage(
        atk: Int,
        position: GodPosition,
        enemyDef: Int,
        critChance: Float,
        critMult: Float,
        skillDmgBonus: Float = 0f,
        divineRank: DivineRank = DivineRank.TIER_3_GOD,
        resonanceLv: Int = 0,
        enemyLevel: Int = 100
    ): Pair<Int, Boolean> {
        val mult = when (position) {
            GodPosition.ASURA_GOD -> 4.30f
            GodPosition.DESTRUCTION_GOD -> 4.10f
            GodPosition.SEA_GOD, GodPosition.ANGEL_GOD -> 3.65f
            GodPosition.RAKSHASA_GOD -> 3.50f
            GodPosition.LIFE_GOD -> 3.10f
        }
        val pen = if (position == GodPosition.ASURA_GOD || position == GodPosition.DESTRUCTION_GOD) 0.75f else 0.50f
        val effDef = (enemyDef * (1f - pen)).coerceAtLeast(0f)
        val armorK = max(110f, atk * 0.42f + enemyLevel * 6.5f)
        val mitigation = (armorK / (armorK + effDef)).coerceIn(0.20f, 1.0f)
        val isCrit = Random.nextFloat() < (critChance + if (position == GodPosition.DESTRUCTION_GOD) 0.25f else 0.12f)
        val appliedCrit = if (isCrit) critMult + 0.25f else 1f
        val trueShare = if (position == GodPosition.ASURA_GOD) 0.45f else 0.25f
        val rankResonanceMult = 1f + divineRank.statBonusPct * 0.35f + resonanceLv.coerceIn(0, 10) * 0.025f
        val skillFactor = 1f + skillDmgBonus.coerceIn(0f, 1.5f) * 0.45f
        val base = atk * mult * appliedCrit * rankResonanceMult * skillFactor
        val dmg = max(1, (base * (1f - trueShare) * mitigation + base * trueShare).roundToInt())
        return dmg to isCrit
    }

    fun calculateSuperArtifactFollowupDamage(
        atk: Int,
        artifact: SuperArtifact,
        enemyDef: Int,
        skillDmgBonus: Float = 0f,
        divineRank: DivineRank = DivineRank.TIER_3_GOD,
        enemyLevel: Int = 100
    ): Int {
        val mult = when (artifact) {
            SuperArtifact.ASURA_DEMON_SWORD -> 1.25f
            SuperArtifact.DESTRUCTION_SCEPTER -> 1.22f
            SuperArtifact.SEA_GOD_TRIDENT -> 1.15f
            SuperArtifact.RAKSHASA_SCYTHE -> 1.12f
            SuperArtifact.ANGEL_HOLY_SWORD -> 1.10f
            SuperArtifact.LIFE_ANCIENT_TREE -> 1.02f
        }
        val effDef = (enemyDef * 0.55f).coerceAtLeast(0f)
        val armorK = max(110f, atk * 0.42f + enemyLevel * 6.5f)
        val mitigation = (armorK / (armorK + effDef)).coerceIn(0.18f, 1.0f)
        val scale = (1f + divineRank.statBonusPct * 0.30f) * (1f + skillDmgBonus.coerceIn(0f, 1.5f) * 0.35f)
        return max(12, (atk * mult * scale * (0.72f * mitigation + 0.28f)).roundToInt())
    }

    /** Active Super Artifact skill damage calculation (40 Divine Power, 3T CD). */
    fun calculateSuperArtifactActiveSkillDamage(
        atk: Int,
        artifact: SuperArtifact,
        enemyDef: Int,
        critChance: Float,
        critMult: Float,
        skillDmgBonus: Float = 0f,
        divineRank: DivineRank = DivineRank.TIER_3_GOD,
        enemyLevel: Int = 100,
        enemyHpRatio: Float = 1f
    ): Pair<Int, Boolean> {
        val baseMult = when (artifact) {
            SuperArtifact.SEA_GOD_TRIDENT -> 3.40f
            SuperArtifact.ASURA_DEMON_SWORD -> if (enemyHpRatio < 0.40f) 3.60f * 1.45f else 3.60f
            SuperArtifact.ANGEL_HOLY_SWORD -> 3.20f
            SuperArtifact.RAKSHASA_SCYTHE -> 3.30f
            SuperArtifact.LIFE_ANCIENT_TREE -> 2.70f
            SuperArtifact.DESTRUCTION_SCEPTER -> 3.50f
        }
        val pen = when (artifact) {
            SuperArtifact.ASURA_DEMON_SWORD -> 0.80f
            SuperArtifact.DESTRUCTION_SCEPTER -> 0.65f
            else -> 0.50f
        }
        val effDef = (enemyDef * (1f - pen)).coerceAtLeast(0f)
        val armorK = max(110f, atk * 0.42f + enemyLevel * 6.5f)
        val mitigation = (armorK / (armorK + effDef)).coerceIn(0.22f, 1.0f)
        val guaranteedCrit = artifact == SuperArtifact.DESTRUCTION_SCEPTER
        val isCrit = guaranteedCrit || Random.nextFloat() < (critChance + 0.15f)
        val appliedCrit = if (isCrit) critMult + 0.20f else 1f
        val trueShare = if (artifact == SuperArtifact.ASURA_DEMON_SWORD) 0.50f else 0.28f
        val scale = (1f + divineRank.statBonusPct * 0.35f) * (1f + skillDmgBonus.coerceIn(0f, 1.5f) * 0.42f)
        val raw = atk * baseMult * appliedCrit * scale
        val dmg = max(25, (raw * (1f - trueShare) * mitigation + raw * trueShare).roundToInt())
        return dmg to isCrit
    }

    fun swapGodPosition(g: GodhoodState): GodhoodState? {
        if (!g.unlocked || !g.secondaryLocked || g.positionSwapCooldown > 0) return null
        val sec = g.secondaryPosition ?: return null
        return g.copy(
            primaryPosition = sec,
            secondaryPosition = g.primaryPosition,
            positionSwapCooldown = 2,
            superArtifact = artifactForPosition(sec),
            divineArmor = DivineArmor.forPosition(sec),
            secondaryDivineArmor = DivineArmor.forPosition(g.primaryPosition)
        )
    }

    fun selectSecondaryGodPosition(g: GodhoodState, chosen: GodPosition): GodhoodState {
        // Locked by Dual-God Trial: cannot freely switch to un-earned god positions
        if (!g.secondaryLocked || chosen == g.primaryPosition || chosen !in g.unlockedPositions) return g
        return g.copy(secondaryPosition = chosen, secondaryDivineArmor = DivineArmor.forPosition(chosen))
    }

    fun expandDivineDomain(g: GodhoodState): GodhoodState? {
        val cost = 60
        if (!g.unlocked || g.divinePower < cost) return null
        return g.copy(
            divinePower = g.divinePower - cost,
            activeDomainPosition = g.primaryPosition,
            domainTurnsLeft = 4
        )
    }

    fun sublimateRingToMillion(player: PlayerState, ringIndex: Int): Pair<PlayerState, String>? {
        if (!player.godhood.unlocked) return null
        val list = player.activeRings.toMutableList()
        if (ringIndex !in list.indices) return null
        val target = list[ringIndex]
        if (target.isGodRing || target.years < 100_000 || target.years >= 1_000_000) return null
        val heritageCost = if (player.godhood.divineRank.sublimationHalfCost) 2_500 else 5_000
        if (player.heritageYears < heritageCost) return null

        val activeSoul = GameData.soulById(player.activeSoulId)
        val promoted = GameEventsAndSkills.ensureDualSkillForRing(
            ring = target.copy(years = 1_000_000),
            excludeBaseNames = player.ownedSkillBaseNames,
            activeSoulElement = activeSoul.element,
            activeSoulName = activeSoul.name
        )
        list[ringIndex] = promoted
        val updatedPlayer = (if (player.usingTwinSoul && player.twinSoulId != null) {
            player.copy(twinRings = list.filter { !it.isGodRing })
        } else {
            player.copy(rings = list)
        }).copy(
            heritageYears = player.heritageYears - heritageCost,
            godhood = player.godhood.copy(divineSense = player.godhood.divineSense + 15)
        )
        return updatedPlayer to "第${ringIndex + 1}环凝神升华为【百万年魂环】！双魂技与神识+15同步觉醒！"
    }

    fun autoCondenseEndlessBreakthroughRing(player: PlayerState, floor: Int): Pair<PlayerState, SpiritRing?> {
        val list = player.activeRings.toMutableList()
        val maxSlots = player.maxUnlockedRingSlots.coerceAtMost(9)
        if (list.size >= maxSlots) return player to null
        val activeSoul = GameData.soulById(player.activeSoulId)
        var lastAdded: SpiritRing? = null
        while (list.size < maxSlots && list.size < 9) {
            val slotIdx = list.size
            val years = when (slotIdx) {
                3 -> (3_200 + floor * 180).coerceIn(3_200, 9_500)
                4 -> (11_000 + floor * 260).coerceIn(11_000, 24_000)
                5 -> (26_000 + floor * 380).coerceIn(26_000, 52_000)
                6 -> (52_000 + floor * 450).coerceIn(52_000, 88_000)
                7 -> (68_000 + floor * 500).coerceIn(68_000, 98_000)
                else -> 100_000
            }
            val owned = (player.ownedSkillBaseNames + list.map { it.skill.baseName } + list.mapNotNull { it.bonusSkill?.baseName }).toSet()
            val primarySkill = if (slotIdx == 6) {
                GameEventsAndSkills.createMartialSoulAvatarSkill(
                    element = activeSoul.element,
                    years = years,
                    soulName = activeSoul.name
                )
            } else {
                GameEventsAndSkills.generateUniqueSkillForElement(
                    element = activeSoul.element,
                    years = years,
                    slotIndex = slotIdx,
                    isBonus = false,
                    excludeBaseNames = owned
                )
            }
            val rawRing = SpiritRing(
                id = "endless_break_${slotIdx}_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
                slotIndex = slotIdx,
                years = years,
                element = activeSoul.element,
                sourceBeast = "深渊突破灵魄·第${slotIdx + 1}环",
                skill = primarySkill
            )
            val condensed = GameEventsAndSkills.ensureDualSkillForRing(
                ring = rawRing,
                excludeBaseNames = owned + primarySkill.baseName,
                activeSoulElement = activeSoul.element,
                activeSoulName = activeSoul.name
            )
            list += condensed
            lastAdded = condensed
        }
        val updatedPlayer = if (player.usingTwinSoul && player.twinSoulId != null) {
            player.copy(twinRings = list)
        } else {
            player.copy(rings = list)
        }
        return updatedPlayer to lastAdded
    }

    fun spawnEndlessEnemy(
        floor: Int,
        player: PlayerState,
        endless: EndlessRunState,
        customTemplate: EnemyTemplate? = null,
        onVictoryTag: String? = null,
        timeLimitTurns: Int = 0
    ): CombatEnemy {
        val f = floor.coerceAtLeast(1)
        val stageIdx = ((f - 1) / 4).coerceIn(0, GameData.dungeonStages.lastIndex)
        val isBoss = customTemplate?.isBoss ?: isBossFloor(f)
        val isElite = customTemplate?.isElite ?: (isBoss || isEliteFloor(f))

        val tpl = customTemplate ?: when {
            isBoss -> {
                val godBosses = listOf(
                    GameData.godTrialBoss(GodTrialPath.SEA_GOD, ((f / 10).coerceIn(1, 9))),
                    GameData.godTrialBoss(GodTrialPath.ASURA_GOD, ((f / 10).coerceIn(1, 9))),
                    GameData.enemyTemplates.first { it.id == "whale_king" },
                    GameData.storyRivalById("bibi_dong").copy(isBoss = true)
                )
                godBosses[(f / 10) % godBosses.size]
            }
            isElite -> {
                val pool = GameData.enemyTemplates.filter { !it.isBoss && it.isElite && it.stageIndex <= stageIdx + 1 } +
                    GameData.storyRivals.filter { it.stageIndex <= stageIdx }
                pool.randomOrNull() ?: GameData.enemiesForStage(stageIdx, elite = true, boss = false)
            }
            else -> {
                val pool = GameData.enemyTemplates.filter { !it.isBoss && it.stageIndex <= (stageIdx + 1).coerceAtMost(GameData.dungeonStages.lastIndex) }
                pool.randomOrNull() ?: GameData.enemiesForStage(stageIdx, elite = false, boss = false)
            }
        }

        val base = CombatEngine.spawnEnemy(
            template = tpl,
            playerLevel = tpl.fixedLevel ?: max(player.level, 8 + f * 2),
            stageIndex = stageIdx,
            difficulty = player.difficulty
        )
        val rawScale = floorScale(f)
        // Calibrated curve matching rebalanced 20k–120k hero growth without multiplicative blowout.
        val scaleFactor = (0.58f + rawScale * 0.20f).coerceIn(0.80f, 320f)
        val affixes = if (endless.affixImmuneFloors > 0) emptyList() else endless.activeAffixes

        val hpMult = scaleFactor
        val atkMult = scaleFactor * 0.84f
        val defMult = scaleFactor * 0.82f * (if (AbyssAffix.ARMOR_HARDENED in affixes) 1.18f else 1f)
        val spdMult = if (AbyssAffix.ENEMY_HASTE in affixes) 1.20f else 1.0f

        val finalHp = (base.maxHp * hpMult).roundToInt().coerceAtLeast(80)
        val finalAtk = (base.atk * atkMult).roundToInt().coerceAtLeast(12)
        val finalDef = (base.def * defMult).roundToInt().coerceAtLeast(8)
        val finalSpd = (base.spd * spdMult).roundToInt().coerceAtLeast(10)
        val shieldCap = (finalHp * 0.30f).roundToInt()
        val finalShield = (if (isBoss) (finalHp * 0.22f).roundToInt() else base.shield).coerceIn(0, shieldCap)
        val enemySense = 45 + f * 3 + if (isBoss) 28 else 0

        return base.copy(
            maxHp = finalHp,
            hp = finalHp,
            atk = finalAtk,
            def = finalDef,
            spd = finalSpd,
            shield = finalShield,
            maxShield = max(finalShield, base.maxShield),
            isEndlessFloor = true,
            endlessFloor = f,
            endlessBossEnrageStacks = 0,
            endlessTimeLimitTurns = timeLimitTurns,
            enemyDivineSense = enemySense,
            onVictoryTag = onVictoryTag
        )
    }

    /** Returns preserved scroll offset for the same stage, or 0 for an unvisited / newly unlocked stage. */
    fun resolveStageScrollOffset(savedPositions: Map<Int, Int>, stageIndex: Int): Int =
        (savedPositions[stageIndex] ?: 0).coerceAtLeast(0)
}
