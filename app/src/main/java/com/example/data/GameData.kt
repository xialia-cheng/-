package com.example.data

import com.example.model.*
import kotlin.math.pow
import kotlin.random.Random

object GameData {

    val martialSouls: List<MartialSoul> = listOf(
        MartialSoul(
            id = "blue_silver_grass",
            name = "蓝银草",
            evolvedName = "蓝银皇",
            form = SoulForm.PLANT,
            element = ElementType.GRASS,
            title = "缠绕续航 · 皇者血脉",
            description = "回合末自动回血回蓝，控制命中+15%，续航与控场兼备。",
            baseHp = 195, baseMp = 115, baseAtk = 22, baseDef = 16, baseSpd = 16, baseCrit = 0.10f,
            spriteKey = "grass",
            passiveTraitName = "春风吹又生",
            passiveTraitDesc = "回合末回3.5%血/2.5%魂 · 治疗+12%/控+15%/穿甲+6%",
            signatureArtName = "蓝银领域",
            signatureArtDesc = "定身1回合 · 回14%血与14%魂（耗12%魂）",
            signatureCooldown = 4,
            innateSkillName = "蓝银缠绕",
            innateSkillDesc = "藤蔓抽击并尝试束缚敌方"
        ),
        MartialSoul(
            id = "titan_ape",
            name = "泰坦巨猿",
            evolvedName = "大地泰坦王",
            form = SoulForm.BEAST,
            element = ElementType.EARTH,
            title = "厚盾反伤 · 重力震慑",
            description = "天生减伤10%并反震防御与来伤，攻守稳健的重装兽武魂。",
            baseHp = 240, baseMp = 95, baseAtk = 25, baseDef = 22, baseSpd = 12, baseCrit = 0.10f,
            spriteKey = "earth",
            passiveTraitName = "重力泥沼",
            passiveTraitDesc = "减伤10% · 受击反伤(16%防+12%来伤,≤95%攻)",
            signatureArtName = "泰坦苍穹破",
            signatureArtDesc = "获32%最大生命厚盾并破甲2回合（耗24%魂）",
            signatureCooldown = 4,
            innateSkillName = "巨猿重拳",
            innateSkillDesc = "重力重拳砸击并凝结护盾"
        ),
        MartialSoul(
            id = "evil_phoenix",
            name = "邪火凤凰",
            evolvedName = "十首火凤凰",
            form = SoulForm.BEAST,
            element = ElementType.FIRE,
            title = "叠层灼烧 · 浴火重生",
            description = "灼烧伤害+25%，每局濒死浴火重生一次，持续爆发极强。",
            baseHp = 185, baseMp = 115, baseAtk = 29, baseDef = 13, baseSpd = 17, baseCrit = 0.16f,
            spriteKey = "fire",
            passiveTraitName = "浴火涅槃",
            passiveTraitDesc = "每局复活1次(50%血) · 灼烧+25%",
            signatureArtName = "凤凰啸天击",
            signatureArtDesc = "引爆全部灼烧真伤并重燃2层（耗24%魂）",
            signatureCooldown = 4,
            innateSkillName = "邪火羽箭",
            innateSkillDesc = "邪火射杀并叠加1层灼烧"
        ),
        MartialSoul(
            id = "ice_scorpion",
            name = "冰碧帝皇蝎",
            evolvedName = "极致冰帝",
            form = SoulForm.BEAST,
            element = ElementType.ICE,
            title = "极致之冰 · 冰冻破防",
            description = "对冰冻/破甲目标全招式增伤30%，擅长强控与穿甲斩杀。",
            baseHp = 188, baseMp = 120, baseAtk = 27, baseDef = 16, baseSpd = 18, baseCrit = 0.15f,
            spriteKey = "ice",
            passiveTraitName = "极致之冰",
            passiveTraitDesc = "对冰冻/破甲目标全招式增伤30%",
            signatureArtName = "永冻之域",
            signatureArtDesc = "高概率冰冻1回合+破甲2回合（耗24%魂）",
            signatureCooldown = 4,
            innateSkillName = "冰碧寒螯",
            innateSkillDesc = "极寒蝎螯刺击并尝试冰冻"
        ),
        MartialSoul(
            id = "blue_lightning_dragon",
            name = "蓝电霸王龙",
            evolvedName = "雷霆圣龙",
            form = SoulForm.BEAST,
            element = ElementType.THUNDER,
            title = "雷霆龙化 · 破盾连锁",
            description = "每30级解锁一重龙化增攻（最高+25%）与破盾+30%，雷伤凌厉。",
            baseHp = 205, baseMp = 105, baseAtk = 30, baseDef = 16, baseSpd = 18, baseCrit = 0.18f,
            spriteKey = "thunder",
            passiveTraitName = "雷霆龙化",
            passiveTraitDesc = "30/60/90级攻+8/16/25% · 破盾+10/20/30%",
            signatureArtName = "真龙怒雷",
            signatureArtDesc = "3段连锁紫雷破盾并概率麻痹（耗24%魂）",
            signatureCooldown = 4,
            innateSkillName = "雷霆龙爪",
            innateSkillDesc = "雷弧双爪2段撕裂并概率震晕破盾"
        ),
        MartialSoul(
            id = "swift_swallow",
            name = "尖尾雨燕",
            evolvedName = "九霄风鹏",
            form = SoulForm.BEAST,
            element = ElementType.WIND,
            title = "极速先手 · 疾风连斩",
            description = "天生高闪避+14%，速度占优时享额外+10%暴击与+15%先手增伤。",
            baseHp = 170, baseMp = 110, baseAtk = 25, baseDef = 12, baseSpd = 26, baseCrit = 0.20f,
            spriteKey = "wind",
            passiveTraitName = "极速先手",
            passiveTraitDesc = "闪避+14% · 速>=敌90%触发先手暴击与增伤",
            signatureArtName = "疾风残影",
            signatureArtDesc = "极速3连斩且本回合闪避+45%（耗18%魂）",
            signatureCooldown = 3,
            innateSkillName = "燕翼风刃",
            innateSkillDesc = "极速连续劈出2道风刃"
        ),
        MartialSoul(
            id = "clear_sky_hammer",
            name = "昊天锤",
            evolvedName = "修罗昊天锤",
            form = SoulForm.TOOL,
            element = ElementType.METAL,
            title = "乱披风蓄势 · 大须弥炸环",
            description = "连击叠攻+6%/层（5层+30%）+穿甲18%，独享无消耗爆发炸环。",
            baseHp = 200, baseMp = 100, baseAtk = 33, baseDef = 15, baseSpd = 15, baseCrit = 0.22f,
            spriteKey = "metal",
            passiveTraitName = "乱披风蓄势",
            passiveTraitDesc = "连击叠攻+6%/层(5层) · 穿甲18%",
            signatureArtName = "大须弥炸环",
            signatureArtDesc = "震碎最高年限魂环，2回合攻+65%（加算爆发池，1T冷却）",
            signatureCooldown = 1,
            innateSkillName = "乱披风 · 起势",
            innateSkillDesc = "重锤破防砸击并叠加乱披风"
        ),
        MartialSoul(
            id = "jade_phosphor_serpent",
            name = "碧磷蛇皇",
            evolvedName = "九幽毒皇",
            form = SoulForm.BEAST,
            element = ElementType.POISON,
            title = "剧毒真伤 · 毒雾蚀骨",
            description = "所有攻击自动叠毒，剧毒真伤无视防御且额外+30%。",
            baseHp = 185, baseMp = 120, baseAtk = 24, baseDef = 15, baseSpd = 18, baseCrit = 0.13f,
            spriteKey = "poison",
            passiveTraitName = "剧毒侵蚀",
            passiveTraitDesc = "攻击自动叠毒 · 毒伤+30%无视防御",
            signatureArtName = "碧磷毒阵",
            signatureArtDesc = "叠3层剧毒并立刻引爆真伤（耗24%魂）",
            signatureCooldown = 4,
            innateSkillName = "碧磷毒牙",
            innateSkillDesc = "腐蚀毒雾侵蚀目标并叠毒"
        ),
        MartialSoul(
            id = "six_winged_angel",
            name = "六翼天使",
            evolvedName = "神圣炽天使",
            form = SoulForm.SPECIAL,
            element = ElementType.LIGHT,
            title = "神圣净化 · 天使领域",
            description = "开战自带12%圣光护盾，全目标圣光易伤+12%（对暗/毒+24%）。",
            baseHp = 205, baseMp = 130, baseAtk = 28, baseDef = 17, baseSpd = 20, baseCrit = 0.16f,
            spriteKey = "light",
            passiveTraitName = "天使神辉",
            passiveTraitDesc = "开战12%圣盾 · 全目标增伤12%(暗/毒+24%)",
            signatureArtName = "天使领域",
            signatureArtDesc = "回22%血+圣裁重击并致盲2回合（耗24%魂）",
            signatureCooldown = 4,
            innateSkillName = "圣光剑芒",
            innateSkillDesc = "金色圣辉斩击并小幅回血"
        ),
        MartialSoul(
            id = "spirit_eyes",
            name = "灵眸 · 幽冥猫",
            evolvedName = "命运灵眸",
            form = SoulForm.SPECIAL,
            element = ElementType.DARK,
            title = "精神洞察 · 暗影必暴",
            description = "暴击+10%/暴伤+20%，魂环吸收安全上限+18%，爆发凌厉。",
            baseHp = 180, baseMp = 130, baseAtk = 27, baseDef = 13, baseSpd = 22, baseCrit = 0.24f,
            spriteKey = "dark",
            passiveTraitName = "精神探测",
            passiveTraitDesc = "暴击+10%/暴伤+20% · 吸环上限+18%",
            signatureArtName = "灵魂冲击",
            signatureArtDesc = "高穿甲必暴精神打击+致盲诅咒2回合（耗24%魂）",
            signatureCooldown = 4,
            innateSkillName = "精神干扰",
            innateSkillDesc = "精神射线高暴击洞穿敌方"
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
        EnemyTemplate("shadow_duelist", "暗巷鬼影魂师", 1, false, false, ElementType.DARK, ElementType.WIND, 680, 0.98f, 1.06f, 0.94f, 20, "human_bandit_rogue", "幽冥鬼斩", "“小鬼，大斗魂场外的规矩是——赢家通吃！”"),
        EnemyTemplate("iron_rhino", "铁甲狂犀", 1, false, false, ElementType.EARTH, ElementType.METAL, 820, 1.12f, 1.02f, 1.20f, 13, "bear", "重甲冲撞", "蹄声震碎青石板，钢铁般的独角裹挟沙尘撞来！"),
        EnemyTemplate("gale_swallow_mob", "青羽疾风隼", 1, false, false, ElementType.WIND, ElementType.LIGHT, 740, 0.94f, 1.10f, 0.88f, 26, "angel", "罡风羽刃", "青影掠过斗魂巷檐角，数道罡风瞬间封锁退路！"),
        EnemyTemplate("bronze_sword_duelist", "玄铁剑魂师", 1, false, false, ElementType.METAL, null, 790, 1.04f, 1.12f, 1.08f, 18, "human_arena_champion", "重剑断金", "“大斗魂场连胜者在此，接我一记玄铁重剑！”"),
        EnemyTemplate("flame_dancer", "烈焰狂徒", 1, true, false, ElementType.FIRE, ElementType.WIND, 1550, 1.38f, 1.24f, 1.04f, 21, "human_arena_champion", "火环乱舞", "两黄一紫魂环骤然腾起：“拿你的命做我的连胜垫脚石吧！”"),
        EnemyTemplate("thunder_hawk", "裂空雷隼", 1, true, false, ElementType.THUNDER, ElementType.WIND, 1850, 1.32f, 1.28f, 1.00f, 24, "angel", "雷羽俯冲", "尖啸裂空，翅羽间迸发出刺目电弧！"),
        EnemyTemplate("blood_lion_boss", "血煞狂狮斗魂王", 1, true, true, ElementType.FIRE, ElementType.METAL, 2600, 2.08f, 1.38f, 1.22f, 20, "human_arena_champion", "血狮裂魂吼", "“三百场不败的血煞狂狮在此！亮出你的魂环，让我看看你配不配活着离开索托！”"),

        // Stage 2: Star Dou Outskirts
        EnemyTemplate("ghost_tiger", "鬼虎", 2, false, false, ElementType.DARK, ElementType.WIND, 2400, 1.02f, 1.14f, 0.96f, 22, "tiger", "幽冥影袭", "黑雾骤聚，一头纯黑巨虎踏风无声扑出！"),
        EnemyTemplate("pink_lady", "粉红娘娘", 2, false, false, ElementType.GRASS, ElementType.POISON, 3200, 1.06f, 1.08f, 1.02f, 17, "plant", "迷幻毒雾", "甜腻粉雾悄然弥漫，令人气血沸腾失神！"),
        EnemyTemplate("storm_lynx", "千年飓风魔狼", 2, false, false, ElementType.WIND, ElementType.THUNDER, 3600, 1.04f, 1.18f, 0.94f, 26, "wolf", "飓风撕裂", "青色龙卷缠绕巨狼四蹄，林间古木纷纷折断！"),
        EnemyTemplate("radiant_deer", "圣光独角灵鹿", 2, false, false, ElementType.LIGHT, ElementType.GRASS, 3900, 1.10f, 1.12f, 1.10f, 22, "angel", "圣辉净化波", "洁白独角绽放耀眼金光，森罗圣域令人不敢直视！"),
        EnemyTemplate("earth_king", "大地之王", 2, true, false, ElementType.EARTH, ElementType.FIRE, 5400, 1.48f, 1.26f, 1.36f, 14, "scorpion", "岩浆裂地", "炙红巨蝎掀翻岩层，大地在熔岩巨钳下哀鸣！"),
        EnemyTemplate("thunder_vine", "雷鸣阎狱藤", 2, true, false, ElementType.THUNDER, ElementType.GRASS, 6800, 1.40f, 1.34f, 1.12f, 20, "plant", "狱雷鞭挞", "紫雷缠绕的嗜血古藤封锁四野，电光如蛇狂舞！"),
        EnemyTemplate("direclaw_bear", "千年暗金恐爪熊", 2, true, true, ElementType.METAL, ElementType.EARTH, 11500, 2.28f, 1.48f, 1.38f, 18, "bear", "暗金恐爪撕裂", "山谷回荡震天熊咆！一双暗金巨爪竟连空间都撕开细碎裂痕！"),

        // Stage 3: Ice-Fire Well & Far North
        EnemyTemplate("ice_scorpion_mob", "极北冰碧蝎", 3, false, false, ElementType.ICE, ElementType.POISON, 18000, 1.08f, 1.20f, 1.12f, 23, "scorpion", "极寒尾针", "碧绿冰尾如弯月高扬，霜雾所过之处草木皆碎！"),
        EnemyTemplate("fire_guardian", "烈火杏卫", 3, false, false, ElementType.FIRE, ElementType.EARTH, 24000, 1.16f, 1.25f, 1.16f, 18, "golem", "炽阳爆裂", "炙泉之中站起一尊熔岩火卫，双拳燃着白炽烈焰！"),
        EnemyTemplate("frost_gale_roc", "极北暴风冰鹏", 3, false, false, ElementType.WIND, ElementType.ICE, 26000, 1.12f, 1.28f, 1.04f, 28, "angel", "冰风暴羽", "暴雪裹挟飓风俯冲而下，翼展遮蔽极北苍穹！"),
        EnemyTemplate("mithril_golem", "秘银剑傀", 3, true, false, ElementType.METAL, ElementType.LIGHT, 38000, 1.52f, 1.38f, 1.38f, 20, "golem", "万剑穿心", "古遗迹守护剑傀苏醒，周身浮现百道锐利金芒！"),
        EnemyTemplate("snow_titan", "泰坦雪魔", 3, true, false, ElementType.ICE, ElementType.EARTH, 42000, 1.58f, 1.34f, 1.40f, 16, "bear", "冰河崩碎", "雪山崩塌般沉重的脚步逼近，极北巨魔怒目圆睁！"),
        EnemyTemplate("ice_empress", "万年冰帝残魂", 3, true, true, ElementType.ICE, ElementType.METAL, 72000, 2.48f, 1.56f, 1.36f, 25, "empress", "永冻之域", "“凡人也敢觊觎极致之冰？且在本帝的永冻领域里化作冰雕吧！”"),

        // Stage 4: Slaughter City & Hell Road
        EnemyTemplate("blood_bat_king", "血红蝙蝠王", 4, false, false, ElementType.POISON, ElementType.DARK, 48000, 1.15f, 1.32f, 1.12f, 26, "dragon", "血毒风暴", "千百道腥红翼影遮天蔽日，尖锐声波直刺识海！"),
        EnemyTemplate("slaughter_knight", "堕落杀戮使者", 4, false, false, ElementType.DARK, ElementType.METAL, 56000, 1.20f, 1.36f, 1.20f, 24, "human_slaughter_contra", "猩红断罪斩", "“地狱路不容活口——把你的杀气献祭给杀戮之王！”"),
        EnemyTemplate("crimson_blade_warden", "修罗血剑守卫", 4, false, false, ElementType.METAL, ElementType.FIRE, 62000, 1.22f, 1.42f, 1.24f, 25, "golem", "血刃断魂", "猩红杀意凝成巨剑，斩落之处空气尽数撕裂！"),
        EnemyTemplate("dark_evil_tiger", "暗魔邪神虎", 4, true, false, ElementType.DARK, ElementType.THUNDER, 84000, 1.64f, 1.48f, 1.28f, 27, "tiger", "邪神雷狱", "至邪黑雷缠绕虎躯，连神祇都忌惮的禁忌凶兽现身！"),
        EnemyTemplate("sun_serpent_boss", "十首烈阳蛇皇", 4, true, true, ElementType.FIRE, ElementType.POISON, 108000, 2.66f, 1.62f, 1.40f, 25, "snake", "十首烈阳焚世", "岩浆沸腾翻涌，十颗赤金蛇首齐齐吐出毁灭内丹之炎！"),

        // Stage 5: Star Dou Core & Lake of Life
        EnemyTemplate("emerald_swan_guard", "碧姬侍卫 · 古树精", 5, false, false, ElementType.GRASS, ElementType.LIGHT, 96000, 1.24f, 1.36f, 1.32f, 22, "plant", "生命绞杀藤", "生命之湖畔古木苏醒，浩瀚森罗之力化作巨网压来！"),
        EnemyTemplate("celestial_wind_dragon", "九霄翡翠风龙", 5, false, false, ElementType.WIND, ElementType.LIGHT, 118000, 1.28f, 1.44f, 1.22f, 30, "dragon", "青天龙卷灭", "十万年翠翼风龙盘旋生命之湖上空，飓风如刃撕天！"),
        EnemyTemplate("titan_guard", "泰坦巨猿分影", 5, true, false, ElementType.EARTH, ElementType.METAL, 145000, 1.72f, 1.54f, 1.48f, 22, "bear", "泰坦重力天崩", "“人类魂师，止步于此！核心区不是你能染指之地！”"),
        EnemyTemplate("golden_lion_sovereign", "三眼金猊 · 瑞兽分影", 5, true, false, ElementType.LIGHT, ElementType.FIRE, 158000, 1.68f, 1.56f, 1.38f, 28, "tiger", "命运圣炎", "帝皇瑞兽第三只金瞳睁开，炽盛圣光贯穿天地！"),
        EnemyTemplate("azure_python", "天青牛蟒 · 星斗之主", 5, true, true, ElementType.ICE, ElementType.THUNDER, 185000, 2.86f, 1.68f, 1.48f, 25, "dragon", "天青迟钝神爪", "生命之湖裂开百丈巨浪，牛首蟒身的十万年森林帝皇昂首俯视苍生！"),

        // Stage 6: Sea God Island & Tide Sanctuary
        EnemyTemplate("holy_knight", "海神圣殿卫", 6, false, false, ElementType.LIGHT, ElementType.ICE, 160000, 1.30f, 1.42f, 1.36f, 26, "human_sea_guard", "圣光潮汐", "“欲登海神阶梯者，先接圣殿守卫三戟！”"),
        EnemyTemplate("tempest_trident_guard", "海神七圣柱 · 飓风守卫", 6, false, false, ElementType.WIND, ElementType.METAL, 210000, 1.34f, 1.48f, 1.32f, 31, "human_sea_guard", "沧海破空戟", "狂风卷起百丈海浪，黄金长戟直指来犯者眉心！"),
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

    /**
     * Scouts 3 distinct targets for HUNTING_GROUND nodes:
     * 1) Steady normal beast in this stage
     * 2) Same-element affinity beast (from this stage or closest stage)
     * 3) High-year risky elite beast in this stage
     */
    fun scoutHuntingGroundTargets(stageIndex: Int, preferredElement: ElementType): List<EnemyTemplate> {
        val clamped = stageIndex.coerceIn(0, dungeonStages.lastIndex)
        val stagePool = enemyTemplates.filter { it.stageIndex == clamped && !it.isBoss }
        val steady = stagePool.filter { !it.isElite }.randomOrNull() ?: stagePool.first()
        val affinity = enemyTemplates
            .filter { !it.isBoss && (it.element == preferredElement || it.secondaryElement == preferredElement) && it.id != steady.id }
            .minByOrNull { kotlin.math.abs(it.stageIndex - clamped) }
            ?: stagePool.firstOrNull { it.id != steady.id }
            ?: steady
        val riskyElite = stagePool
            .filter { it.isElite && it.id != steady.id && it.id != affinity.id }
            .randomOrNull()
            ?: stagePool.firstOrNull { it.isElite }
            ?: enemyTemplates.filter { !it.isBoss && it.stageIndex == (clamped + 1).coerceAtMost(dungeonStages.lastIndex) }.firstOrNull()
            ?: steady
        return listOf(steady, affinity, riskyElite).distinctBy { it.id }
    }

    fun godTrialBoss(path: GodTrialPath, trialStage: Int): EnemyTemplate {
        val isFinal = trialStage >= 9
        val years = if (isFinal) 1_000_000 else 120_000 + trialStage * 85_000
        val name = when (path) {
            GodTrialPath.SEA_GOD -> if (isFinal) "旧海神残影" else "海神第${trialStage}考 · 潮汐守护"
            GodTrialPath.ASURA_GOD -> if (isFinal) "修罗剑尊投影" else "修罗第${trialStage}考 · 杀神傀儡"
            GodTrialPath.ANGEL_GOD -> if (isFinal) "六翼天使古神" else "天使第${trialStage}考 · 圣域裁决"
            GodTrialPath.RAKSHASA_GOD -> if (isFinal) "罗刹魔神真身" else "罗刹第${trialStage}考 · 怨念魔镰"
            GodTrialPath.LIFE_GOD -> if (isFinal) "生命女神古树灵" else "生命第${trialStage}考 · 翠藤圣卫"
            GodTrialPath.DESTRUCTION_GOD -> if (isFinal) "毁灭神王雷尊影" else "毁灭第${trialStage}考 · 紫雷判官"
        }
        val quote = when {
            isFinal -> "“九考已至尽头！斩破吾之神影，这尊神王宝座便归你所有！”"
            else -> "“凡躯承神位，当经九死之劫——接下神界第${trialStage}重审判！”"
        }
        val sprite = when (path) {
            GodTrialPath.ANGEL_GOD -> "angel"
            GodTrialPath.SEA_GOD -> "whale"
            GodTrialPath.LIFE_GOD -> "plant"
            GodTrialPath.DESTRUCTION_GOD -> "dragon"
            else -> "empress"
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
            hpScale = 2.65f + trialStage * 0.145f,
            atkScale = 1.56f + trialStage * 0.05f,
            defScale = 1.38f + trialStage * 0.04f,
            spdBase = 26 + trialStage,
            spriteKey = sprite,
            specialSkillName = "${path.godTitle}审判",
            introQuote = quote
        )
    }

    data class DivineBossDef(
        val id: String,
        val tierRank: DivineRank,
        val promoteTo: DivineRank,
        val template: EnemyTemplate,
        val mechanicTitle: String,
        val mechanicDesc: String,
        val heritageReward: Int,
        val positionExpReward: Int,
        val goldReward: Int
    )

    val divineRealmBosses: List<DivineBossDef> = listOf(
        DivineBossDef(
            id = "divine_thunder_enforcer",
            tierRank = DivineRank.TIER_3_GOD,
            promoteTo = DivineRank.TIER_2_GOD,
            template = EnemyTemplate(
                id = "divine_thunder_enforcer",
                name = "雷霆执法神官",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.THUNDER,
                secondaryElement = ElementType.METAL,
                baseYears = 420_000,
                hpScale = 6.91f,
                atkScale = 2.06f,
                defScale = 1.35f,
                spdBase = 34,
                spriteKey = "human_spirit_knight",
                specialSkillName = "神罚紫雷锁",
                introQuote = "“越界登神者，先过神界巡查雷霆律法一关！”",
                fixedLevel = 100,
                divineBossMechanic = "THUNDER_OVERCHARGE"
            ),
            mechanicTitle = "三回合雷核过载",
            mechanicDesc = "每3回合引动神罚过载，附加感电冲击并强化神官爆发",
            heritageReward = 3_000,
            positionExpReward = 70,
            goldReward = 950
        ),
        DivineBossDef(
            id = "divine_icefire_twins",
            tierRank = DivineRank.TIER_3_GOD,
            promoteTo = DivineRank.TIER_2_GOD,
            template = EnemyTemplate(
                id = "divine_icefire_twins",
                name = "冰火双生神官",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.ICE,
                secondaryElement = ElementType.FIRE,
                baseYears = 520_000,
                hpScale = 8.00f,
                atkScale = 2.12f,
                defScale = 1.39f,
                spdBase = 35,
                spriteKey = "empress",
                specialSkillName = "双极神炎冻",
                introQuote = "“寒渊凝甲、烈阳焚魂，双生律法岂是凡魂可破！”",
                fixedLevel = 101,
                divineBossMechanic = "ICE_FIRE_PHASE"
            ),
            mechanicTitle = "冰甲火攻交替律",
            mechanicDesc = "偶数回合凝结玄冰护盾，奇数回合触发双极炎爆",
            heritageReward = 3_600,
            positionExpReward = 80,
            goldReward = 1_100
        ),
        DivineBossDef(
            id = "divine_poseidon_echo",
            tierRank = DivineRank.TIER_2_GOD,
            promoteTo = DivineRank.TIER_1_MAIN_GOD,
            template = EnemyTemplate(
                id = "divine_poseidon_echo",
                name = "沧溟主神·波塞冬神念",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.ICE,
                secondaryElement = ElementType.THUNDER,
                baseYears = 660_000,
                hpScale = 10.27f,
                atkScale = 2.18f,
                defScale = 1.43f,
                spdBase = 36,
                spriteKey = "whale",
                specialSkillName = "无定风波·十三戟",
                introQuote = "“吾乃沧溟海神之念，能挡三叉戟潮汐压境者方可位列主神！”",
                fixedLevel = 102,
                divineBossMechanic = "TIDAL_PRESSURE"
            ),
            mechanicTitle = "潮汐虹吸与深海壁垒",
            mechanicDesc = "神念压制吸取少量魂力，并在血量骤降时唤起潮汐神盾",
            heritageReward = 4_400,
            positionExpReward = 95,
            goldReward = 1_350
        ),
        DivineBossDef(
            id = "divine_seraph_echo",
            tierRank = DivineRank.TIER_2_GOD,
            promoteTo = DivineRank.TIER_1_MAIN_GOD,
            template = EnemyTemplate(
                id = "divine_seraph_echo",
                name = "圣域主神·六翼天使神念",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.LIGHT,
                secondaryElement = ElementType.FIRE,
                baseYears = 800_000,
                hpScale = 11.60f,
                atkScale = 2.24f,
                defScale = 1.47f,
                spdBase = 38,
                spriteKey = "story_qian_renxue",
                specialSkillName = "太阳神域·真火劫",
                introQuote = "“太阳真火之下，一切伪神虚妄都将化作灰烬！”",
                fixedLevel = 103,
                divineBossMechanic = "SOLAR_PURGE"
            ),
            mechanicTitle = "太阳净世与护体圣炎",
            mechanicDesc = "定期净化部分减益并反震炽烈圣炎",
            heritageReward = 5_000,
            positionExpReward = 105,
            goldReward = 1_550
        ),
        DivineBossDef(
            id = "divine_life_destruction",
            tierRank = DivineRank.TIER_1_MAIN_GOD,
            promoteTo = DivineRank.GOD_KING,
            template = EnemyTemplate(
                id = "divine_life_destruction",
                name = "生命与毁灭·双神王投影",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.GRASS,
                secondaryElement = ElementType.THUNDER,
                baseYears = 960_000,
                hpScale = 14.88f,
                atkScale = 2.30f,
                defScale = 1.50f,
                spdBase = 39,
                spriteKey = "human_slaughter_contra",
                specialSkillName = "生灭轮转紫雷破",
                introQuote = "“执掌神界生死两极——接得住这一轮生灭交替吗？”",
                fixedLevel = 105,
                divineBossMechanic = "LIFE_DESTRUCTION_CYCLE"
            ),
            mechanicTitle = "生灭双神王投影",
            mechanicDesc = "奇数回合生命回溯护体，偶数回合毁灭紫雷增伤",
            heritageReward = 6_000,
            positionExpReward = 120,
            goldReward = 1_850
        ),
        DivineBossDef(
            id = "divine_asura_sovereign",
            tierRank = DivineRank.TIER_1_MAIN_GOD,
            promoteTo = DivineRank.GOD_KING,
            template = EnemyTemplate(
                id = "divine_asura_sovereign",
                name = "执法神王·修罗剑尊真身",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.METAL,
                secondaryElement = ElementType.DARK,
                baseYears = 1_150_000,
                hpScale = 15.46f,
                atkScale = 2.36f,
                defScale = 1.54f,
                spdBase = 41,
                spriteKey = "story_bibi_dong",
                specialSkillName = "修罗审判血绝剑",
                introQuote = "“无剑不破，无盾不碎——这是修罗神王的执法一剑！”",
                fixedLevel = 106,
                divineBossMechanic = "ASURA_SHIELD_SUNDER"
            ),
            mechanicTitle = "修罗血剑破盾斩",
            mechanicDesc = "高破甲重斩额外削蚀我方护盾并附加杀气压制",
            heritageReward = 6_800,
            positionExpReward = 130,
            goldReward = 2_100
        ),
        DivineBossDef(
            id = "divine_dragon_god",
            tierRank = DivineRank.GOD_KING,
            promoteTo = DivineRank.SUPREME_GOD_KING,
            template = EnemyTemplate(
                id = "divine_dragon_god",
                name = "太古龙神·九彩龙魂",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.LIGHT,
                secondaryElement = ElementType.THUNDER,
                baseYears = 1_450_000,
                hpScale = 16.80f,
                atkScale = 2.44f,
                defScale = 1.58f,
                spdBase = 42,
                spriteKey = "dragon",
                specialSkillName = "九彩龙神创世息",
                introQuote = "“统御元素万灵之始祖龙魂在此——展示你神王格调！”",
                fixedLevel = 107,
                divineBossMechanic = "DRAGON_MULTIAURA"
            ),
            mechanicTitle = "九彩元素轮转龙息",
            mechanicDesc = "随回合轮转护体龙鳞与多段龙息吐息",
            heritageReward = 7_500,
            positionExpReward = 140,
            goldReward = 2_400
        ),
        DivineBossDef(
            id = "divine_genesis_tribulation",
            tierRank = DivineRank.GOD_KING,
            promoteTo = DivineRank.SUPREME_GOD_KING,
            template = EnemyTemplate(
                id = "divine_genesis_tribulation",
                name = "时空乱流·创世神劫",
                stageIndex = 6,
                isElite = true,
                isBoss = true,
                element = ElementType.DARK,
                secondaryElement = ElementType.LIGHT,
                baseYears = 1_850_000,
                hpScale = 17.66f,
                atkScale = 2.52f,
                defScale = 1.62f,
                spdBase = 44,
                spriteKey = "dragon",
                specialSkillName = "创世终焉时空裂",
                introQuote = "“跨越一切神阶的终极时空劫难——胜者方证至高创世神王！”",
                fixedLevel = 108,
                divineBossMechanic = "GENESIS_PHASE2"
            ),
            mechanicTitle = "半血二阶段·虚空圣盾劫",
            mechanicDesc = "生命低于50%时清散减益、凝结虚空神盾并蓄力释放终极创世劫",
            heritageReward = 8_000,
            positionExpReward = 160,
            goldReward = 2_800
        )
    )

    fun divineBossById(bossId: String): DivineBossDef? =
        divineRealmBosses.firstOrNull { it.id == bossId }

    private fun rivalSkill(
        id: String,
        name: String,
        desc: String,
        element: ElementType,
        mult: Float,
        effect: SkillEffectType,
        hitCount: Int = 1,
        statusChance: Float = 0f,
        shieldPct: Float = 0f,
        healPct: Float = 0f,
        armorPenPct: Float = 0f,
        baseName: String = name
    ) = SpiritSkill(
        id = id,
        name = name,
        description = desc,
        element = element,
        multiplier = mult,
        mpCost = 40,
        effectType = effect,
        hitCount = hitCount,
        statusChance = statusChance,
        shieldPct = shieldPct,
        healPct = healPct,
        armorPenPct = armorPenPct,
        baseName = baseName
    )

    // ======================== CANON STORY RIVALS (FIXED LEVELS & BESPOKE SKILL ROSTERS) ========================
    val storyRivals: List<EnemyTemplate> = listOf(
        EnemyTemplate(
            id = "rival_dai_mubai",
            name = "邪眸白虎 · 戴沐白",
            stageIndex = 0,
            isElite = true,
            isBoss = false,
            element = ElementType.METAL,
            secondaryElement = ElementType.LIGHT,
            baseYears = 2_200,
            hpScale = 1.38f,
            atkScale = 1.18f,
            defScale = 1.12f,
            spdBase = 19,
            spriteKey = "story_dai_mubai",
            specialSkillName = "白虎流星雨",
            introQuote = "“白虎附体！敢接我邪眸白虎三招吗？”",
            isSpiritMaster = true,
            martialSoulId = "spirit_eyes",
            presetRingYears = listOf(450, 900, 2_200),
            storyRivalId = "dai_mubai",
            fixedLevel = 37,
            presetSkills = listOf(
                rivalSkill("dai_1", "白虎护身障", "凝结白虎罡气护体抗衡", ElementType.LIGHT, 1.24f, SkillEffectType.SHIELD_SLAM, shieldPct = 0.16f),
                rivalSkill("dai_2", "白虎烈光波", "白虎吐息烈光贯破护甲", ElementType.METAL, 1.38f, SkillEffectType.ARMOR_SHRED, statusChance = 0.52f, armorPenPct = 0.25f),
                rivalSkill("dai_3", "白虎金刚变", "狂化虎躯霸道猛击", ElementType.LIGHT, 1.52f, SkillEffectType.DAMAGE, shieldPct = 0.12f, armorPenPct = 0.20f)
            )
        ),
        EnemyTemplate(
            id = "rival_tang_san",
            name = "千手修罗 · 唐三",
            stageIndex = 1,
            isElite = true,
            isBoss = false,
            element = ElementType.GRASS,
            secondaryElement = ElementType.POISON,
            baseYears = 10_500,
            hpScale = 1.44f,
            atkScale = 1.24f,
            defScale = 1.16f,
            spdBase = 23,
            spriteKey = "story_tang_san",
            specialSkillName = "蓝银囚笼",
            introQuote = "“以武会友，点到为止——蓝银草，缠绕！”",
            isSpiritMaster = true,
            martialSoulId = "blue_silver_grass",
            presetRingYears = listOf(420, 680, 2_100, 10_500),
            storyRivalId = "tang_san",
            fixedLevel = 43,
            presetSkills = listOf(
                rivalSkill("ts_1", "蓝银缠绕", "蓝银草藤蔓飞射缠绕", ElementType.GRASS, 1.24f, SkillEffectType.DRAIN_VAMP, statusChance = 0.36f, healPct = 0.14f),
                rivalSkill("ts_2", "寄生毒种", "暗布蓝银种子汲毒噬体", ElementType.POISON, 1.22f, SkillEffectType.POISON_BLAST, statusChance = 0.72f, healPct = 0.10f),
                rivalSkill("ts_3", "蛛网束缚", "青藤大网束缚敌势", ElementType.GRASS, 1.32f, SkillEffectType.DRAIN_VAMP, statusChance = 0.45f, healPct = 0.12f),
                rivalSkill("ts_4", "蓝银囚笼", "四环万年突刺封锁阵", ElementType.GRASS, 1.44f, SkillEffectType.SHIELD_SLAM, shieldPct = 0.15f, statusChance = 0.32f)
            )
        ),
        EnemyTemplate(
            id = "rival_hu_liena",
            name = "黄金一代 · 胡列娜",
            stageIndex = 2,
            isElite = true,
            isBoss = false,
            element = ElementType.DARK,
            secondaryElement = ElementType.FIRE,
            baseYears = 18_000,
            hpScale = 1.48f,
            atkScale = 1.28f,
            defScale = 1.14f,
            spdBase = 26,
            spriteKey = "story_hu_liena",
            specialSkillName = "妖魅狐火",
            introQuote = "“武魂殿黄金一代的骄傲，不容轻视！”",
            isSpiritMaster = true,
            martialSoulId = "spirit_eyes",
            presetRingYears = listOf(500, 950, 3_200, 7_500, 18_000),
            storyRivalId = "hu_liena",
            fixedLevel = 54,
            presetSkills = listOf(
                rivalSkill("hln_1", "狐魅", "粉雾扰乱敌方心神", ElementType.DARK, 1.24f, SkillEffectType.CURSE_SIPHON, statusChance = 0.45f),
                rivalSkill("hln_2", "惑心魔波", "精神脉冲削弱敌攻", ElementType.DARK, 1.32f, SkillEffectType.CURSE_SIPHON, statusChance = 0.55f, armorPenPct = 0.20f),
                rivalSkill("hln_3", "妖狐迷雾", "燃起妖狐赤炎灼烧", ElementType.FIRE, 1.38f, SkillEffectType.BURN_STRIKE, statusChance = 0.65f),
                rivalSkill("hln_4", "魅影突袭", "三段幽魅鬼步连斩", ElementType.DARK, 0.52f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.20f),
                rivalSkill("hln_5", "倾城妖魅", "全力魅惑震荡精神吸血", ElementType.DARK, 1.52f, SkillEffectType.DRAIN_VAMP, statusChance = 0.50f, healPct = 0.15f, armorPenPct = 0.26f)
            )
        ),
        EnemyTemplate(
            id = "rival_dugu_bo",
            name = "毒斗罗 · 独孤博",
            stageIndex = 3,
            isElite = true,
            isBoss = false,
            element = ElementType.POISON,
            secondaryElement = ElementType.GRASS,
            baseYears = 68_000,
            hpScale = 1.62f,
            atkScale = 1.38f,
            defScale = 1.24f,
            spdBase = 25,
            spriteKey = "story_dugu_bo",
            specialSkillName = "碧磷蛇皇毒",
            introQuote = "“小怪物，敢不敢接老夫九环碧磷蛇皇几招？”",
            isSpiritMaster = true,
            martialSoulId = "jade_phosphor_serpent",
            presetRingYears = listOf(600, 950, 2_400, 6_200, 14_000, 25_000, 38_000, 52_000, 68_000),
            storyRivalId = "dugu_bo",
            fixedLevel = 92,
            presetSkills = listOf(
                rivalSkill("dgb_1", "碧磷毒雾", "散布蚀骨绿毒", ElementType.POISON, 1.24f, SkillEffectType.POISON_BLAST, statusChance = 0.72f),
                rivalSkill("dgb_2", "蛇皇缠绕", "蛇尾盘绞汲取气血", ElementType.GRASS, 1.28f, SkillEffectType.DRAIN_VAMP, statusChance = 0.38f, healPct = 0.12f),
                rivalSkill("dgb_3", "碧磷紫毒", "剧毒侵蚀深层破防", ElementType.POISON, 1.36f, SkillEffectType.POISON_BLAST, statusChance = 0.76f, armorPenPct = 0.18f),
                rivalSkill("dgb_4", "毒牙穿刺", "二段淬毒獠牙突袭", ElementType.POISON, 0.72f, SkillEffectType.MULTI_HIT, hitCount = 2, armorPenPct = 0.22f, statusChance = 0.65f),
                rivalSkill("dgb_5", "碧磷红毒", "高温焚毒灼烧经脉", ElementType.POISON, 1.46f, SkillEffectType.BURN_STRIKE, statusChance = 0.74f),
                rivalSkill("dgb_6", "剧毒领域", "六环毒域熔甲蚀防", ElementType.POISON, 1.50f, SkillEffectType.ARMOR_SHRED, statusChance = 0.68f, armorPenPct = 0.28f),
                rivalSkill("dgb_7", "碧磷蛇皇真身", "第七魂环武魂真身化皇增幅", ElementType.POISON, 1.15f, SkillEffectType.MARTIAL_SOUL_AVATAR, shieldPct = 0.16f, armorPenPct = 0.15f, baseName = "武魂真身"),
                rivalSkill("dgb_8", "时光凝固", "蛇皇精神压迫凝滞敌躯", ElementType.GRASS, 1.56f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.45f, armorPenPct = 0.25f),
                rivalSkill("dgb_9", "碧磷神光", "第九魂技漫天毒光绝杀", ElementType.POISON, 1.64f, SkillEffectType.POISON_BLAST, statusChance = 0.78f, armorPenPct = 0.32f)
            )
        ),
        EnemyTemplate(
            id = "rival_qian_renxue",
            name = "天使圣女 · 千仞雪",
            stageIndex = 4,
            isElite = true,
            isBoss = false,
            element = ElementType.LIGHT,
            secondaryElement = ElementType.FIRE,
            baseYears = 105_000,
            hpScale = 1.70f,
            atkScale = 1.46f,
            defScale = 1.32f,
            spdBase = 29,
            spriteKey = "story_qian_renxue",
            specialSkillName = "天使降临",
            introQuote = "“六翼天使展开——凡人，接受圣光裁决吧！”",
            isSpiritMaster = true,
            martialSoulId = "six_winged_angel",
            presetRingYears = listOf(650, 980, 3_500, 8_200, 18_000, 35_000, 62_000, 105_000),
            storyRivalId = "qian_renxue",
            fixedLevel = 86,
            presetSkills = listOf(
                rivalSkill("qrx_1", "天使突击", "圣羽化光疾速强攻", ElementType.LIGHT, 1.30f, SkillEffectType.DAMAGE),
                rivalSkill("qrx_2", "圣剑裁决", "金色圣剑劈斩破甲", ElementType.LIGHT, 1.38f, SkillEffectType.ARMOR_SHRED, statusChance = 0.55f, armorPenPct = 0.25f),
                rivalSkill("qrx_3", "天使之盾", "圣洁光幕凝盾反压", ElementType.LIGHT, 1.32f, SkillEffectType.SHIELD_SLAM, shieldPct = 0.18f),
                rivalSkill("qrx_4", "圣光降临", "涤荡邪祟回元净体", ElementType.LIGHT, 1.44f, SkillEffectType.HOLY_PURIFY_STRIKE, shieldPct = 0.12f, healPct = 0.10f),
                rivalSkill("qrx_5", "神圣之剑", "三段太阳圣炎剑舞", ElementType.FIRE, 0.52f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.22f),
                rivalSkill("qrx_6", "天使咆哮", "神圣音浪震慑灵魂", ElementType.LIGHT, 1.52f, SkillEffectType.CURSE_SIPHON, statusChance = 0.60f, armorPenPct = 0.28f),
                rivalSkill("qrx_7", "六翼天使真身", "第七魂环六翼炽天使真身", ElementType.LIGHT, 1.15f, SkillEffectType.MARTIAL_SOUL_AVATAR, shieldPct = 0.18f, armorPenPct = 0.18f, baseName = "武魂真身"),
                rivalSkill("qrx_8", "天使圣耀", "十万年圣耀审判降世", ElementType.LIGHT, 1.62f, SkillEffectType.HOLY_PURIFY_STRIKE, shieldPct = 0.16f, healPct = 0.14f, armorPenPct = 0.30f)
            )
        ),
        EnemyTemplate(
            id = "rival_bibi_dong",
            name = "武魂殿教皇 · 比比东",
            stageIndex = 5,
            isElite = true,
            isBoss = false,
            element = ElementType.DARK,
            secondaryElement = ElementType.POISON,
            baseYears = 145_000,
            hpScale = 1.84f,
            atkScale = 1.54f,
            defScale = 1.40f,
            spdBase = 31,
            spriteKey = "story_bibi_dong",
            specialSkillName = "永恒之创",
            introQuote = "“九环齐亮，双红神环——让我看看你的神王之路！”",
            isSpiritMaster = true,
            martialSoulId = "spirit_eyes",
            presetRingYears = listOf(700, 990, 4_000, 9_500, 22_000, 42_000, 68_000, 110_000, 145_000),
            storyRivalId = "bibi_dong",
            fixedLevel = 99,
            presetSkills = listOf(
                rivalSkill("bbd_1", "死亡蛛网", "漆黑蛛网缚敌吸血", ElementType.DARK, 1.26f, SkillEffectType.DRAIN_VAMP, statusChance = 0.38f, healPct = 0.12f),
                rivalSkill("bbd_2", "吸血蛛刺", "毒刺穿透汲取生机", ElementType.POISON, 1.34f, SkillEffectType.DRAIN_VAMP, healPct = 0.16f, statusChance = 0.58f),
                rivalSkill("bbd_3", "荆棘蛛铠", "紫甲凝盾猛击重创", ElementType.DARK, 1.38f, SkillEffectType.SHIELD_SLAM, shieldPct = 0.18f),
                rivalSkill("bbd_4", "噬魂蛛丝", "剧毒魔丝蚀甲中毒", ElementType.POISON, 1.44f, SkillEffectType.POISON_BLAST, statusChance = 0.74f, armorPenPct = 0.22f),
                rivalSkill("bbd_5", "死亡魔镰", "暗影魔镰粉碎敌防", ElementType.DARK, 1.54f, SkillEffectType.ARMOR_SHRED, statusChance = 0.68f, armorPenPct = 0.34f),
                rivalSkill("bbd_6", "永恒之创", "罗刹神念破防诅咒", ElementType.DARK, 1.58f, SkillEffectType.CURSE_SIPHON, statusChance = 0.65f, armorPenPct = 0.32f),
                rivalSkill("bbd_7", "死亡蛛皇真身", "第七魂环死亡蛛皇真身降世", ElementType.DARK, 1.15f, SkillEffectType.MARTIAL_SOUL_AVATAR, shieldPct = 0.18f, armorPenPct = 0.18f, baseName = "武魂真身"),
                rivalSkill("bbd_8", "空间撕裂", "十万年蛛皇三段破界绝斩", ElementType.DARK, 0.56f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.30f),
                rivalSkill("bbd_9", "不死之身", "十万年噬魂蛛皇不死再生击", ElementType.POISON, 1.66f, SkillEffectType.HOLY_PURIFY_STRIKE, shieldPct = 0.18f, healPct = 0.16f, armorPenPct = 0.32f)
            )
        )
    )

    fun storyRivalById(rivalId: String): EnemyTemplate =
        storyRivals.firstOrNull { it.storyRivalId == rivalId || it.id == rivalId } ?: storyRivals.first()

    // ======================== BESPOKE EVENT ENEMY TEMPLATES (NO MORE BEAST REUSE!) ========================
    fun eventEnemyZaoWouki(stageIndex: Int): EnemyTemplate = EnemyTemplate(
        id = "event_zao_wouki",
        name = "不动明王 · 赵无极（分影）",
        stageIndex = stageIndex,
        isElite = true,
        isBoss = false,
        element = ElementType.EARTH,
        secondaryElement = ElementType.METAL,
        baseYears = (800 + stageIndex * 1_600).coerceAtMost(15_000),
        hpScale = 1.44f,
        atkScale = 1.20f,
        defScale = 1.26f,
        spdBase = 16,
        spriteKey = "human_zao_wouki",
        specialSkillName = "重力挤压",
        introQuote = "“小怪物，接住老夫大力金刚熊这一记重拳！”",
        isSpiritMaster = true,
        martialSoulId = "titan_ape",
        presetRingYears = listOf(500, 900, 2_400, 5_500, 12_000, 22_000, 36_000)
    )

    fun eventEnemyArenaChampion(stageIndex: Int): EnemyTemplate = EnemyTemplate(
        id = "event_arena_champion",
        name = "索托连胜擂主 · 狂炎魂宗",
        stageIndex = stageIndex,
        isElite = true,
        isBoss = false,
        element = ElementType.FIRE,
        secondaryElement = ElementType.METAL,
        baseYears = (1_400 + stageIndex * 2_200).coerceAtMost(25_000),
        hpScale = 1.40f,
        atkScale = 1.26f,
        defScale = 1.08f,
        spdBase = 22,
        spriteKey = "human_arena_champion",
        specialSkillName = "炽炎狂斩",
        introQuote = "“五连胜擂主在此！赢了我，双倍赏金归你！”",
        isSpiritMaster = true,
        martialSoulId = "evil_phoenix",
        presetRingYears = listOf(450, 880, 2_200, 6_500)
    )

    fun eventEnemySpiritKnight(stageIndex: Int): EnemyTemplate = EnemyTemplate(
        id = "event_spirit_knight",
        name = "武魂殿巡查 · 圣殿骑士长",
        stageIndex = stageIndex,
        isElite = true,
        isBoss = false,
        element = ElementType.LIGHT,
        secondaryElement = ElementType.METAL,
        baseYears = (8_500 + stageIndex * 7_000).coerceAtMost(55_000),
        hpScale = 1.50f,
        atkScale = 1.32f,
        defScale = 1.28f,
        spdBase = 23,
        spriteKey = "human_spirit_knight",
        specialSkillName = "圣枪裁决",
        introQuote = "“奉武魂殿长老院之令，即刻就擒！”",
        isSpiritMaster = true,
        martialSoulId = "six_winged_angel",
        presetRingYears = listOf(550, 950, 3_000, 8_500, 18_000)
    )

    fun eventEnemySlaughterContra(stageIndex: Int): EnemyTemplate = EnemyTemplate(
        id = "event_slaughter_contra",
        name = "地狱杀戮场 · 疯魔魂斗罗",
        stageIndex = stageIndex,
        isElite = true,
        isBoss = false,
        element = ElementType.DARK,
        secondaryElement = ElementType.METAL,
        baseYears = (45_000 + stageIndex * 14_000).coerceAtMost(95_000),
        hpScale = 1.64f,
        atkScale = 1.48f,
        defScale = 1.24f,
        spdBase = 27,
        spriteKey = "human_slaughter_contra",
        specialSkillName = "修罗血镰",
        introQuote = "“哈哈哈！九十九胜之后，便用你的头颅铺路！”",
        isSpiritMaster = true,
        martialSoulId = "clear_sky_hammer",
        presetRingYears = listOf(600, 980, 3_400, 8_800, 19_000, 34_000, 52_000, 74_000)
    )

    fun eventEnemyBanditRogue(stageIndex: Int, title: String = "劫道魂师悍匪"): EnemyTemplate {
        val ringCount = (2 + stageIndex).coerceIn(2, 6)
        val years = listOf(380, 780, 2_100, 6_500, 16_000, 32_000).take(ringCount)
        return EnemyTemplate(
            id = "event_bandit_$stageIndex",
            name = title,
            stageIndex = stageIndex,
            isElite = true,
            isBoss = false,
            element = ElementType.DARK,
            secondaryElement = ElementType.POISON,
            baseYears = years.last(),
            hpScale = 1.36f,
            atkScale = 1.24f,
            defScale = 1.06f,
            spdBase = 22 + stageIndex,
            spriteKey = "human_bandit_rogue",
            specialSkillName = "淬毒影袭",
            introQuote = "“留下金魂币和魂骨，饶你一条活路！”",
            isSpiritMaster = true,
            martialSoulId = "swift_swallow",
            presetRingYears = years
        )
    }

    fun eventEnemyAbyssBeast(stageIndex: Int): EnemyTemplate = EnemyTemplate(
        id = "event_abyss_beast",
        name = "沧溟暗潮魔鲨",
        stageIndex = stageIndex,
        isElite = true,
        isBoss = false,
        element = ElementType.ICE,
        secondaryElement = ElementType.DARK,
        baseYears = (65_000 + stageIndex * 24_000).coerceAtMost(220_000),
        hpScale = 1.66f,
        atkScale = 1.48f,
        defScale = 1.34f,
        spdBase = 27,
        spriteKey = "dragon",
        specialSkillName = "沧溟漩涡噬",
        introQuote = "暗流漩涡中翻起血色巨鳍，深海凶兽破浪扑来！"
    )

    fun generateSkillForElement(
        element: ElementType,
        years: Int,
        slotIndex: Int,
        isBonus: Boolean = false,
        excludeBaseNames: Set<String> = emptySet(),
        avoidEffectType: SkillEffectType? = null
    ): SpiritSkill = GameEventsAndSkills.generateUniqueSkillForElement(
        element = element,
        years = years,
        slotIndex = slotIndex,
        isBonus = isBonus,
        excludeBaseNames = excludeBaseNames,
        avoidEffectType = avoidEffectType
    )

    fun generateSpiritBone(
        stageIndex: Int,
        preferredElement: ElementType? = null,
        yearsBonusMult: Float = 1f
    ): SpiritBone {
        val slot = BoneSlot.entries.random()
        val elem = preferredElement ?: ElementType.entries.random()
        val baseYears = when (stageIndex) {
            0 -> Random.nextInt(400, 1200)
            1 -> Random.nextInt(1500, 5500)
            2 -> Random.nextInt(5500, 18000)
            3 -> Random.nextInt(18000, 55000)
            4 -> Random.nextInt(45000, 95000)
            5 -> Random.nextInt(80000, 160000)
            else -> Random.nextInt(120000, 340000)
        }
        val years = (baseYears * yearsBonusMult.coerceIn(1f, 1.5f)).toInt()
        val rawScale = years / 10000f
        // Dampened high-year curve (pow 0.82, max 12x) calibrated so endgame bones stay strong without 40x flat inflation
        val scale = if (rawScale <= 1.0f) {
            rawScale.coerceAtLeast(0.35f)
        } else {
            rawScale.toDouble().pow(0.82).toFloat().coerceAtMost(12f)
        }
        val pctScale = kotlin.math.sqrt(rawScale.coerceAtLeast(0.1f).toDouble()).toFloat()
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
            hpBonus = when (slot) {
                BoneSlot.TORSO -> (190f * scale).toInt().coerceAtLeast(85)
                BoneSlot.HEAD, BoneSlot.RIGHT_LEG -> (120f * scale).toInt().coerceAtLeast(42)
                else -> (115f * scale).toInt().coerceAtLeast(40)
            },
            atkBonus = when (slot) {
                BoneSlot.LEFT_ARM -> (40f * scale).toInt().coerceAtLeast(18)
                BoneSlot.RIGHT_ARM -> (26f * scale).toInt().coerceAtLeast(12)
                BoneSlot.HEAD -> (20f * scale).toInt().coerceAtLeast(10)
                else -> (14f * scale).toInt().coerceAtLeast(6)
            },
            defBonus = when (slot) {
                BoneSlot.TORSO -> (30f * scale).toInt().coerceAtLeast(16)
                BoneSlot.LEFT_LEG, BoneSlot.RIGHT_LEG -> (16f * scale).toInt().coerceAtLeast(8)
                else -> (12f * scale).toInt().coerceAtLeast(6)
            },
            spdBonus = if (slot == BoneSlot.LEFT_LEG) (6 + (pctScale * 6.5f).toInt()) else 0,
            critBonus = if (slot == BoneSlot.HEAD) (0.06f + pctScale * 0.044f).coerceAtMost(0.26f) else 0f,
            dodgeBonus = if (slot == BoneSlot.RIGHT_LEG) (0.06f + pctScale * 0.040f).coerceAtMost(0.24f) else 0f,
            skillDmgBonus = if (slot == BoneSlot.RIGHT_ARM) (0.12f + pctScale * 0.10f).coerceAtMost(0.55f) else 0f,
            enhanceLevel = 0,
            blessing = 0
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
        passiveDesc = "闪避+15%、全魂技伤害+16%；每击杀1只精英/Boss自动成长500年！"
    )

    /**
     * Dynamic 8-row 3-lane branching dungeon spire with chapter-themed names:
     * - Left lane: Hunting Grounds & Elites (high risk, targeted ring hunting)
     * - Center lane: Spirit Springs & Steady Beasts (fast leveling toward 10-lv breakthroughs)
     * - Right lane: Lore Events, Mystery Fog & Black Market
     */
    fun generateDungeonFloor(stageIndex: Int): List<DungeonNode> {
        val idx = stageIndex.coerceIn(0, dungeonStages.lastIndex)
        val stage = dungeonStages[idx]
        val springTitle = when (idx) {
            0 -> "诺丁拟态林"
            1 -> "学院修炼室"
            2 -> "星斗灵泉"
            3 -> "寒炙悟道泉"
            4 -> "杀气凝神池"
            5 -> "生命之湖畔"
            else -> "海神之光阶"
        }
        val huntTitle = when (idx) {
            0 -> "猎魂秘林"
            1 -> "斗魂猎场"
            2 -> "外围兽谷"
            3 -> "极北雪猎"
            4 -> "地狱血猎"
            5 -> "核心猎环域"
            else -> "深海猎皇潮"
        }

        // Clean 14-row (0..13) 3-Act Chapter Structure with max 2 nodes per row:
        // Left Lane (col 0): 血战猎环路 (Combats, Elites, Hunting Grounds -> fast EXP & rings)
        // Right Lane (col 2): 奇遇灵脉路 (Lore Events, Spirit Springs, Merchants, Campfires -> sustain & relics)
        // Key Milestones (Row 0, Row 5, Row 10, Row 12, Row 13): Single crisp convergence nodes!
        val r4Right = if (Random.nextFloat() < 0.55f) NodeType.EVENT else NodeType.MYSTERY_FOG
        val r7Right = if (Random.nextFloat() < 0.55f) NodeType.EVENT else NodeType.MYSTERY_FOG
        val r9Right = if (Random.nextFloat() < 0.65f) NodeType.MERCHANT else NodeType.EVENT

        return listOf(
            // === Act I: 前段历练蓄势 (Row 0..4) ===
            DungeonNode("r0_1", 0, 1, NodeType.NORMAL_BEAST, "外林初探", false, listOf("r1_0", "r1_2")),

            DungeonNode("r1_0", 1, 0, NodeType.NORMAL_BEAST, "血路·兽群巡哨", false, listOf("r2_0", "r2_2")),
            DungeonNode("r1_2", 1, 2, NodeType.SPIRIT_SPRING, "灵脉·$springTitle", false, listOf("r2_2")),

            DungeonNode("r2_0", 2, 0, NodeType.NORMAL_BEAST, "血路·凶兽前哨", false, listOf("r3_0")),
            DungeonNode("r2_2", 2, 2, NodeType.EVENT, "灵脉·古道奇遇", false, listOf("r3_0", "r3_2")),

            DungeonNode("r3_0", 3, 0, NodeType.ELITE_BEAST, "血路·精英兽穴", false, listOf("r4_0")),
            DungeonNode("r3_2", 3, 2, NodeType.MERCHANT, "灵脉·黑市行商", false, listOf("r4_2")),

            DungeonNode("r4_0", 4, 0, NodeType.NORMAL_BEAST, "血路·密林死斗", false, listOf("r5_1")),
            DungeonNode("r4_2", 4, 2, r4Right, if (r4Right == NodeType.EVENT) "灵脉·宗门秘闻" else "灵脉·暗影迷雾", false, listOf("r5_1")),

            // === Act II: 中盘破境枢纽与深林推进 (Row 5..9) ===
            DungeonNode("r5_1", 5, 1, NodeType.HUNTING_GROUND, "破境枢纽·$huntTitle", false, listOf("r6_0", "r6_2")),

            DungeonNode("r6_0", 6, 0, NodeType.NORMAL_BEAST, "血路·深林猛兽", false, listOf("r7_0")),
            DungeonNode("r6_2", 6, 2, NodeType.SPIRIT_SPRING, "灵脉·$springTitle", false, listOf("r7_0", "r7_2")),

            DungeonNode("r7_0", 7, 0, NodeType.ELITE_BEAST, "血路·霸主哨岗", false, listOf("r8_0")),
            DungeonNode("r7_2", 7, 2, r7Right, if (r7Right == NodeType.EVENT) "灵脉·秘境残迹" else "灵脉·未知迷阵", false, listOf("r8_2")),

            DungeonNode("r8_0", 8, 0, NodeType.NORMAL_BEAST, "血路·核心狩猎", false, listOf("r9_0", "r9_2")),
            DungeonNode("r8_2", 8, 2, NodeType.CAMPFIRE, "灵脉·中继篝火", false, listOf("r9_2")),

            DungeonNode("r9_0", 9, 0, NodeType.ELITE_BEAST, "血路·兽王亲卫", false, listOf("r10_1")),
            DungeonNode("r9_2", 9, 2, r9Right, if (r9Right == NodeType.MERCHANT) "灵脉·秘宝黑市" else "灵脉·绝世机缘", false, listOf("r10_1")),

            // === Act III: 终章破境冲刺与守关 Boss (Row 10..13) ===
            DungeonNode("r10_1", 10, 1, NodeType.HUNTING_GROUND, "决战前哨·$huntTitle", false, listOf("r11_0", "r11_2")),

            DungeonNode("r11_0", 11, 0, NodeType.ELITE_BEAST, "血路·最终试锋", false, listOf("r12_1")),
            DungeonNode("r11_2", 11, 2, NodeType.SPIRIT_SPRING, "灵脉·战前悟道", false, listOf("r12_1")),

            DungeonNode("r12_1", 12, 1, NodeType.CAMPFIRE, "决战营地", false, listOf("r13_1")),

            DungeonNode("r13_1", 13, 1, NodeType.BOSS, stage.bossName, false, emptyList())
        )
    }

    fun generateEventForStage(
        stageIndex: Int,
        player: PlayerState,
        forceSudden: Boolean = false
    ): DungeonEvent = GameEventsAndSkills.generateRandomEvent(stageIndex, player, forceSudden)

    fun generateMerchantStock(stageIndex: Int): List<MerchantItem> = listOf(
        MerchantItem("pot", "香肠大叔恢复香肠 x2", "战斗中立即回复40%生命与38%魂力（受难度影响）", 75 + stageIndex * 8, "POTION"),
        MerchantItem("herb_limit", "鲸胶淬体膏", "永久提升魂环安全吸收上限 +18%", 110 + stageIndex * 28, "HERB_LIMIT"),
        MerchantItem("bone_box", "神秘万年魂骨匣", "随机开出一件符合当前章节的高年份常规魂骨", 145 + stageIndex * 42, "BONE"),
        MerchantItem("polish", "锯齿魂环锻造石", "温养最低年限单环 +8%（单次上限+1,800年）", 175 + stageIndex * 55, "RING_POLISH")
    )
}
