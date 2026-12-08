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
        val count100k = player.activeRings.count { it.years in 100_000 until 1_000_000 }
        val count1m = player.activeRings.count { it.years >= 1_000_000 }
        val godBonus = if (player.godhood.unlocked) 1200 else 0
        return safeFloor * 1000 + player.level * 15 + count100k * 350 + count1m * 800 + godBonus
    }

    fun buildRingSummary(player: PlayerState): String {
        val rings = player.activeRings
        if (rings.isEmpty()) return "0环·初醒"
        val groups = rings.groupingBy { it.tier }.eachCount()
        val parts = listOf(
            RingTier.MILLION_YEAR to "神",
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
        val hpFormMult = when (soul.form) {
            SoulForm.BEAST -> 1.08f
            SoulForm.PLANT -> 1.05f
            else -> 1.0f
        }
        val atkFormMult = when (soul.form) {
            SoulForm.TOOL -> 1.08f
            SoulForm.BEAST -> 1.05f
            else -> 1.0f
        }
        val defFormMult = when (soul.form) {
            SoulForm.TOOL -> 1.04f
            SoulForm.BEAST -> 1.03f
            else -> 1.0f
        }
        val mpFormMult = when (soul.form) {
            SoulForm.PLANT, SoulForm.SPECIAL -> 1.10f
            else -> 1.0f
        }
        val startHp = (soul.baseHp * 5.2f * hpFormMult).roundToInt().coerceAtLeast(920)
        val startMp = (260f * mpFormMult).roundToInt()
        val basePlayer = PlayerState(
            martialSoulId = soul.id,
            difficulty = GameDifficulty.NORMAL,
            innatePower = (8 + talents.innateBoostLv).coerceAtMost(10),
            level = 30,
            maxHp = startHp,
            hp = startHp,
            maxMp = startMp,
            mp = startMp,
            baseAtk = (soul.baseAtk * 3.1f * atkFormMult).roundToInt().coerceAtLeast(75),
            baseDef = (soul.baseDef * 2.8f * defFormMult).roundToInt().coerceAtLeast(40),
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

    fun activateGodhoodForPlayer(
        player: PlayerState,
        talents: ReincarnationTalents = ReincarnationTalents()
    ): PlayerState {
        val primary = when (player.godTrialPath) {
            GodTrialPath.SEA_GOD -> GodPosition.SEA_GOD
            GodTrialPath.ASURA_GOD -> GodPosition.ASURA_GOD
            GodTrialPath.ANGEL_GOD -> GodPosition.ANGEL_GOD
            GodTrialPath.RAKSHASA_GOD -> GodPosition.RAKSHASA_GOD
            null -> GodPosition.SEA_GOD
        }
        val secondary = if (primary == GodPosition.ASURA_GOD) GodPosition.SEA_GOD else GodPosition.ASURA_GOD
        val unlockedSet = if (talents.totalGodAscensions >= 1) {
            GodPosition.entries.toSet()
        } else {
            setOf(primary, secondary, GodPosition.ANGEL_GOD, GodPosition.LIFE_GOD, GodPosition.DESTRUCTION_GOD, GodPosition.RAKSHASA_GOD)
        }
        val artifact = artifactForPosition(primary)
        val sense = 120 + player.level + player.activeRings.count { it.years >= 100_000 } * 15
        val existingRank = player.godhood.divineRank
        val god = GodhoodState(
            unlocked = true,
            primaryPosition = primary,
            secondaryPosition = secondary,
            unlockedPositions = unlockedSet,
            divinePower = 50,
            divineSense = sense,
            positionExp = player.godhood.positionExp,
            superArtifact = artifact,
            divineRank = if (existingRank == DivineRank.MORTAL) DivineRank.TIER_3_GOD else existingRank,
            clearedDivineBossIds = player.godhood.clearedDivineBossIds,
            claimedRankRewards = player.godhood.claimedRankRewards
        )
        return player.copy(godhood = god)
    }

    fun artifactForPosition(position: GodPosition): SuperArtifact = when (position) {
        GodPosition.SEA_GOD -> SuperArtifact.SEA_GOD_TRIDENT
        GodPosition.ASURA_GOD -> SuperArtifact.ASURA_DEMON_SWORD
        GodPosition.ANGEL_GOD -> SuperArtifact.ANGEL_HOLY_SWORD
        GodPosition.RAKSHASA_GOD -> SuperArtifact.RAKSHASA_SCYTHE
        GodPosition.LIFE_GOD -> SuperArtifact.SEA_GOD_TRIDENT
        GodPosition.DESTRUCTION_GOD -> SuperArtifact.ASURA_DEMON_SWORD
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
        resonanceLv: Int = 0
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
        val mitigation = 100f / (100f + effDef)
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
        divineRank: DivineRank = DivineRank.TIER_3_GOD
    ): Int {
        val mult = when (artifact) {
            SuperArtifact.ASURA_DEMON_SWORD -> 1.25f
            SuperArtifact.SEA_GOD_TRIDENT -> 1.15f
            SuperArtifact.ANGEL_HOLY_SWORD -> 1.10f
            SuperArtifact.RAKSHASA_SCYTHE -> 1.12f
        }
        val effDef = (enemyDef * 0.55f).coerceAtLeast(0f)
        val mitigation = 100f / (100f + effDef)
        val scale = (1f + divineRank.statBonusPct * 0.30f) * (1f + skillDmgBonus.coerceIn(0f, 1.5f) * 0.35f)
        return max(12, (atk * mult * scale * (0.72f * mitigation + 0.28f)).roundToInt())
    }

    fun swapGodPosition(g: GodhoodState): GodhoodState? {
        if (!g.unlocked || g.positionSwapCooldown > 0) return null
        val sec = g.secondaryPosition ?: return null
        return g.copy(
            primaryPosition = sec,
            secondaryPosition = g.primaryPosition,
            positionSwapCooldown = 2,
            superArtifact = artifactForPosition(sec)
        )
    }

    fun selectSecondaryGodPosition(g: GodhoodState, chosen: GodPosition): GodhoodState {
        if (chosen == g.primaryPosition || chosen !in g.unlockedPositions) return g
        return g.copy(secondaryPosition = chosen)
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
        if (target.years < 100_000 || target.years >= 1_000_000) return null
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
            player.copy(twinRings = list)
        } else {
            player.copy(rings = list)
        }).copy(
            heritageYears = player.heritageYears - heritageCost,
            godhood = player.godhood.copy(divineSense = player.godhood.divineSense + 15)
        )
        return updatedPlayer to "第${ringIndex + 1}环凝神升华为【百万年璀璨神环】！双魂技与神识+15同步觉醒！"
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
