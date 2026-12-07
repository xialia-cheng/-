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
            description = "世人皆嘲废武魂，却不知其根系潜藏太古皇者血脉。藤蔓缠杀、生机不绝，觉醒蓝银皇后足以号令百草。",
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
            description = "星斗森林二明血脉显化，举手投足自带重力领域。铜皮铁骨、厚盾难撼，一拳砸下便令万兽俯首。",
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
            description = "草鸡血脉逆天变异而成的顶级邪火凤影。烈焰焚尽八荒，濒死更能浴火涅槃一次，越战越狂。",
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
            description = "极北冰原十大凶兽之首降世，举手间霜雪封天。极致寒意贯穿护甲，令再凶悍的霸主也冻僵当场。",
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
            description = "雷光贯体、龙化九霄，傲立上三宗之巅的天下第一兽武魂。紫电连锁麻痹，破盾爆发摧枯拉朽。",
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
            description = "敏之一族傲视大陆的极速之翼，身如流风影似流星。抢占先手多段连斩，敌未出招已身中数刃。",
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
            description = "乌光沉重如山岳，霸气凌绝九重天。天下第一强攻器武魂，天生无视防御，施展大须弥炸环时神鬼辟易！",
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
            description = "一念碧磷漫天，十里生机断绝。剧毒层层渗透造成无视护甲的真实伤害，乃铁壁重甲Boss的天然克星。",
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
            description = "神界传承之神级武魂，降生即沐金色圣晖。圣光既可净化万般邪咒，亦能裁决黑暗、护佑不败之身。",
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
            description = "万中无一的本体精神武魂，双瞳可洞察弱点与命运丝线。越级吸收魂环得天独厚，精神绝杀暴击惊人。",
            baseHp = 180, baseMp = 130, baseAtk = 27, baseDef = 13, baseSpd = 22, baseCrit = 0.24f,
            spriteKey = "dark"
        )
    )

    fun soulById(id: String): MartialSoul =
        martialSouls.firstOrNull { it.id == id } ?: martialSouls.first()

    /** 7 Grand Douluo Chapters (0..6) for a substantially deeper, richer roguelike journey! */
    val dungeonStages: List<DungeonStage> = listOf(
        DungeonStage(
            index = 0,
            name = "诺丁猎魂森林",
            levelRange = "1–16 级",
            recommendedMinLv = 1,
            recommendedMaxLv = 16,
            bossName = "百年人面魔蛛",
            ambientDesc = "铁栅林界雾岚沉沉，初阶魂兽在腐木与毒网间伺机而动。",
            chapterPrologue = "“踏出圣魂村那一日，你握紧初醒的武魂，誓要在这片大陆刻下自己的封号。”"
        ),
        DungeonStage(
            index = 1,
            name = "索托大斗魂暗巷",
            levelRange = "17–30 级",
            recommendedMinLv = 17,
            recommendedMaxLv = 30,
            bossName = "血煞狂狮斗魂王",
            ambientDesc = "灯火通明的斗魂场外暗流汹涌，狂徒魂师与异兽在此生死搏杀。",
            chapterPrologue = "“猎魂森林只是启蒙；真正残酷的，是与人心和血斗场同台争锋。”"
        ),
        DungeonStage(
            index = 2,
            name = "星斗大森林外围",
            levelRange = "31–46 级",
            recommendedMinLv = 31,
            recommendedMaxLv = 46,
            bossName = "千年暗金恐爪熊",
            ambientDesc = "遮天古木绵延千里，千年凶兽盘踞裂谷，每一步皆伴杀机。",
            chapterPrologue = "“越过外围界碑，白骨与紫环并存——敢深入星斗者，非狂即强。”"
        ),
        DungeonStage(
            index = 3,
            name = "冰火两仪眼 · 极北",
            levelRange = "47–62 级",
            recommendedMinLv = 47,
            recommendedMaxLv = 62,
            bossName = "万年冰帝残魂",
            ambientDesc = "寒泉炙渊交汇成太极奇境，绝世仙草与万年极致凶兽共生于此。",
            chapterPrologue = "“寒极生冰帝，炙极孕火凰。唯有调和冰火，方能踏入万年之门。”"
        ),
        DungeonStage(
            index = 4,
            name = "杀戮之都 · 地狱路",
            levelRange = "63–76 级",
            recommendedMinLv = 63,
            recommendedMaxLv = 76,
            bossName = "十首烈阳蛇皇",
            ambientDesc = "猩红杀气遮蔽苍穹，地狱窄道之下岩浆翻涌，唯有杀神能活着走出。",
            chapterPrologue = "“这里没有魂技怜悯，只有鲜血、堕落与通往杀神领域的唯一窄桥。”"
        ),
        DungeonStage(
            index = 5,
            name = "星斗核心 · 生命之湖",
            levelRange = "77–88 级",
            recommendedMinLv = 77,
            recommendedMaxLv = 88,
            bossName = "天青牛蟒 · 星斗之主",
            ambientDesc = "翠湖雾海深藏太古十万年霸主，踏入核心者皆需直面森罗帝威。",
            chapterPrologue = "“生命之湖水面如镜，镜下沉睡着令封号斗罗亦闻风丧胆的十万年兽皇。”"
        ),
        DungeonStage(
            index = 6,
            name = "海神岛 · 潮汐圣殿",
            levelRange = "89–100 级",
            recommendedMinLv = 89,
            recommendedMaxLv = 100,
            bossName = "深海魔鲸王",
            ambientDesc = "怒涛拍岸、神光垂落，斩杀百万年海皇即可开启四大神考登顶神王！",
            chapterPrologue = "“九环齐亮，波涛为证。斩破沧溟魔鲸之日，便是凡躯叩响神门之时！”"
        )
    )

    val enemyTemplates: List<EnemyTemplate> = listOf(
        // Stage 0: Notting Forest
        EnemyTemplate("bamboo", "孤竹灵", 0, false, false, ElementType.GRASS, null, 85, 0.90f, 0.84f, 0.88f, 12, "plant", "竹影抽击", "林间翠影无风自动，数道竹鞭破空袭来！"),
        EnemyTemplate("nether_wolf", "幽冥狼", 0, false, false, ElementType.WIND, ElementType.DARK, 170, 0.94f, 1.00f, 0.85f, 18, "wolf", "疾风爪撕", "低沉狼嚎穿透密林，幽绿双瞳已锁定你的咽喉！"),
        EnemyTemplate("flame_wolf", "烈火苍狼", 0, false, false, ElementType.FIRE, null, 260, 1.00f, 1.08f, 0.90f, 16, "wolf", "炙焰噬咬", "火星自狼吻滴落枯叶，热浪扑面而来！"),
        EnemyTemplate("mandala_snake", "曼陀罗蛇", 0, true, false, ElementType.POISON, ElementType.GRASS, 440, 1.36f, 1.15f, 1.04f, 16, "snake", "毒牙绞杀", "墨绿巨蟒盘踞古树，吐出腥甜毒信发出嘶鸣！"),
        EnemyTemplate("spider_boss", "百年人面魔蛛", 0, true, true, ElementType.POISON, ElementType.DARK, 920, 1.92f, 1.30f, 1.15f, 19, "spider", "八蛛毒网", "“咔哒咔哒——”诡异人面纹路在黑暗中亮起，八根毒矛骤然展开！"),

        // Stage 1: Soto Grand Arena Alley
        EnemyTemplate("shadow_duelist", "暗巷鬼影魂师", 1, false, false, ElementType.DARK, ElementType.WIND, 680, 0.98f, 1.06f, 0.94f, 20, "wolf", "幽冥鬼斩", "“小鬼，大斗魂场外的规矩是——赢家通吃！”"),
        EnemyTemplate("iron_rhino", "铁甲狂犀", 1, false, false, ElementType.EARTH, ElementType.METAL, 820, 1.12f, 1.02f, 1.20f, 13, "bear", "重甲冲撞", "蹄声震碎青石板，钢铁般的独角裹挟沙尘撞来！"),
        EnemyTemplate("flame_dancer", "烈焰狂徒", 1, true, false, ElementType.FIRE, ElementType.WIND, 1550, 1.38f, 1.24f, 1.04f, 21, "tiger", "火环乱舞", "两黄一紫魂环骤然腾起：“拿你的命做我的连胜垫脚石吧！”"),
        EnemyTemplate("thunder_hawk", "裂空雷隼", 1, true, false, ElementType.THUNDER, ElementType.WIND, 1850, 1.32f, 1.28f, 1.00f, 24, "angel", "雷羽俯冲", "尖啸裂空，翅羽间迸发出刺目电弧！"),
        EnemyTemplate("blood_lion_boss", "血煞狂狮斗魂王", 1, true, true, ElementType.FIRE, ElementType.METAL, 2600, 2.08f, 1.38f, 1.22f, 20, "tiger", "血狮裂魂吼", "“三百场不败的血煞狂狮在此！亮出你的魂环，让我看看你配不配活着离开索托！”"),

        // Stage 2: Star Dou Outskirts
        EnemyTemplate("ghost_tiger", "鬼虎", 2, false, false, ElementType.DARK, ElementType.WIND, 2400, 1.02f, 1.14f, 0.96f, 22, "tiger", "幽冥影袭", "黑雾骤聚，一头纯黑巨虎踏风无声扑出！"),
        EnemyTemplate("pink_lady", "粉红娘娘", 2, false, false, ElementType.GRASS, ElementType.POISON, 3200, 1.06f, 1.08f, 1.02f, 17, "plant", "迷幻毒雾", "甜腻粉雾悄然弥漫，令人气血沸腾失神！"),
        EnemyTemplate("earth_king", "大地之王", 2, true, false, ElementType.EARTH, ElementType.FIRE, 5400, 1.48f, 1.26f, 1.36f, 14, "scorpion", "岩浆裂地", "炙红巨蝎掀翻岩层，大地在熔岩巨钳下哀鸣！"),
        EnemyTemplate("thunder_vine", "雷鸣阎狱藤", 2, true, false, ElementType.THUNDER, ElementType.GRASS, 6800, 1.40f, 1.34f, 1.12f, 20, "plant", "狱雷鞭挞", "紫雷缠绕的嗜血古藤封锁四野，电光如蛇狂舞！"),
        EnemyTemplate("direclaw_bear", "千年暗金恐爪熊", 2, true, true, ElementType.METAL, ElementType.EARTH, 11500, 2.28f, 1.48f, 1.38f, 18, "bear", "暗金恐爪撕裂", "山谷回荡震天熊咆！一双暗金巨爪竟连空间都撕开细碎裂痕！"),

        // Stage 3: Ice-Fire Well & Far North
        EnemyTemplate("ice_scorpion_mob", "极北冰碧蝎", 3, false, false, ElementType.ICE, ElementType.POISON, 18000, 1.08f, 1.20f, 1.12f, 23, "scorpion", "极寒尾针", "碧绿冰尾如弯月高扬，霜雾所过之处草木皆碎！"),
        EnemyTemplate("fire_guardian", "烈火杏卫", 3, false, false, ElementType.FIRE, ElementType.EARTH, 24000, 1.16f, 1.25f, 1.16f, 18, "golem", "炽阳爆裂", "炙泉之中站起一尊熔岩火卫，双拳燃着白炽烈焰！"),
        EnemyTemplate("snow_titan", "泰坦雪魔", 3, true, false, ElementType.ICE, ElementType.EARTH, 42000, 1.58f, 1.34f, 1.40f, 16, "bear", "冰河崩碎", "雪山崩塌般沉重的脚步逼近，极北巨魔怒目圆睁！"),
        EnemyTemplate("ice_empress", "万年冰帝残魂", 3, true, true, ElementType.ICE, ElementType.METAL, 72000, 2.48f, 1.56f, 1.36f, 25, "empress", "永冻之域", "“凡人也敢觊觎极致之冰？且在本帝的永冻领域里化作冰雕吧！”"),

        // Stage 4: Slaughter City & Hell Road
        EnemyTemplate("blood_bat_king", "血红蝙蝠王", 4, false, false, ElementType.POISON, ElementType.DARK, 48000, 1.15f, 1.32f, 1.12f, 26, "dragon", "血毒风暴", "千百道腥红翼影遮天蔽日，尖锐声波直刺识海！"),
        EnemyTemplate("slaughter_knight", "堕落杀戮使者", 4, false, false, ElementType.DARK, ElementType.METAL, 56000, 1.20f, 1.36f, 1.20f, 24, "angel", "猩红断罪斩", "“地狱路不容活口——把你的杀气献祭给杀戮之王！”"),
        EnemyTemplate("dark_evil_tiger", "暗魔邪神虎", 4, true, false, ElementType.DARK, ElementType.THUNDER, 84000, 1.64f, 1.48f, 1.28f, 27, "tiger", "邪神雷狱", "至邪黑雷缠绕虎躯，连神祇都忌惮的禁忌凶兽现身！"),
        EnemyTemplate("sun_serpent_boss", "十首烈阳蛇皇", 4, true, true, ElementType.FIRE, ElementType.POISON, 108000, 2.66f, 1.62f, 1.40f, 25, "snake", "十首烈阳焚世", "岩浆沸腾翻涌，十颗赤金蛇首齐齐吐出毁灭内丹之炎！"),

        // Stage 5: Star Dou Core & Lake of Life
        EnemyTemplate("emerald_swan_guard", "碧姬侍卫 · 古树精", 5, false, false, ElementType.GRASS, ElementType.LIGHT, 96000, 1.24f, 1.36f, 1.32f, 22, "plant", "生命绞杀藤", "生命之湖畔古木苏醒，浩瀚森罗之力化作巨网压来！"),
        EnemyTemplate("titan_guard", "泰坦巨猿分影", 5, true, false, ElementType.EARTH, ElementType.METAL, 145000, 1.72f, 1.54f, 1.48f, 22, "bear", "泰坦重力天崩", "“人类魂师，止步于此！核心区不是你能染指之地！”"),
        EnemyTemplate("azure_python", "天青牛蟒 · 星斗之主", 5, true, true, ElementType.ICE, ElementType.THUNDER, 185000, 2.86f, 1.68f, 1.48f, 25, "dragon", "天青迟钝神爪", "生命之湖裂开百丈巨浪，牛首蟒身的十万年森林帝皇昂首俯视苍生！"),

        // Stage 6: Sea God Island & Tide Sanctuary
        EnemyTemplate("holy_knight", "海神圣殿卫", 6, false, false, ElementType.LIGHT, ElementType.ICE, 160000, 1.30f, 1.42f, 1.36f, 26, "angel", "圣光潮汐", "“欲登海神阶梯者，先接圣殿守卫三戟！”"),
        EnemyTemplate("abyss_leviathan", "深海魔龙鲨", 6, true, false, ElementType.ICE, ElementType.METAL, 320000, 1.78f, 1.60f, 1.44f, 28, "dragon", "沧溟撕裂", "血色海潮翻卷而起，深海霸主携滔天巨浪狂噬而来！"),
        EnemyTemplate("whale_king", "深海魔鲸王", 6, true, true, ElementType.THUNDER, ElementType.ICE, 1000000, 3.35f, 1.84f, 1.58f, 30, "whale", "百万年雷海灭世", "“九十九万年修为只差半步成神！渺小的封号斗罗，便用你的血肉助本王破境吧！”")
    )

    fun enemiesForStage(stageIndex: Int, elite: Boolean, boss: Boolean): EnemyTemplate {
        val clamped = stageIndex.coerceIn(0, dungeonStages.lastIndex)
        val exact = enemyTemplates.filter {
            it.stageIndex == clamped && it.isBoss == boss && (boss || it.isElite == elite)
        }
        return if (exact.isNotEmpty()) exact.random()
        else enemyTemplates.firstOrNull { it.stageIndex == clamped && !it.isBoss }
            ?: enemyTemplates.first { it.stageIndex == clamped }
    }

    fun godTrialBoss(path: GodTrialPath, trialStage: Int): EnemyTemplate {
        val isFinal = trialStage >= 9
        val years = if (isFinal) 1_000_000 else 120_000 + trialStage * 85_000
        val name = when (path) {
            GodTrialPath.SEA_GOD -> if (isFinal) "旧海神残影" else "海神第${trialStage}考 · 潮汐守护"
            GodTrialPath.ASURA_GOD -> if (isFinal) "修罗剑尊投影" else "修罗第${trialStage}考 · 杀神傀儡"
            GodTrialPath.ANGEL_GOD -> if (isFinal) "六翼天使古神" else "天使第${trialStage}考 · 圣域裁决"
            GodTrialPath.RAKSHASA_GOD -> if (isFinal) "罗刹魔神真身" else "罗刹第${trialStage}考 · 怨念魔镰"
        }
        val quote = when {
            isFinal -> "“九考已至尽头！斩破吾之神影，这尊神王宝座便归你所有！”"
            else -> "“凡躯承神位，当经九死之劫——接下神界第${trialStage}重审判！”"
        }
        return EnemyTemplate(
            id = "god_${path.name}_$trialStage",
            name = name,
            stageIndex = dungeonStages.lastIndex,
            isElite = true,
            isBoss = true,
            element = path.element,
            secondaryElement = if (isFinal) ElementType.LIGHT else ElementType.DARK,
            baseYears = years,
            hpScale = 2.65f + trialStage * 0.22f,
            atkScale = 1.62f + trialStage * 0.08f,
            defScale = 1.46f + trialStage * 0.06f,
            spdBase = 26 + trialStage,
            spriteKey = if (path == GodTrialPath.ANGEL_GOD) "angel" else if (path == GodTrialPath.SEA_GOD) "whale" else "empress",
            specialSkillName = "${path.godTitle}审判",
            introQuote = quote
        )
    }

    fun generateSkillForElement(
        element: ElementType,
        years: Int,
        slotIndex: Int,
        isBonus: Boolean = false,
        excludeBaseNames: Set<String> = emptySet()
    ): SpiritSkill = GameEventsAndSkills.generateUniqueSkillForElement(
        element = element,
        years = years,
        slotIndex = slotIndex,
        isBonus = isBonus,
        excludeBaseNames = excludeBaseNames
    )

    fun generateSpiritBone(stageIndex: Int, preferredElement: ElementType? = null): SpiritBone {
        val slot = BoneSlot.entries.random()
        val elem = preferredElement ?: ElementType.entries.random()
        val years = when (stageIndex) {
            0 -> Random.nextInt(400, 1200)
            1 -> Random.nextInt(1500, 5500)
            2 -> Random.nextInt(5500, 18000)
            3 -> Random.nextInt(18000, 55000)
            4 -> Random.nextInt(45000, 95000)
            5 -> Random.nextInt(80000, 160000)
            else -> Random.nextInt(120000, 340000)
        }
        val scale = (years / 10000f).coerceIn(0.32f, 8.5f)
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
            hpBonus = if (slot == BoneSlot.TORSO) (68 * scale).toInt() else (22 * scale).toInt(),
            atkBonus = if (slot == BoneSlot.LEFT_ARM) (15 * scale).toInt() else (4 * scale).toInt(),
            defBonus = if (slot == BoneSlot.TORSO) (11 * scale).toInt() else (3 * scale).toInt(),
            spdBonus = if (slot == BoneSlot.LEFT_LEG) (6 + (scale * 3).toInt()) else 0,
            critBonus = if (slot == BoneSlot.HEAD) (0.06f + scale * 0.015f).coerceAtMost(0.24f) else 0f,
            dodgeBonus = if (slot == BoneSlot.RIGHT_LEG) (0.07f + scale * 0.015f).coerceAtMost(0.26f) else 0f,
            skillDmgBonus = if (slot == BoneSlot.RIGHT_ARM) (0.10f + scale * 0.03f).coerceAtMost(0.42f) else 0f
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

    /**
     * Expanded 8-row branching dungeon spire (Rows 0..7) with Mystery Fog tiles,
     * dynamic node randomization, and rich chapter-themed node titles!
     */
    fun generateDungeonFloor(stageIndex: Int): List<DungeonNode> {
        val stage = dungeonStages[stageIndex.coerceIn(0, dungeonStages.lastIndex)]
        val midRow2Center = if (Random.nextFloat() < 0.55f) NodeType.MYSTERY_FOG else NodeType.EVENT
        val midRow4Left = if (Random.nextFloat() < 0.60f) NodeType.MYSTERY_FOG else NodeType.NORMAL_BEAST
        val midRow5Center = if (Random.nextFloat() < 0.50f) NodeType.MYSTERY_FOG else NodeType.ELITE_BEAST

        return listOf(
            // Row 0: Entry frontier
            DungeonNode("r0_0", 0, 0, NodeType.NORMAL_BEAST, "外林巡猎", false, listOf("r1_0", "r1_1")),
            DungeonNode("r0_1", 0, 2, NodeType.MYSTERY_FOG, "未知密径", false, listOf("r1_1", "r1_2")),

            // Row 1: Early divergence
            DungeonNode("r1_0", 1, 0, NodeType.MYSTERY_FOG, "迷雾异兆", false, listOf("r2_0", "r2_1")),
            DungeonNode("r1_1", 1, 1, NodeType.NORMAL_BEAST, "兽群游哨", false, listOf("r2_0", "r2_1", "r2_2")),
            DungeonNode("r1_2", 1, 2, NodeType.EVENT, "古道奇遇", false, listOf("r2_1", "r2_2")),

            // Row 2: First test & economy
            DungeonNode("r2_0", 2, 0, NodeType.ELITE_BEAST, "精英兽穴", false, listOf("r3_0", "r3_1")),
            DungeonNode("r2_1", 2, 1, midRow2Center, if (midRow2Center == NodeType.MYSTERY_FOG) "深林迷雾" else "秘境残迹", false, listOf("r3_0", "r3_1", "r3_2")),
            DungeonNode("r2_2", 2, 2, NodeType.MERCHANT, "黑市行商", false, listOf("r3_1", "r3_2")),

            // Row 3: Mid-chapter respite / ambush
            DungeonNode("r3_0", 3, 0, NodeType.CAMPFIRE, "篝火驿站", false, listOf("r4_0", "r4_1")),
            DungeonNode("r3_1", 3, 1, NodeType.NORMAL_BEAST, "幽谷猎环", false, listOf("r4_0", "r4_1", "r4_2")),
            DungeonNode("r3_2", 3, 2, NodeType.MYSTERY_FOG, "暗影迷阵", false, listOf("r4_1", "r4_2")),

            // Row 4: Escalation
            DungeonNode("r4_0", 4, 0, midRow4Left, if (midRow4Left == NodeType.MYSTERY_FOG) "诡谲瘴谷" else "荒野强敌", false, listOf("r5_0", "r5_1")),
            DungeonNode("r4_1", 4, 1, NodeType.EVENT, "灵脉秘境", false, listOf("r5_0", "r5_1", "r5_2")),
            DungeonNode("r4_2", 4, 2, NodeType.ELITE_BEAST, "霸主哨岗", false, listOf("r5_1", "r5_2")),

            // Row 5: Deep gauntlet
            DungeonNode("r5_0", 5, 0, NodeType.NORMAL_BEAST, "核心血路", false, listOf("r6_0")),
            DungeonNode("r5_1", 5, 1, midRow5Center, if (midRow5Center == NodeType.MYSTERY_FOG) "命运迷雾" else "凶兽巢窟", false, listOf("r6_0", "r6_1")),
            DungeonNode("r5_2", 5, 2, NodeType.ELITE_BEAST, "护殿强敌", false, listOf("r6_1")),

            // Row 6: Pre-Boss preparation
            DungeonNode("r6_0", 6, 0, NodeType.CAMPFIRE, "决战营地", false, listOf("r7_1")),
            DungeonNode("r6_1", 6, 2, NodeType.MERCHANT, "秘宝黑市", false, listOf("r7_1")),

            // Row 7: Chapter Boss
            DungeonNode("r7_1", 7, 1, NodeType.BOSS, stage.bossName, false, emptyList())
        )
    }

    fun generateEventForStage(
        stageIndex: Int,
        player: PlayerState,
        forceSudden: Boolean = false
    ): DungeonEvent = GameEventsAndSkills.generateRandomEvent(stageIndex, player, forceSudden)

    fun generateMerchantStock(stageIndex: Int): List<MerchantItem> = listOf(
        MerchantItem("pot", "香肠大叔恢复香肠 x2", "战斗中立即回复45%生命与35%魂力（受难度影响）", 75 + stageIndex * 8, "POTION"),
        MerchantItem("herb_limit", "鲸胶淬体膏", "永久提升魂环安全吸收上限 +18%", 110 + stageIndex * 28, "HERB_LIMIT"),
        MerchantItem("bone_box", "神秘万年魂骨匣", "随机开出一件符合当前章节的高年份常规魂骨", 145 + stageIndex * 42, "BONE"),
        MerchantItem("polish", "锯齿魂环锻造石", "当前所有已装备魂环年限暴涨 +25%", 135 + stageIndex * 46, "RING_POLISH")
    )
}
