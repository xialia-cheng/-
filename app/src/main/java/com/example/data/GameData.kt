package com.example.data

import com.example.model.*
import kotlin.random.Random

object GameData {

    val martialSouls: List<MartialSoul> = listOf(
        MartialSoul(
            id = "blue_silver_grass",
            name = "蓝银草",
            evolvedName = "蓝银皇",
            form = SoulForm.PLANT,
            element = ElementType.GRASS,
            title = "缠绕寄生 · 皇者血脉",
            description = "韧性极强的植物武魂，擅长缠绕控制与生命吸取，奇遇觉醒蓝银皇血脉后属性暴涨。",
            baseHp = 195, baseMp = 115, baseAtk = 22, baseDef = 16, baseSpd = 16, baseCrit = 0.10f,
            spriteKey = "grass"
        ),
        MartialSoul(
            id = "titan_ape",
            name = "泰坦巨猿",
            evolvedName = "大地泰坦王",
            form = SoulForm.BEAST,
            element = ElementType.EARTH,
            title = "厚盾反伤 · 重力震慑",
            description = "森林之王级兽武魂，超高体魄与岩盾防御，重拳震击可眩晕强敌。",
            baseHp = 240, baseMp = 95, baseAtk = 25, baseDef = 22, baseSpd = 12, baseCrit = 0.10f,
            spriteKey = "earth"
        ),
        MartialSoul(
            id = "evil_phoenix",
            name = "邪火凤凰",
            evolvedName = "十首火凤凰",
            form = SoulForm.BEAST,
            element = ElementType.FIRE,
            title = "叠层灼烧 · 浴火重生",
            description = "顶级火属性变异兽武魂，烈焰灼烧持续爆发，濒死可触发一次浴火重生。",
            baseHp = 185, baseMp = 115, baseAtk = 29, baseDef = 13, baseSpd = 17, baseCrit = 0.16f,
            spriteKey = "fire"
        ),
        MartialSoul(
            id = "ice_scorpion",
            name = "冰碧帝皇蝎",
            evolvedName = "极致冰帝",
            form = SoulForm.BEAST,
            element = ElementType.ICE,
            title = "极致之冰 · 冰冻破防",
            description = "极北霸主武魂，霜冻叠加与冰封控制令魂兽寸步难行。",
            baseHp = 188, baseMp = 120, baseAtk = 27, baseDef = 16, baseSpd = 18, baseCrit = 0.15f,
            spriteKey = "ice"
        ),
        MartialSoul(
            id = "blue_lightning_dragon",
            name = "蓝电霸王龙",
            evolvedName = "雷霆圣龙",
            form = SoulForm.BEAST,
            element = ElementType.THUNDER,
            title = "天下第一兽武魂 · 雷霆麻痹",
            description = "狂暴雷电连锁暴击与麻痹打断，破盾爆发力极强。",
            baseHp = 205, baseMp = 105, baseAtk = 30, baseDef = 16, baseSpd = 18, baseCrit = 0.18f,
            spriteKey = "thunder"
        ),
        MartialSoul(
            id = "swift_swallow",
            name = "尖尾雨燕",
            evolvedName = "九霄风鹏",
            form = SoulForm.BEAST,
            element = ElementType.WIND,
            title = "极速先手 · 疾风连斩",
            description = "极致速度与高额闪避，多段风刃连击快如闪电。",
            baseHp = 170, baseMp = 110, baseAtk = 25, baseDef = 12, baseSpd = 26, baseCrit = 0.20f,
            spriteKey = "wind"
        ),
        MartialSoul(
            id = "clear_sky_hammer",
            name = "昊天锤",
            evolvedName = "修罗昊天锤",
            form = SoulForm.TOOL,
            element = ElementType.METAL,
            title = "天下第一器武魂 · 乱披风炸环",
            description = "霸道绝伦的强攻器武魂，天生无视防御与炸环威力大幅强化。",
            baseHp = 200, baseMp = 100, baseAtk = 33, baseDef = 15, baseSpd = 15, baseCrit = 0.22f,
            spriteKey = "metal"
        ),
        MartialSoul(
            id = "jade_phosphor_serpent",
            name = "碧磷蛇皇",
            evolvedName = "九幽毒皇",
            form = SoulForm.BEAST,
            element = ElementType.POISON,
            title = "剧毒真伤 · 毒雾蚀骨",
            description = "叠加致命毒素造成百分比真实伤害，持久战与高防Boss克星。",
            baseHp = 185, baseMp = 120, baseAtk = 24, baseDef = 15, baseSpd = 18, baseCrit = 0.13f,
            spriteKey = "poison"
        ),
        MartialSoul(
            id = "six_winged_angel",
            name = "六翼天使",
            evolvedName = "神圣炽天使",
            form = SoulForm.SPECIAL,
            element = ElementType.LIGHT,
            title = "神圣净化 · 天使领域",
            description = "神级先天满魂力武魂，圣光净化异常并附带神圣真伤与护盾。",
            baseHp = 205, baseMp = 130, baseAtk = 28, baseDef = 17, baseSpd = 20, baseCrit = 0.16f,
            spriteKey = "light"
        ),
        MartialSoul(
            id = "spirit_eyes",
            name = "灵眸 · 幽冥猫",
            evolvedName = "命运灵眸",
            form = SoulForm.SPECIAL,
            element = ElementType.DARK,
            title = "精神震荡 · 暗影致命",
            description = "罕见本体精神武魂，越级吸收加成最高，擅长暴击诅咒与精神混乱。",
            baseHp = 180, baseMp = 130, baseAtk = 27, baseDef = 13, baseSpd = 22, baseCrit = 0.24f,
            spriteKey = "dark"
        )
    )

    fun soulById(id: String): MartialSoul =
        martialSouls.firstOrNull { it.id == id } ?: martialSouls.first()

    val dungeonStages: List<DungeonStage> = listOf(
        DungeonStage(
            index = 0,
            name = "诺丁猎魂森林",
            levelRange = "1–20 级",
            recommendedMinLv = 1,
            recommendedMaxLv = 20,
            bossName = "百年人面魔蛛",
            ambientDesc = "幽深密林雾气弥漫，潜伏着初阶百年魂兽与剧毒蛛网。"
        ),
        DungeonStage(
            index = 1,
            name = "星斗大森林外围",
            levelRange = "21–50 级",
            recommendedMinLv = 21,
            recommendedMaxLv = 50,
            bossName = "千年暗金恐爪熊",
            ambientDesc = "古木参天兽吼震谷，千年魂兽盘踞于石窟与裂谷之间。"
        ),
        DungeonStage(
            index = 2,
            name = "冰火两仪眼 · 极北",
            levelRange = "51–70 级",
            recommendedMinLv = 51,
            recommendedMaxLv = 70,
            bossName = "万年冰帝残魂",
            ambientDesc = "寒泉炙渊交汇之境，极品仙草与万年极致元素魂兽并存。"
        ),
        DungeonStage(
            index = 3,
            name = "星斗核心 · 杀戮之都",
            levelRange = "71–90 级",
            recommendedMinLv = 71,
            recommendedMaxLv = 90,
            bossName = "天青牛蟒 · 杀戮之王",
            ambientDesc = "十万年霸主领地与猩红杀气交织，强者方能猎取十万年红环。"
        ),
        DungeonStage(
            index = 4,
            name = "海神岛 · 神界之巅",
            levelRange = "91–100+ 级",
            recommendedMinLv = 91,
            recommendedMaxLv = 100,
            bossName = "深海魔鲸王",
            ambientDesc = "百万年海神波涛翻涌，通关后开启四大神考登顶神王！"
        )
    )

    val enemyTemplates: List<EnemyTemplate> = listOf(
        // Stage 0: Notting Forest
        EnemyTemplate("bamboo", "孤竹灵", 0, false, false, ElementType.GRASS, null, 85, 0.92f, 0.85f, 0.9f, 12, "plant", "竹影抽击"),
        EnemyTemplate("nether_wolf", "幽冥狼", 0, false, false, ElementType.WIND, ElementType.DARK, 160, 0.95f, 1.0f, 0.85f, 18, "wolf", "疾风爪撕"),
        EnemyTemplate("mandala_snake", "曼陀罗蛇", 0, true, false, ElementType.POISON, ElementType.GRASS, 420, 1.35f, 1.15f, 1.05f, 16, "snake", "毒牙绞杀"),
        EnemyTemplate("flame_wolf", "烈火苍狼", 0, false, false, ElementType.FIRE, null, 240, 1.0f, 1.1f, 0.9f, 16, "wolf", "炙焰噬咬"),
        EnemyTemplate("spider_boss", "百年人面魔蛛", 0, true, true, ElementType.POISON, ElementType.DARK, 880, 1.95f, 1.32f, 1.15f, 19, "spider", "八蛛毒网"),

        // Stage 1: Star Dou Outskirts
        EnemyTemplate("ghost_tiger", "鬼虎", 1, false, false, ElementType.DARK, ElementType.WIND, 1400, 1.0f, 1.12f, 0.95f, 22, "tiger", "幽冥影袭"),
        EnemyTemplate("pink_lady", "粉红娘娘", 1, false, false, ElementType.GRASS, ElementType.POISON, 2200, 1.05f, 1.05f, 1.0f, 17, "plant", "迷幻毒雾"),
        EnemyTemplate("earth_king", "大地之王", 1, true, false, ElementType.EARTH, ElementType.FIRE, 4800, 1.48f, 1.25f, 1.35f, 14, "scorpion", "岩浆裂地"),
        EnemyTemplate("thunder_vine", "雷鸣阎狱藤", 1, true, false, ElementType.THUNDER, ElementType.GRASS, 6200, 1.38f, 1.32f, 1.10f, 20, "plant", "狱雷鞭挞"),
        EnemyTemplate("direclaw_bear", "千年暗金恐爪熊", 1, true, true, ElementType.METAL, ElementType.EARTH, 9500, 2.25f, 1.48f, 1.38f, 18, "bear", "暗金恐爪撕裂"),

        // Stage 2: Ice-Fire Well & Far North
        EnemyTemplate("ice_scorpion_mob", "极北冰碧蝎", 2, false, false, ElementType.ICE, ElementType.POISON, 16000, 1.08f, 1.18f, 1.12f, 23, "scorpion", "极寒尾针"),
        EnemyTemplate("fire_guardian", "烈火杏卫", 2, false, false, ElementType.FIRE, ElementType.EARTH, 22000, 1.15f, 1.24f, 1.15f, 18, "golem", "炽阳爆裂"),
        EnemyTemplate("snow_titan", "泰坦雪魔", 2, true, false, ElementType.ICE, ElementType.EARTH, 38000, 1.58f, 1.32f, 1.40f, 15, "bear", "冰河崩碎"),
        EnemyTemplate("ice_empress", "万年冰帝残魂", 2, true, true, ElementType.ICE, ElementType.METAL, 68000, 2.45f, 1.55f, 1.35f, 25, "empress", "永冻之域"),

        // Stage 3: Star Dou Core & Slaughter City
        EnemyTemplate("dark_evil_tiger", "暗魔邪神虎", 3, true, false, ElementType.DARK, ElementType.THUNDER, 82000, 1.62f, 1.48f, 1.28f, 27, "tiger", "邪神雷狱"),
        EnemyTemplate("blood_bat_king", "血红蝙蝠王", 3, false, false, ElementType.POISON, ElementType.DARK, 58000, 1.18f, 1.32f, 1.12f, 26, "dragon", "血毒风暴"),
        EnemyTemplate("azure_python", "天青牛蟒", 3, true, true, ElementType.ICE, ElementType.THUNDER, 125000, 2.75f, 1.65f, 1.45f, 24, "dragon", "天青迟钝神爪"),

        // Stage 4: Sea God Island & God Realm
        EnemyTemplate("holy_knight", "海神圣殿卫", 4, false, false, ElementType.LIGHT, ElementType.ICE, 140000, 1.30f, 1.40f, 1.35f, 26, "angel", "圣光潮汐"),
        EnemyTemplate("abyss_leviathan", "深海魔龙鲨", 4, true, false, ElementType.ICE, ElementType.METAL, 260000, 1.75f, 1.58f, 1.42f, 28, "dragon", "沧溟撕裂"),
        EnemyTemplate("whale_king", "深海魔鲸王", 4, true, true, ElementType.THUNDER, ElementType.ICE, 1000000, 3.30f, 1.82f, 1.58f, 30, "whale", "百万年雷海灭世")
    )

    fun enemiesForStage(stageIndex: Int, elite: Boolean, boss: Boolean): EnemyTemplate {
        val exact = enemyTemplates.filter {
            it.stageIndex == stageIndex && it.isBoss == boss && (boss || it.isElite == elite)
        }
        return if (exact.isNotEmpty()) exact.random() else enemyTemplates.first { it.stageIndex == stageIndex }
    }

    fun godTrialBoss(path: GodTrialPath, trialStage: Int): EnemyTemplate {
        val isFinal = trialStage >= 9
        val years = if (isFinal) 1_000_000 else 100_000 + trialStage * 80_000
        val name = when (path) {
            GodTrialPath.SEA_GOD -> if (isFinal) "旧海神残影" else "海神第${trialStage}考 · 潮汐守护"
            GodTrialPath.ASURA_GOD -> if (isFinal) "修罗剑尊投影" else "修罗第${trialStage}考 · 杀神傀儡"
            GodTrialPath.ANGEL_GOD -> if (isFinal) "六翼天使古神" else "天使第${trialStage}考 · 圣域裁决"
            GodTrialPath.RAKSHASA_GOD -> if (isFinal) "罗刹魔神真身" else "罗刹第${trialStage}考 · 怨念魔镰"
        }
        return EnemyTemplate(
            id = "god_${path.name}_$trialStage",
            name = name,
            stageIndex = 4,
            isElite = true,
            isBoss = true,
            element = path.element,
            secondaryElement = if (isFinal) ElementType.LIGHT else ElementType.DARK,
            baseYears = years,
            hpScale = 2.6f + trialStage * 0.22f,
            atkScale = 1.62f + trialStage * 0.08f,
            defScale = 1.45f + trialStage * 0.06f,
            spdBase = 26 + trialStage,
            spriteKey = if (path == GodTrialPath.ANGEL_GOD) "angel" else if (path == GodTrialPath.SEA_GOD) "whale" else "empress",
            specialSkillName = "${path.godTitle}审判"
        )
    }

    fun generateSkillForElement(
        element: ElementType,
        years: Int,
        slotIndex: Int,
        isBonus: Boolean = false
    ): SpiritSkill {
        val tier = RingTier.fromYears(years)
        val tierBonus = 1f + tier.statBonusPct * 0.65f
        val mp = (14 + slotIndex * 4 + (if (years >= 100_000) 8 else 0)).coerceAtMost(46)
        val prefix = when (tier) {
            RingTier.TEN_YEAR -> "初阶"
            RingTier.HUNDRED_YEAR -> "百炼"
            RingTier.THOUSAND_YEAR -> "千机"
            RingTier.TEN_THOUSAND_YEAR -> "万劫"
            RingTier.HUNDRED_THOUSAND_YEAR -> "绝世"
            RingTier.MILLION_YEAR -> "神赐"
        }
        val uid = "sk_${element.name}_${slotIndex}_${years}_${if (isBonus) "b" else "a"}_${Random.nextInt(1000, 9999)}"
        return when (element) {
            ElementType.GRASS -> if (!isBonus) SpiritSkill(
                uid, "${prefix}蓝银缠绕", "藤蔓束缚敌方并吸取生命(35%概率缠绕)",
                element, 1.38f * tierBonus, mp, SkillEffectType.DRAIN_VAMP,
                statusChance = 0.35f, healPct = 0.24f
            ) else SpiritSkill(
                uid, "蓝银霸王枪", "凝聚皇者木枪贯穿目标并大额回血",
                element, 1.85f * tierBonus, mp, SkillEffectType.DRAIN_VAMP,
                statusChance = 0.45f, healPct = 0.32f
            )

            ElementType.EARTH -> SpiritSkill(
                uid, if (!isBonus) "${prefix}泰坦苍穹破" else "大地重力崩灭",
                "重击并构筑最大生命18%岩盾，概率眩晕",
                element, 1.42f * tierBonus, mp, SkillEffectType.SHIELD_SLAM,
                statusChance = 0.30f, shieldPct = 0.18f
            )

            ElementType.FIRE -> SpiritSkill(
                uid, if (!isBonus) "${prefix}凤凰火线" else "烈焰焚天爆",
                "烈火冲击附加2层灼烧，持续炙烤敌方",
                element, 1.55f * tierBonus, mp, SkillEffectType.BURN_STRIKE,
                statusChance = 0.80f
            )

            ElementType.ICE -> SpiritSkill(
                uid, if (!isBonus) "${prefix}冰帝之鳌" else "极北永冻斩",
                "寒冰爆发并有42%概率冰冻跳过敌方回合",
                element, 1.48f * tierBonus, mp, SkillEffectType.FREEZE_STRIKE,
                statusChance = 0.42f, armorPenPct = 0.20f
            )

            ElementType.THUNDER -> SpiritSkill(
                uid, if (!isBonus) "${prefix}雷霆万钧" else "九霄神雷链",
                "锯齿紫电强袭，高暴击且38%概率麻痹眩晕",
                element, 1.62f * tierBonus, mp, SkillEffectType.STUN_THUNDER,
                statusChance = 0.38f, armorPenPct = 0.25f
            )

            ElementType.WIND -> SpiritSkill(
                uid, if (!isBonus) "${prefix}疾风三连刃" else "飓风千羽斩",
                "极速风刃3段连斩，每次皆可独立触发暴击",
                element, 0.62f * tierBonus, mp, SkillEffectType.MULTI_HIT,
                hitCount = 3
            )

            ElementType.METAL -> SpiritSkill(
                uid, if (!isBonus) "${prefix}乱披风重锤" else "大须弥破甲斩",
                "无视45%防御的金锐重斩并施加破甲",
                element, 1.78f * tierBonus, mp, SkillEffectType.ARMOR_SHRED,
                statusChance = 0.70f, armorPenPct = 0.45f
            )

            ElementType.POISON -> SpiritSkill(
                uid, if (!isBonus) "${prefix}碧磷紫毒阵" else "万毒蚀心爆",
                "附加3层剧毒(回合初百分比真伤)并腐蚀敌防",
                element, 1.32f * tierBonus, mp, SkillEffectType.POISON_BLAST,
                statusChance = 0.90f
            )

            ElementType.LIGHT -> SpiritSkill(
                uid, if (!isBonus) "${prefix}天使圣光斩" else "太阳神圣裁决",
                "净化自身负面状态、回复护盾并造成神圣伤害",
                element, 1.56f * tierBonus, mp, SkillEffectType.HOLY_PURIFY_STRIKE,
                statusChance = 0.40f, shieldPct = 0.14f, healPct = 0.12f
            )

            ElementType.DARK -> SpiritSkill(
                uid, if (!isBonus) "${prefix}灵魂冲击" else "幽冥百爪斩",
                "暗影精神穿刺，施加诅咒降攻并窃取魂力",
                element, 1.60f * tierBonus, mp, SkillEffectType.CURSE_SIPHON,
                statusChance = 0.55f, armorPenPct = 0.30f
            )
        }
    }

    fun generateSpiritBone(stageIndex: Int, preferredElement: ElementType? = null): SpiritBone {
        val slot = BoneSlot.entries.random()
        val elem = preferredElement ?: ElementType.entries.random()
        val years = when (stageIndex) {
            0 -> Random.nextInt(400, 1200)
            1 -> Random.nextInt(3000, 12000)
            2 -> Random.nextInt(18000, 55000)
            3 -> Random.nextInt(60000, 110000)
            else -> Random.nextInt(100000, 300000)
        }
        val scale = (years / 10000f).coerceIn(0.3f, 8.0f)
        val prefix = when {
            years >= 100_000 -> "十万年"
            years >= 10_000 -> "万年"
            years >= 1_000 -> "千年"
            else -> "百年"
        }
        return SpiritBone(
            id = "bone_${slot.name}_${Random.nextInt(10000, 99999)}",
            name = "${prefix}${elem.shortLabel}灵${slot.displayName}",
            slot = slot,
            years = years,
            element = elem,
            hpBonus = if (slot == BoneSlot.TORSO) (65 * scale).toInt() else (20 * scale).toInt(),
            atkBonus = if (slot == BoneSlot.LEFT_ARM) (14 * scale).toInt() else (4 * scale).toInt(),
            defBonus = if (slot == BoneSlot.TORSO) (10 * scale).toInt() else (3 * scale).toInt(),
            spdBonus = if (slot == BoneSlot.LEFT_LEG) (6 + (scale * 3).toInt()) else 0,
            critBonus = if (slot == BoneSlot.HEAD) (0.06f + scale * 0.015f).coerceAtMost(0.22f) else 0f,
            dodgeBonus = if (slot == BoneSlot.RIGHT_LEG) (0.07f + scale * 0.015f).coerceAtMost(0.24f) else 0f,
            skillDmgBonus = if (slot == BoneSlot.RIGHT_ARM) (0.10f + scale * 0.03f).coerceAtMost(0.40f) else 0f
        )
    }

    fun externalBoneSpiderLances(): ExternalBone = ExternalBone(
        id = "eight_spider_lances",
        name = "外附魂骨 · 八蛛矛",
        elements = listOf(ElementType.GRASS, ElementType.POISON),
        years = 500,
        vampPct = 0.12f,
        dodgeBonus = 0.04f,
        bonusDmgPct = 0.10f,
        passiveDesc = "普攻与魂技附带12%吸血与叠毒；每击杀1只精英/Boss自动成长500年！"
    )

    fun externalBoneFireWings(): ExternalBone = ExternalBone(
        id = "fire_dragon_wings",
        name = "外附魂骨 · 火龙翼",
        elements = listOf(ElementType.FIRE, ElementType.WIND),
        years = 500,
        vampPct = 0.05f,
        dodgeBonus = 0.15f,
        bonusDmgPct = 0.16f,
        passiveDesc = "闪避+15%、全技能火伤+16%；每击杀1只精英/Boss自动成长500年！"
    )

    fun generateDungeonFloor(stageIndex: Int): List<DungeonNode> {
        val stage = dungeonStages[stageIndex.coerceIn(0, dungeonStages.lastIndex)]
        // 5 rows (0..4):
        // Row 0: 2 starter encounters
        // Row 1: 3 branching nodes (normal / event / campfire or merchant)
        // Row 2: 3 branching nodes (elite / event / merchant)
        // Row 3: 2 pre-boss nodes (campfire / elite)
        // Row 4: 1 Floor Boss
        val n00 = DungeonNode("r0_0", 0, 0, NodeType.NORMAL_BEAST, "外林巡猎", false, listOf("r1_0", "r1_1"))
        val n01 = DungeonNode("r0_1", 0, 2, NodeType.NORMAL_BEAST, "密径伏兽", false, listOf("r1_1", "r1_2"))

        val n10 = DungeonNode("r1_0", 1, 0, NodeType.EVENT, "林间奇遇", false, listOf("r2_0", "r2_1"))
        val n11 = DungeonNode("r1_1", 1, 1, NodeType.ELITE_BEAST, "精英兽穴", false, listOf("r2_0", "r2_1", "r2_2"))
        val n12 = DungeonNode("r1_2", 1, 2, NodeType.MERCHANT, "黑市行商", false, listOf("r2_1", "r2_2"))

        val n20 = DungeonNode("r2_0", 2, 0, NodeType.NORMAL_BEAST, "深谷猎环", false, listOf("r3_0"))
        val n21 = DungeonNode("r2_1", 2, 1, NodeType.EVENT, "仙草秘境", false, listOf("r3_0", "r3_1"))
        val n22 = DungeonNode("r2_2", 2, 2, NodeType.ELITE_BEAST, "霸主哨岗", false, listOf("r3_1"))

        val n30 = DungeonNode("r3_0", 3, 0, NodeType.CAMPFIRE, "休整营地", false, listOf("r4_1"))
        val n31 = DungeonNode("r3_1", 3, 2, NodeType.MERCHANT, "秘宝黑市", false, listOf("r4_1"))

        val boss = DungeonNode("r4_1", 4, 1, NodeType.BOSS, stage.bossName, false, emptyList())
        return listOf(n00, n01, n10, n11, n12, n20, n21, n22, n30, n31, boss)
    }

    fun generateEventForStage(stageIndex: Int, player: PlayerState): DungeonEvent {
        val pool = mutableListOf<DungeonEvent>()

        // Always available classic Douluo events
        pool += DungeonEvent(
            id = "grandmaster_theory",
            title = "大师理论指点",
            description = "玉小刚正在古树下整理《武魂十大核心竞争力》。他看穿了你体内魂环的共鸣脉络，愿指点你突破魂环吸收年限上限。",
            badge = "理论传承",
            options = listOf(
                DungeonEventOption("limit_up", "请教越级吸收法门", "魂环安全吸收上限 +22%"),
                DungeonEventOption("exp_up", "演练魂力冥想法", "立即获得大量经验并回复35%魂力")
            )
        )

        if (!player.iceFireHarmonized && stageIndex >= 1) {
            pool += DungeonEvent(
                id = "ice_fire_well",
                title = "冰火两仪眼 · 仙草现世",
                description = "乳白寒泉与赤红炙泉交融之处，生长着传说中的【八角玄冰草】与【烈火杏娇疏】！服下双草可彻底化解冰火排斥，淬炼百毒不侵之躯。",
                badge = "绝世仙草",
                options = listOf(
                    DungeonEventOption("take_ice_fire", "同时服下冰火双仙草", "解除冰火排斥，解锁【冰火双极】真伤 + 吸收上限+25%"),
                    DungeonEventOption("take_vital", "采摘绮罗郁金香", "全属性大幅成长，生命上限+25%并回满状态")
                )
            )
        }

        if (!player.isEvolved) {
            pool += DungeonEvent(
                id = "soul_evolution",
                title = "武魂血脉觉醒祭坛",
                description = "地牢深处遗留着上古神王的血脉晶石，靠近时你的武魂发出剧烈共鸣，似乎正要发生本质蜕变！",
                badge = "武魂进化",
                options = listOf(
                    DungeonEventOption("evolve_now", "引动血脉共鸣（消耗80金魂币）", "武魂进化为终极形态，攻击/生命/魂力永久+22%"),
                    DungeonEventOption("absorb_shard", "只吸收外围微光", "获得120金魂币并恢复40%生命")
                )
            )
        }

        if (player.twinSoulId == null && stageIndex >= 1) {
            pool += DungeonEvent(
                id = "twin_awakening",
                title = "双生武魂秘境",
                description = "你在星斗秘泉中照见了左手潜藏的第二道神圣虚影——百年难遇的【双生武魂】正在苏醒！",
                badge = "隐藏觉醒",
                options = listOf(
                    DungeonEventOption("awaken_twin", "觉醒第二武魂（昊天锤/六翼天使）", "解锁双生武魂切换与独立魂环槽，攻击+12%"),
                    DungeonEventOption("refine_main", "反哺主武魂底蕴", "底蕴年限+8000年，暴击率+6%")
                )
            )
        }

        if (player.externalBone == null) {
            pool += DungeonEvent(
                id = "external_bone_shrine",
                title = "外附魂骨秘窟",
                description = "残破的魂兽遗骸中闪烁着两团可随宿主共同成长的稀世外附魂骨光芒！",
                badge = "可成长外附",
                options = listOf(
                    DungeonEventOption("pick_spider", "融合【八蛛矛】（草+毒）", "获得12%吸血与叠毒，每杀精英/Boss成长500年"),
                    DungeonEventOption("pick_wings", "融合【火龙翼】（火+风）", "获得15%闪避与16%火伤，每杀精英/Boss成长500年")
                )
            )
        }

        if (stageIndex >= 2) {
            pool += DungeonEvent(
                id = "beast_sacrifice",
                title = "十万年魂兽献祭",
                description = "一只身负重伤的十万年柔骨灵兽感念你的仁义，愿将灵魂化作无痛十万年猩红锯齿魂环献祭于你！",
                badge = "十万年献祭",
                options = listOf(
                    DungeonEventOption("accept_sacrifice", "含泪接受十万年献祭", "100%无痛必成获得十万年双魂技红环！"),
                    DungeonEventOption("save_beast", "以魂力为它疗伤放行", "获得十万年魂骨1件 + 240金魂币")
                )
            )
        }

        return pool.random()
    }

    fun generateMerchantStock(stageIndex: Int): List<MerchantItem> = listOf(
        MerchantItem("pot", "香肠大叔恢复香肠 x2", "战斗中立即回复45%生命与35%魂力", 75, "POTION"),
        MerchantItem("herb_limit", "鲸胶淬体膏", "永久提升魂环安全吸收上限 +18%", 110 + stageIndex * 30, "HERB_LIMIT"),
        MerchantItem("bone_box", "神秘万年魂骨匣", "随机开出一件高年份常规魂骨", 150 + stageIndex * 45, "BONE"),
        MerchantItem("polish", "锯齿魂环锻造石", "当前所有已装备魂环年限暴涨 +25%", 140 + stageIndex * 50, "RING_POLISH")
    )
}
