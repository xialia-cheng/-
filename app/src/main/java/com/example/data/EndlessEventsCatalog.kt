package com.example.data

import com.example.engine.CombatEngine
import com.example.engine.EndlessAndGodhoodEngine
import com.example.model.*
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

data class EndlessEventResolution(
    val player: PlayerState,
    val endless: EndlessRunState,
    val outcomeText: String,
    val isNegative: Boolean = false,
    val soundType: String = "LEVEL_UP",
    val triggerCombatEnemy: CombatEnemy? = null,
    val triggerBonusGold: Int = 0,
    val openBlessingPicker: Boolean = false
)

/**
 * 32 Douluo Canon Interactive Events for Endless Abyss Mode across 6 themed pools (6+5+6+5+5+5 = 32),
 * seamlessly mixed with all mainline dungeon events.
 */
object EndlessEventsCatalog {

    val all32EndlessEvents: List<DungeonEvent> = listOf(
        // ==================== A. 冰火两仪眼与仙草奇遇（6个） ====================
        DungeonEvent(
            id = "endless_01_ice_fire_spring",
            title = "冰火两仪眼 · 泉眼淬体",
            description = "乳白寒泉与赤红炙泉如太极旋转交融。以神念引泉水洗礼，可瞬间锤炼体魄极境。",
            badge = "仙草 · 泉眼",
            tone = EventTone.FORTUNE,
            flavorQuote = "“水火无情，唯道心坚韧者方能沐泉淬体！”",
            options = listOf(
                DungeonEventOption("endless_01_yang", "跃入炽热阳泉", "损失 20% 当前生命，永久攻击 +12%"),
                DungeonEventOption("endless_01_yin", "跃入极寒阴泉", "损失 20% 当前生命，永久防御 +15%、护盾效率 +15%"),
                DungeonEventOption("endless_01_dual", "双泉齐下调和金身", "承受 35% 生命冲击，全属性小幅暴涨且大概率觉醒冰火调和", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "endless_02_twin_herbs",
            title = "八角玄冰草与烈火杏娇疏",
            description = "两株相生相克的绝世寒热仙品正在崖畔吐蕊，单服暴躁，同服方可成就冰火金身！",
            badge = "仙草 · 至宝",
            tone = EventTone.FORTUNE,
            flavorQuote = "“八角玄冰、烈火杏娇——千年难逢双生齐熟！”",
            options = listOf(
                DungeonEventOption("endless_02_single", "择一单服淬体", "安全提升攻击 +16 与生命上限 +40"),
                DungeonEventOption("endless_02_both", "同时吞服炼金身", "永久解锁【冰火双极】，吸环安全上限 +80% 并状态全满")
            )
        ),
        DungeonEvent(
            id = "endless_03_heartbreak_flower",
            title = "相思断肠红 · 认主护符",
            description = "花中之王【相思断肠红】静静绽放于白玉乌绝石上，唯有至情者方能令其主动归附。",
            badge = "仙品 · 神花",
            tone = EventTone.MYSTERY,
            flavorQuote = "“花落有意，愿护宿主抵御一次致命生死劫。”",
            options = listOf(
                DungeonEventOption("endless_03_bind", "献祭 10% 基础生命上限认主", "获得【致命免死 1 次并回春 65% 气血与 50% 魂力】护符！", isRisky = true),
                DungeonEventOption("endless_03_admire", "静观花灵吐纳离去", "安全回满魂力并获 +600 年底蕴")
            )
        ),
        DungeonEvent(
            id = "endless_04_three_herbs",
            title = "药圃遗珍 · 三大仙品三选一",
            description = "幽谷深处残留三株截然不同的绝世仙草，各自蕴含武魂蜕变的至强灵蕴。",
            badge = "仙草 · 三选一",
            tone = EventTone.FORTUNE,
            flavorQuote = "“绮罗、通天、仙兰……皆有改命之威！”",
            options = listOf(
                DungeonEventOption("endless_04_tulip", "服下【绮罗郁金香】", "赐福增幅：主动魂技伤害 +15%、攻击 +8%"),
                DungeonEventOption("endless_04_chrysanthemum", "服下【奇茸通天菊】", "赐福增幅：防御 +25% 且清除全部反噬"),
                DungeonEventOption("endless_04_orchid", "服下【八瓣仙兰】", "魂力上限 +20%、魂技耗蓝 -15% 并瞬时回满魂力")
            )
        ),
        DungeonEvent(
            id = "endless_05_autumn_dew",
            title = "望穿秋水露 · 天眼洞玄",
            description = "晨露汇聚的【望穿秋水露】晶莹如玉，服下后紫极魔瞳将直达芥子极境，洞悉深渊前路！",
            badge = "仙品 · 天眼",
            tone = EventTone.FORTUNE,
            flavorQuote = "“一眼望穿五层深渊，吉凶掉落尽在掌握。”",
            options = listOf(
                DungeonEventOption("endless_05_drink", "仰首服下望穿秋水露", "永久暴击率 +5%，并透视接下来 5 层深渊预告"),
                DungeonEventOption("endless_05_temper", "炼化露气淬炼双瞳", "永久攻击 +12、速度 +5 与底蕴 +500 年")
            )
        ),
        DungeonEvent(
            id = "endless_06_crystal_dragon",
            title = "水晶血龙参 · 护宝守卫战",
            description = "通体晶莹血红的九万年【水晶血龙参】散发磅礴龙息，一旁的护宝古兽正低吼警戒！",
            badge = "绝世 · 血参",
            tone = EventTone.MYSTERY,
            flavorQuote = "“血龙参乃淬环神物，一参胜十年苦修！”",
            options = listOf(
                DungeonEventOption("endless_06_buy", "支付 260 金魂币向散修买下", "状态全满，已有魂环年限精纯提升（最多2次）"),
                DungeonEventOption("endless_06_fight", "击退护宝古兽强行采摘", "击败守卫后所有魂环 +10,000 年（最多2次）并回满状态", isRisky = true)
            )
        ),

        // ==================== B. 杀戮之都与地狱路试炼（5个） ====================
        DungeonEvent(
            id = "endless_07_bloody_mary",
            title = "外城酒馆 · 血腥玛丽",
            description = "昏暗酒馆递来泛着浓烈血香的黄泉露——饮下它能在杀戮中愈战愈勇，却也会削弱护甲。",
            badge = "杀戮 · 外城",
            tone = EventTone.MYSTERY,
            flavorQuote = "“醉饮黄泉露，五层之内杀意无双。”",
            options = listOf(
                DungeonEventOption("endless_07_drink", "一饮而尽汲取杀意", "未来 5 层攻击 +25%、攻击吸血 10%，但防御 -20%", isRisky = true),
                DungeonEventOption("endless_07_leave", "冷眼推开转身离去", "顺手搜得 +95 金魂币与 1 根恢复香肠")
            )
        ),
        DungeonEvent(
            id = "endless_08_hell_hundred_wins",
            title = "地狱杀戮场 · 百连胜邀约",
            description = "斗场中央铁笼缓缓降下，连续三波堕落杀戮魂师列阵以待，胜者方可凝聚至强杀神领域！",
            badge = "杀戮 · 百胜",
            tone = EventTone.AMBUSH,
            flavorQuote = "“连斩三波堕落魂师，你便是新任杀神！”",
            options = listOf(
                DungeonEventOption("endless_08_arena", "连战 3 波堕落魂师", "全胜后觉醒【杀神领域】+12%全属性且压制敌方！", isRisky = true),
                DungeonEventOption("endless_08_decline", "保留实力冷观血战", "感悟杀意波动，永久攻击 +10、暴击率 +2%")
            )
        ),
        DungeonEvent(
            id = "endless_09_narrow_bridge",
            title = "地狱路 · 窄桥夹击",
            description = "沸腾岩浆翻滚的窄桥两端，烈阳蛇与嗜血蝠王同时封锁退路，凶险万分！",
            badge = "地狱路 · 险关",
            tone = EventTone.CALAMITY,
            flavorQuote = "“前有烈阳，后有蝠影——退无可退，唯有死战或隐遁。”",
            options = listOf(
                DungeonEventOption("endless_09_breakthrough", "正面血战强行突围", "击败强敌获双倍赏金与高阶战利品！", isRisky = true),
                DungeonEventOption("endless_09_stealth", "耗 100 金魂币掷烟雾弹隐匿绕行", "损失100金（或25%魂力）安全通过并获 +100 经验")
            )
        ),
        DungeonEvent(
            id = "endless_10_sun_serpent_core",
            title = "十首烈阳蛇内丹",
            description = "一颗滚烫耀眼的十首烈阳内丹正静静漂浮于岩浆池心，散发出极致的火毒霸气。",
            badge = "地狱路 · 内丹",
            tone = EventTone.FORTUNE,
            flavorQuote = "“内丹入体火毒暴涨，入器则成绝世兵刃。”",
            options = listOf(
                DungeonEventOption("endless_10_swallow", "直接炼化吞噬内丹", "永久攻击 +14、火毒暴击提升 +4% 并回满生命"),
                DungeonEventOption("endless_10_inlay", "镶嵌于当前魂导器", "魂导器重铸升级 +2 强化，全属性大幅提升！")
            )
        ),
        DungeonEvent(
            id = "endless_11_asura_shadow",
            title = "修罗神念残影 · 剑心献祭",
            description = "一缕来自上古修罗神的凛冽血剑投影悬于半空，愿以半环年限为引换取绝世神剑之力！",
            badge = "修罗 · 神念",
            tone = EventTone.MYSTERY,
            flavorQuote = "“舍环求剑，三层之内一剑破万法！”",
            options = listOf(
                DungeonEventOption("endless_11_sacrifice", "献祭 1 枚非红环 50% 年限", "未来 4 层暴伤 +50%、神力+35 且获得修罗剑意！", isRisky = true),
                DungeonEventOption("endless_11_kneel", "拜谢剑意感悟锋芒", "永久攻击 +12 并回复 40% 生命与魂力")
            )
        ),

        // ==================== C. 星斗大森林核心区与魂兽献祭（6个） ====================
        DungeonEvent(
            id = "endless_12_ditian_lake",
            title = "生命之湖 · 帝天威压",
            description = "八十万年黑龙王帝天现身生命之湖上空，金色龙瞳威严俯视，一步不慎便将万劫不复。",
            badge = "兽神 · 生命湖",
            tone = EventTone.MYSTERY,
            flavorQuote = "“能接吾三息龙威或奉上礼数，便算过关。”",
            options = listOf(
                DungeonEventOption("endless_12_tribute", "敬献 10% 金魂币退避", "平安避过兽神怒火并略增吸收上限 +6%"),
                DungeonEventOption("endless_12_water", "恳请取一掬生命之水疗伤", "生命魂力全满并清除一切反噬暗伤！"),
                DungeonEventOption("endless_12_duel", "向黑龙王帝天请战切磋！", "超高难度对决，胜后获专属【兽神赐福】！", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "endless_13_evil_tiger_arena",
            title = "暗魔邪神虎 · 生死竞技",
            description = "黑白邪气撕裂林空，暗魔邪神虎展开【返老还童】空间法则将你拖入生死决斗场！",
            badge = "凶兽 · 竞技",
            tone = EventTone.AMBUSH,
            flavorQuote = "“返老还童法则之下，唯有胜者能带走至邪魂骨！”",
            options = listOf(
                DungeonEventOption("endless_13_fight", "踏入生死竞技决战邪神虎", "胜出必掉高阶魂骨并获高额赏金！", isRisky = true),
                DungeonEventOption("endless_13_dodge", "燃 30% 魂力撕裂空间遁走", "耗损 30% 魂力安全逃出时空裂隙")
            )
        ),
        DungeonEvent(
            id = "endless_14_biji_blessing",
            title = "翡翠天鹅碧姬的庇护",
            description = "湖畔温婉优雅的翡翠天鹅碧姬正轻抚伤兽，愿为你降下持续数层的【生命礼赞】。",
            badge = "凶兽 · 碧姬",
            tone = EventTone.FORTUNE,
            flavorQuote = "“善良之心，自当得生命之湖祝福。”",
            options = listOf(
                DungeonEventOption("endless_14_bless", "布施 70 金魂币祈福护生", "未来 5 层战斗每回合自动回血 8%，并回满当前生命！"),
                DungeonEventOption("endless_14_rest", "静坐湖畔倾听生命律动", "回复 35% 生命与魂力并获 +400 年底蕴")
            )
        ),
        DungeonEvent(
            id = "endless_15_twin_kings",
            title = "森林双王的认可",
            description = "泰坦巨猿与天青牛蟒齐现雾海，念你曾敬畏森林法则，二位森林霸主联手降下重礼。",
            badge = "兽皇 · 馈赠",
            tone = EventTone.FORTUNE,
            flavorQuote = "“人类，这份来自核心区的厚礼你可收好了！”",
            options = listOf(
                DungeonEventOption("endless_15_bone", "受赠蕴含魂力的极品兽骨", "随机提升已有魂骨年限（或熔炼高阶新骨）+ 攻击/防御提升"),
                DungeonEventOption("endless_15_gravity", "感悟泰坦重力与天青迟钝法则", "永久防御 +16、生命上限 +55 与底蕴 +1,000 年")
            )
        ),
        DungeonEvent(
            id = "endless_16_whale_thunder",
            title = "深海魔鲸王的雷劫残响",
            description = "苍穹乌云垂压如铅，百万年深海魔鲸王引动的三道紫霄天雷正朝深渊余脉轰落！",
            badge = "海皇 · 雷劫",
            tone = EventTone.CALAMITY,
            flavorQuote = "“熬过三道百万年天雷余波，便可脱胎换骨！”",
            options = listOf(
                DungeonEventOption("endless_16_endure", "运转魂力硬抗三道天雷", "损血 22%，魂力上限 +120、暴击率 +5% 与底蕴 +1,200年", isRisky = true),
                DungeonEventOption("endless_16_ground", "引雷入地避其锋芒", "损失 25% 魂力安全渡劫并获少量经验")
            )
        ),
        DungeonEvent(
            id = "endless_17_skydream_iceworm",
            title = "百万年天梦冰蚕 · 造神契机",
            description = "胖乎乎却散发璀璨金辉的天梦冰蚕自冻土钻出：“哥等你万年啦，要不要来份智慧百万年馈赠？”",
            badge = "百万年 · 造神",
            tone = EventTone.FORTUNE,
            flavorQuote = "“哥可是百万年魂兽！跟哥混，保你震古烁今！”",
            options = listOf(
                DungeonEventOption("endless_17_sublimate", "承接天梦智慧精神献祭", "神识+35、暴击+4%；若已有十万年魂环有 45% 几率升华为百万年金环！", isRisky = true),
                DungeonEventOption("endless_17_spirit", "汲取天梦浩瀚精神魂力", "魂力上限 +220 并回满全状态，底蕴 +2,200 年")
            )
        ),

        // ==================== D. 海神岛与武魂殿神考秘境（5个） ====================
        DungeonEvent(
            id = "endless_18_seagod_stairs",
            title = "海神之光 · 登阶试炼",
            description = "九天海神圣光化作无形梯阶，每一次踏上高阶都能令全属性暴涨，但超限亦可能震伤经脉。",
            badge = "海神岛 · 阶梯",
            tone = EventTone.MYSTERY,
            flavorQuote = "“每多登三阶，浑身属性更上一层楼！”",
            options = listOf(
                DungeonEventOption("endless_18_push", "冒险全力冲刺高阶", "70% 斩获全属性赐福，30% 威压反噬损血 28%", isRisky = true),
                DungeonEventOption("endless_18_steady", "止步适度阶层稳妥炼化", "稳定获得防御 +12、魂力上限 +80 并清除反噬")
            )
        ),
        DungeonEvent(
            id = "endless_19_trident_pull",
            title = "海神三叉戟 · 十万八千斤拔戟",
            description = "黄金三叉戟虚影重重插在神殿基座，凡能凭力量或浩瀚魂力撼动它者，将承接【黄金十三戟】神意！",
            badge = "超神器 · 拔戟",
            tone = EventTone.MYSTERY,
            flavorQuote = "“重若山岳，却亦认重情重义与至强之力！”",
            options = listOf(
                DungeonEventOption("endless_19_pull", "倾力拔起黄金三叉戟", "攻>=160 必成解锁【黄金十三戟】技能伤害+15%，否则耗半数魂力", isRisky = true),
                DungeonEventOption("endless_19_worship", "于戟前冥想潮汐律动", "魂力上限 +100、神力 +25 并回满状态")
            )
        ),
        DungeonEvent(
            id = "endless_20_xiaobai_escort",
            title = "魔魂大白鲨 · 小白护送",
            description = "十万年魔魂大白鲨小白被邪恶海魂兽围堵！若能在限时回合内杀退敌群，小白将随行助战！",
            badge = "十万年 · 小白",
            tone = EventTone.AMBUSH,
            flavorQuote = "“帮本姑娘清掉那帮杂碎，我罩你走三层深渊！”",
            options = listOf(
                DungeonEventOption("endless_20_escort", "6 回合内火速击溃海魂兽", "胜利后获小白助战 5 层（每回合追加海浪追击）+ 180金！", isRisky = true),
                DungeonEventOption("endless_20_cheer", "扔出烟雾牵制掩护撤离", "稳妥获得 +120 金魂币与 1 根恢复香肠")
            )
        ),
        DungeonEvent(
            id = "endless_21_qian_renxue_trial",
            title = "千仞雪 · 天使圣殿的审判",
            description = "炽盛六翼天使圣火笼罩殿宇，千仞雪冷眸审视你体内的魂力属性：顺圣则净，携邪则战！",
            badge = "天使 · 审判",
            tone = EventTone.MYSTERY,
            flavorQuote = "“光明审判之下，一切阴霾皆无可遁形！”",
            options = listOf(
                DungeonEventOption("endless_21_judge", "接受天使圣火洗礼或迎战", "含光/火属性魂环可净化 1 层深渊词缀并升级魂导器；否则触发天使试炼战！", isRisky = true),
                DungeonEventOption("endless_21_offer", "供奉 110 金魂币祈祷", "回复 50% 生命并消除所有反噬")
            )
        ),
        DungeonEvent(
            id = "endless_22_bibidong_pact",
            title = "比比东 · 罗刹秘境的交易",
            description = "紫金蛛皇神念飘荡在暗室之中，只要你敢付出少许寿元气血，便可引罗刹剧毒与穿甲之力倍增！",
            badge = "罗刹 · 密约",
            tone = EventTone.MYSTERY,
            flavorQuote = "“想要摧枯拉朽的力量，总需要一点小小的代价。”",
            options = listOf(
                DungeonEventOption("endless_22_pact", "签下罗刹神契", "最大生命 -15%，穿甲+15% 且持续中毒伤害 +50%", isRisky = true),
                DungeonEventOption("endless_22_refuse", "斩断魅惑拒签契约", "神识+15，回复 30% 生命并获 1 枚唐门暗器")
            )
        ),

        // ==================== E. 魂导器、工匠与黑市奇遇（5个） ====================
        DungeonEvent(
            id = "endless_23_mingde_hall",
            title = "日月帝国 · 明德堂遗迹",
            description = "封存着日月帝国巅峰科技的古老藏宝室显现，案台陈列着保底史诗阶以上的定装魂导器图纸。",
            badge = "魂导器 · 明德",
            tone = EventTone.FORTUNE,
            flavorQuote = "“八级九级魂导器之威，丝毫不逊封号一击！”",
            options = listOf(
                DungeonEventOption("endless_23_craft", "消耗 140 金魂币现场打造", "必得【史诗及以上】高品质魂导器直接装备！"),
                DungeonEventOption("endless_23_salvage", "拆解残余魂导核心材料", "获 +140 金魂币与 1 枚绝世暗器")
            )
        ),
        DungeonEvent(
            id = "endless_24_lougao_reforge",
            title = "神匠楼高 · 魂导器重铸",
            description = "神匠虚影抡起锻锤盯着你身上的魂导装备：“好铁还需千锤洗，交给我为你重铸品阶吧！”",
            badge = "神匠 · 重铸",
            tone = EventTone.FORTUNE,
            flavorQuote = "“千锤百炼出神品，一敲惊破万重山！”",
            options = listOf(
                DungeonEventOption("endless_24_reforge", "请神匠免费重铸魂导器", "已有魂导器品质晋升 / 强化+2（若未装备则获史诗魂导器）"),
                DungeonEventOption("endless_24_temper", "请教神匠淬体炼筋之法", "永久攻击 +12、防御 +12")
            )
        ),
        DungeonEvent(
            id = "endless_25_qibao_caravan",
            title = "七宝琉璃宗 · 深渊补给队",
            description = "即便在深渊险境中，七宝琉璃宗仍打通了秘银商道，还带来了珍稀的【九宝增幅卷轴】。",
            badge = "七宝 · 增幅",
            tone = EventTone.FORTUNE,
            flavorQuote = "“九宝有名，全属性三成增幅，助君畅通无阻！”",
            options = listOf(
                DungeonEventOption("endless_25_scroll", "花 130 金魂币购【九宝增幅卷轴】", "接下来 3 层全属性 +30% 且获得 2 根香肠！"),
                DungeonEventOption("endless_25_supply", "免费领取宗门备战补给", "获 2 根恢复香肠与 85 金魂币")
            )
        ),
        DungeonEvent(
            id = "endless_26_silver_vein",
            title = "庚辛城 · 深海沉银矿脉",
            description = "闪耀湛蓝冷光的深海沉银矿脉裸露在岩壁中，深处似乎隐约盘踞着护矿的嗜铁魂兽。",
            badge = "矿脉 · 沉银",
            tone = EventTone.MYSTERY,
            flavorQuote = "“浅采稳赚，深掘则可获沉银重宝或惊醒矿兽。”",
            options = listOf(
                DungeonEventOption("endless_26_shallow", "浅层平稳开采", "安全收获 +145 金魂币"),
                DungeonEventOption("endless_26_deep", "深入矿芯挖掘沉银母矿", "65% 爆 320 金魂币+锻造券，35% 惊醒守矿精英战！", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "endless_27_tang_sect_workshop",
            title = "唐门暗器坊 · 佛怒唐莲",
            description = "秘密据点案台上摆着冷冽生寒的唐门绝世机括暗器，能在关键 Boss 战一举炸碎厚重护盾！",
            badge = "唐门 · 绝世暗器",
            tone = EventTone.FORTUNE,
            flavorQuote = "“机括扣动，神王之下亦避无可避！”",
            options = listOf(
                DungeonEventOption("endless_27_buy", "花 110 金魂币购入 2 枚绝世暗器", "战斗中可一键无视防御并破盾高伤（绝世暗器 +2）"),
                DungeonEventOption("endless_27_learn", "习练暗器手法", "获赠 1 枚暗器且永久暴击率 +3%")
            )
        ),

        // ==================== F. 神界传说与高阶神战事件（5个） ====================
        DungeonEvent(
            id = "endless_28_love_god_valley",
            title = "乾坤问情谷 · 爱神考验",
            description = "玫瑰神光化作心魔镜阵拷问本心：唯有情比金坚或焚燃神魂者，方能不受深渊负面法则侵蚀。",
            badge = "神界 · 问情",
            tone = EventTone.MYSTERY,
            flavorQuote = "“问世间情为何物，直教生死相许。”",
            options = listOf(
                DungeonEventOption("endless_28_heart", "坚守本心通透无垢", "免疫接下来 3 层的所有深渊负面词缀并回复 30% 生命"),
                DungeonEventOption("endless_28_burn", "燃烧潜能以情入剑", "本轮深渊法则攻击 +18%，防御 -10%", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "endless_29_golden_ancient_tree",
            title = "黄金古树 · 海神阁先祖注视",
            description = "万丈黄金古树虚影穿透位面降临！醇厚无比的生命树辉抚平你征战深渊留下的一切创伤。",
            badge = "神迹 · 黄金树",
            tone = EventTone.FORTUNE,
            flavorQuote = "“海神阁先祖注视着你——放手向前吧。”",
            options = listOf(
                DungeonEventOption("endless_29_bathe", "沐浴黄金古树生命辉光", "HP/MP 全满、清除所有反噬并充能 +35 神力！"),
                DungeonEventOption("endless_29_seed", "珍藏黄金树叶碎片", "生命上限永久 +65、防御 +14")
            )
        ),
        DungeonEvent(
            id = "endless_30_spacetime_rift",
            title = "神界委员会 · 时空乱流",
            description = "银白时空漩涡在深渊夹缝中呼啸流转：既能助你跳过险滩直抵高层，亦可借神谕赐福重塑战力！",
            badge = "神界 · 时空",
            tone = EventTone.MYSTERY,
            flavorQuote = "“时空之主掌轮回，一念千里越重关。”",
            options = listOf(
                DungeonEventOption("endless_30_leap", "乘时空加速跃进 2 层", "跳过2层小怪直达更高层并获双倍战利品（+280金+经验）"),
                DungeonEventOption("endless_30_bless", "时空回溯祈求神界赐福", "立即开启一次【三选一深渊赐福】并回满魂力！")
            )
        ),
        DungeonEvent(
            id = "endless_31_destruction_vs_life",
            title = "毁灭与生命之神的博弈",
            description = "神界执法者毁灭之神与生命女神同时降下双生神谕，静候你的战略抉择。",
            badge = "神王 · 双神谕",
            tone = EventTone.MYSTERY,
            flavorQuote = "“极致破灭，抑或生生不息？神界之衡由你决定。”",
            options = listOf(
                DungeonEventOption("endless_31_destruction", "接纳【毁灭神谕】", "输出 +25% 伤害，但受击伤害 +15%", isRisky = true),
                DungeonEventOption("endless_31_life", "接纳【生命神谕】", "生命上限 +20%、治疗与护盾效率 +40%")
            )
        ),
        DungeonEvent(
            id = "endless_32_dragon_god_core",
            title = "龙神残骸 · 金银龙王核",
            description = "传说中至高龙神崩解后残存的微量金银双生龙核在此现世，散发出令万神俯首的无上威压！",
            badge = "至高 · 龙神核",
            tone = EventTone.FORTUNE,
            flavorQuote = "“金龙狂力、银龙元素——一缕龙神残魂便足以证神！”",
            options = listOf(
                DungeonEventOption("endless_32_absorb", "吸收龙神残魂", "神力瞬间充满 100/100、全属性 +10% 并获海量神位经验 & 神识+20！"),
                DungeonEventOption("endless_32_temper", "引金银龙气锻打武器与魂骨", "魂导器直接升华+2、所有魂环底蕴 +2,500 年")
            )
        )
    )

    fun pickEndlessEvent(
        floor: Int,
        player: PlayerState,
        endless: EndlessRunState
    ): DungeonEvent {
        val unseenEndless = all32EndlessEvents.filter { it.id !in endless.seenEndlessEventIds }
        return if (unseenEndless.isNotEmpty()) unseenEndless.random() else all32EndlessEvents.random()
    }

    fun resolveEndlessOption(
        optionId: String,
        player0: PlayerState,
        endless0: EndlessRunState,
        talents: ReincarnationTalents
    ): EndlessEventResolution? {
        if (!optionId.startsWith("endless_")) return null
        var p = player0
        var e = endless0
        val stats = CombatEngine.computeDerivedStats(p, talents, endless = e)

        fun dmgPct(pct: Float): Int {
            val loss = (p.hp * pct).roundToInt().coerceAtLeast(10)
            p = p.copy(hp = (p.hp - loss).coerceAtLeast(1))
            return loss
        }

        fun drainMpPct(pct: Float): Int {
            val loss = (p.mp * pct).roundToInt().coerceAtLeast(10)
            p = p.copy(mp = (p.mp - loss).coerceAtLeast(0))
            return loss
        }

        fun healFull(): PlayerState {
            val d = CombatEngine.computeDerivedStats(p, talents, endless = e)
            return p.copy(hp = d.maxHp, mp = d.maxMp)
        }

        fun bumpAllRingsYears(flatAdd: Int): PlayerState {
            val activeSoul = GameData.soulById(p.activeSoulId)
            val used = mutableSetOf<String>()
            val baseList = if (p.usingTwinSoul && p.twinSoulId != null) p.twinRings else p.rings
            val list = baseList.map { r ->
                if (r.isGodRing) return@map r
                val ny = (r.years + flatAdd).coerceAtMost(1_500_000)
                val refreshedSkill = if (r.slotIndex == 6) {
                    GameEventsAndSkills.createMartialSoulAvatarSkill(activeSoul.element, ny, activeSoul.name)
                } else {
                    GameEventsAndSkills.refreshSkillForRingYears(r.skill, ny, r.slotIndex, false)
                }
                used += refreshedSkill.baseName
                val refreshedBonus = r.bonusSkill?.let { GameEventsAndSkills.refreshSkillForRingYears(it, ny, r.slotIndex, true) }
                refreshedBonus?.let { used += it.baseName }
                GameEventsAndSkills.ensureDualSkillForRing(
                    ring = r.copy(years = ny, skill = refreshedSkill, bonusSkill = refreshedBonus),
                    excludeBaseNames = p.ownedSkillBaseNames + used,
                    activeSoulElement = activeSoul.element,
                    activeSoulName = activeSoul.name
                ).also { upgraded ->
                    upgraded.bonusSkill?.let { used += it.baseName }
                }
            }
            return if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = list) else p.copy(rings = list)
        }

        fun grantEventExp(curPlayer: PlayerState, rawExp: Int): PlayerState {
            var cur = curPlayer.copy(exp = curPlayer.exp + rawExp.coerceAtLeast(0))
            while (cur.exp >= cur.expToNextLevel && cur.level < 100 && !cur.isLevelLocked) {
                val nextLv = cur.level + 1
                val hpGain = 22 + cur.innatePower * 2
                val atkGain = 3 + (if (nextLv % 2 == 0) 1 else 0)
                val defGain = 2 + (if (nextLv % 3 == 0) 1 else 0)
                cur = cur.copy(
                    level = nextLv,
                    exp = cur.exp - cur.expToNextLevel,
                    maxHp = cur.maxHp + hpGain,
                    hp = cur.hp + hpGain,
                    maxMp = cur.maxMp + 10,
                    mp = cur.mp + 10,
                    baseAtk = cur.baseAtk + atkGain,
                    baseDef = cur.baseDef + defGain,
                    baseSpd = cur.baseSpd + (if (nextLv % 4 == 0) 1 else 0)
                )
            }
            if (cur.level >= 100 && cur.exp > 0) {
                cur = cur.copy(heritageYears = cur.heritageYears + (cur.exp / 35).coerceAtLeast(5), exp = 0)
            } else if (cur.isLevelLocked && cur.exp > cur.expToNextLevel) {
                cur = cur.copy(exp = cur.expToNextLevel)
            }
            return cur
        }

        val outcome: String
        var isNeg = false
        var sound = "LEVEL_UP"
        var combatEnemy: CombatEnemy? = null
        var bonusGold = 0
        var openBlessing = false

        when (optionId) {
            "endless_01_yang" -> {
                val loss = dmgPct(0.20f)
                e = e.copy(godRuleAtkBonus = e.godRuleAtkBonus + 0.12f)
                outcome = "炽热阳泉焚筋洗脉（损血 $loss）！永久输出攻击 +12%！"
                sound = "FORGE"
            }
            "endless_01_yin" -> {
                val loss = dmgPct(0.20f)
                e = e.copy(
                    godRuleDefBonus = e.godRuleDefBonus + 0.15f,
                    godRuleHealShieldBonus = e.godRuleHealShieldBonus + 0.15f
                )
                outcome = "极寒阴泉彻骨凝霜（损血 $loss）！永久防御 +15%、护盾效率 +15%！"
                sound = "FORGE"
            }
            "endless_01_dual" -> {
                val loss = dmgPct(0.35f)
                val harmonized = p.iceFireHarmonized || Random.nextFloat() < 0.65f
                p = p.copy(iceFireHarmonized = harmonized)
                e = e.copy(godRuleAtkBonus = e.godRuleAtkBonus + 0.10f, godRuleDefBonus = e.godRuleDefBonus + 0.10f)
                outcome = "冰火双泉交融冲击（损血 $loss）！攻防永久+10%" +
                    if (harmonized) "，并彻底觉醒【冰火双极】真伤共鸣！" else "！"
                sound = "FORGE"
            }
            "endless_02_single" -> {
                p = p.copy(baseAtk = p.baseAtk + 16, maxHp = p.maxHp + 40)
                outcome = "择一仙草单服淬体，永久攻击 +16、生命上限 +40！"
            }
            "endless_02_both" -> {
                p = p.copy(
                    iceFireHarmonized = true,
                    absorbLimitBonusPct = p.absorbLimitBonusPct + 0.80f,
                    backlashPenaltyPct = 0f
                )
                p = healFull()
                outcome = "冰火双草同服铸就金身！解锁【冰火双极】，吸环安全上限暴增并状态全满！"
                sound = "HEAL"
            }
            "endless_03_bind" -> {
                val nextBaseMax = (p.maxHp * 0.90f).roundToInt().coerceAtLeast(60)
                val tempP = p.copy(maxHp = nextBaseMax)
                val nextDerivedMax = CombatEngine.computeDerivedStats(tempP, talents, endless = e).maxHp
                val cut = (stats.maxHp - nextDerivedMax).coerceAtLeast(15)
                p = tempP.copy(hp = p.hp.coerceAtMost(nextDerivedMax))
                e = e.copy(reviveTalismanActive = true)
                outcome = "以一成精血（-$cut 上限）供养【相思断肠红】，获得绝世【致命免死回满】护符！"
                sound = "FORGE"
            }
            "endless_03_admire" -> {
                p = p.copy(mp = stats.maxMp, heritageYears = p.heritageYears + 600)
                outcome = "静观花中神品吐纳，魂力回满并凝炼 +600 年底蕴。"
                sound = "HEAL"
            }
            "endless_04_tulip" -> {
                val b = AbyssBlessing("herb_tulip_endless", "绮罗郁金加护", "主动魂技伤害+15%，攻击+8%", atkPct = 0.08f, skillDmgPct = 0.15f)
                e = e.copy(blessings = e.blessings + b)
                outcome = "服下【绮罗郁金香】！永久主动魂技伤害 +15%、攻击 +8%！"
            }
            "endless_04_chrysanthemum" -> {
                val b = AbyssBlessing("herb_chrys_endless", "奇茸通天加护", "防御+25%，护体如岳", defPct = 0.25f)
                p = p.copy(backlashPenaltyPct = 0f)
                e = e.copy(blessings = e.blessings + b)
                outcome = "服下【奇茸通天菊】！永久防御 +25% 且反噬伤尽除！"
            }
            "endless_04_orchid" -> {
                val b = AbyssBlessing("herb_orchid_endless", "八瓣仙兰润脉", "魂技耗蓝 -15%，防御 +8%", defPct = 0.08f, mpCostReducePct = 0.15f)
                p = p.copy(maxMp = (p.maxMp * 1.20f).roundToInt())
                e = e.copy(blessings = e.blessings + b)
                p = p.copy(mp = CombatEngine.computeDerivedStats(p, talents, endless = e).maxMp)
                outcome = "服下【八瓣仙兰】！魂力上限 +20%、魂技耗蓝 -15% 且瞬时回满魂力！"
                sound = "HEAL"
            }
            "endless_05_drink" -> {
                p = p.copy(baseCrit = (p.baseCrit + 0.05f).coerceAtMost(0.85f))
                e = e.copy(foresightFloorsLeft = e.foresightFloorsLeft + 5)
                outcome = "服下【望穿秋水露】！永久暴击率 +5%，天眼开启可透视未来 5 层挑战与奖励！"
            }
            "endless_05_temper" -> {
                p = p.copy(baseAtk = p.baseAtk + 12, baseSpd = p.baseSpd + 5, heritageYears = p.heritageYears + 500)
                outcome = "炼化灵露淬炼双瞳，攻击 +12、速度 +5、底蕴 +500 年。"
            }
            "endless_06_buy" -> {
                if (p.gold < 260) {
                    outcome = "金魂币不足 260，散修收起血龙参扬长而去。"
                    isNeg = true
                    sound = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 260)
                    if (e.crystalDragonUsedCount < 2 && p.activeRings.isNotEmpty()) {
                        p = bumpAllRingsYears(5_000)
                        e = e.copy(crystalDragonUsedCount = e.crystalDragonUsedCount + 1)
                        outcome = "购入服下【水晶血龙参】！全魂环 +5,000 年且生命魂力重回巅峰！"
                    } else {
                        p = p.copy(heritageYears = p.heritageYears + 2_200)
                        outcome = "服下血龙参恢复全状态并凝结 +2,200 年魂环底蕴！"
                    }
                    p = healFull()
                    sound = "FORGE"
                }
            }
            "endless_06_fight" -> {
                val guardTpl = GameData.enemyTemplates.filter { !it.isBoss && it.isElite }.random()
                combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
                    floor = e.currentFloor,
                    player = p,
                    endless = e,
                    customTemplate = guardTpl.copy(name = "血龙护宝古兽 · ${guardTpl.name}"),
                    onVictoryTag = "crystal_guard"
                )
                outcome = if (e.crystalDragonUsedCount < 2 && p.activeRings.isNotEmpty()) {
                    "强行采摘惊醒护宝古兽！胜后所有魂环 +10,000 年！"
                } else {
                    "强行采摘惊醒护宝古兽！胜后将获残余龙气 +2,200 年底蕴！"
                }
            }
            "endless_07_drink" -> {
                e = e.copy(bloodyMaryFloors = 5)
                outcome = "饮下杀戮之都【血腥玛丽】！未来 5 层攻击 +25%、防御 -20%，越战越狂！"
                isNeg = true
                sound = "NEGATIVE"
            }
            "endless_07_leave" -> {
                p = p.copy(gold = p.gold + 95, potions = p.potions + 1)
                outcome = "冷眼离开外城酒馆，顺手拾得 +95 金魂币与 1 根恢复香肠。"
                sound = "COIN"
            }
            "endless_08_arena" -> {
                e = e.copy(pendingWaveCount = 2) // Current wave + 2 remaining = 3 waves total!
                val contra = GameData.eventEnemySlaughterContra(((e.currentFloor - 1) / 4).coerceIn(0, 6))
                combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
                    floor = e.currentFloor,
                    player = p,
                    endless = e,
                    customTemplate = contra.copy(name = "杀戮场第一波 · 疯魔魂师"),
                    onVictoryTag = "hell_arena_wave"
                )
                outcome = "踏入地狱杀戮场！3 波连战开始！"
            }
            "endless_08_decline" -> {
                p = p.copy(baseAtk = p.baseAtk + 10, baseCrit = (p.baseCrit + 0.02f).coerceAtMost(0.85f))
                outcome = "在观战台领悟杀伐招式，永久攻击 +10、暴击率 +2%。"
            }
            "endless_09_breakthrough" -> {
                val serTpl = GameData.enemyTemplates.first { it.id == "sun_serpent_boss" }.copy(isBoss = false, isElite = true)
                combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(e.currentFloor, p, e, customTemplate = serTpl)
                bonusGold = 180 + e.currentFloor * 12
                outcome = "正面对决地狱路双凶！"
            }
            "endless_09_stealth" -> {
                if (p.gold >= 100) {
                    p = grantEventExp(p.copy(gold = p.gold - 100), 100)
                    outcome = "掷出 100 金魂币烟雾弹巧妙绕过窄桥夹击，获得 +100 经验。"
                } else {
                    val mpLoss = drainMpPct(0.25f)
                    outcome = "金币不足，耗散 $mpLoss 魂力化作隐身雾气有惊无险绕出窄桥。"
                }
            }
            "endless_10_swallow" -> {
                p = p.copy(baseAtk = p.baseAtk + 14, baseCrit = (p.baseCrit + 0.04f).coerceAtMost(0.85f))
                p = healFull()
                outcome = "吞噬十首烈阳蛇内丹！永久攻击 +14、暴击 +4% 并回满全状态！"
                sound = "FORGE"
            }
            "endless_10_inlay" -> {
                val baseTool = p.spiritTool ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.EPIC)
                val targetLv = maxOf(
                    baseTool.enhanceLv,
                    (baseTool.enhanceLv + 2).coerceAtMost(com.example.engine.CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL)
                )
                val boosted = baseTool.copy(
                    enhanceLv = targetLv,
                    atkPct = baseTool.atkPct + 0.05f,
                    skillDmgPct = baseTool.skillDmgPct + 0.06f
                )
                p = p.copy(spiritTool = boosted)
                outcome = "将烈阳内丹镶入魂导器！【${boosted.name}】强化至 +${boosted.enhanceLv}！"
                sound = "FORGE"
            }
            "endless_11_sacrifice" -> {
                val baseList = if (p.usingTwinSoul && p.twinSoulId != null) p.twinRings else p.rings
                val nonRedIdx = baseList.indexOfFirst { !it.isGodRing && it.years < 100_000 }
                if (nonRedIdx >= 0) {
                    val cur = baseList[nonRedIdx]
                    val activeSoul = GameData.soulById(p.activeSoulId)
                    val halved = (cur.years * 0.50f).roundToInt().coerceAtLeast(100)
                    val refreshedSkill = if (cur.slotIndex == 6) {
                        GameEventsAndSkills.createMartialSoulAvatarSkill(activeSoul.element, halved, activeSoul.name)
                    } else {
                        GameEventsAndSkills.refreshSkillForRingYears(cur.skill, halved, cur.slotIndex, false)
                    }
                    val refreshedBonus = cur.bonusSkill?.let {
                        GameEventsAndSkills.refreshSkillForRingYears(it, halved, cur.slotIndex, true)
                    }
                    val nextList = baseList.toMutableList().apply {
                        set(nonRedIdx, cur.copy(years = halved, skill = refreshedSkill, bonusSkill = refreshedBonus))
                    }
                    p = (if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = nextList) else p.copy(rings = nextList))
                        .copy(godhood = p.godhood.copy(divinePower = EndlessAndGodhoodEngine.gainDivinePower(p.godhood.divinePower, 35)))
                    e = e.copy(asuraTempSwordFloors = 4)
                    outcome = "献祭第${nonRedIdx + 1}环半数年限，换得 4 层【修罗血剑意】暴伤+50% 与 +35 神力！"
                    sound = "FORGE"
                } else {
                    p = p.copy(godhood = p.godhood.copy(divinePower = EndlessAndGodhoodEngine.gainDivinePower(p.godhood.divinePower, 25)))
                    e = e.copy(asuraTempSwordFloors = 2)
                    outcome = "周身皆为高阶神环免于献祭，获 2 层【修罗血剑意】暴伤+50% 与 +25 神力！"
                }
            }
            "endless_11_kneel" -> {
                p = p.copy(
                    baseAtk = p.baseAtk + 12,
                    hp = (p.hp + (stats.maxHp * 0.40f).roundToInt()).coerceAtMost(stats.maxHp),
                    mp = (p.mp + (stats.maxMp * 0.40f).roundToInt()).coerceAtMost(stats.maxMp)
                )
                outcome = "感悟修罗残影剑意，永久攻击 +12 并回复 40% 生命与魂力。"
                sound = "HEAL"
            }
            "endless_12_tribute" -> {
                val cost = (p.gold * 0.10f).roundToInt().coerceAtLeast(20).coerceAtMost(p.gold)
                p = p.copy(gold = p.gold - cost, absorbLimitBonusPct = p.absorbLimitBonusPct + 0.06f)
                outcome = "向黑龙王帝天敬献 $cost 金魂币退避，安然离开且安全吸环上限 +6%。"
                sound = "COIN"
            }
            "endless_12_water" -> {
                p = p.copy(backlashPenaltyPct = 0f)
                p = healFull()
                outcome = "饮下生命之湖神水！一切暗伤尽去，生命与魂力重回巅峰！"
                sound = "HEAL"
            }
            "endless_12_duel" -> {
                val ditianTpl = GameData.enemyTemplates.first { it.id == "celestial_wind_dragon" }.copy(
                    name = "兽神 · 黑龙王帝天",
                    element = ElementType.DARK,
                    secondaryElement = ElementType.THUNDER,
                    isBoss = false,
                    isElite = true,
                    hpScale = 1.95f,
                    atkScale = 1.55f
                )
                combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
                    floor = e.currentFloor,
                    player = p,
                    endless = e,
                    customTemplate = ditianTpl,
                    onVictoryTag = "ditian_duel"
                )
                outcome = "向八十万年兽神帝天发起生死切磋！"
            }
            "endless_13_fight" -> {
                val tigerTpl = GameData.enemyTemplates.first { it.id == "dark_evil_tiger" }
                combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
                    floor = e.currentFloor,
                    player = p,
                    endless = e,
                    customTemplate = tigerTpl,
                    onVictoryTag = "evil_tiger_duel"
                )
                bonusGold = 160 + e.currentFloor * 10
                outcome = "迎战暗魔邪神虎！"
            }
            "endless_13_dodge" -> {
                val mpLoss = drainMpPct(0.30f)
                outcome = "燃烧 $mpLoss 魂力在返老还童法则合拢前瞬间脱身！"
            }
            "endless_14_bless" -> {
                if (p.gold < 70) {
                    outcome = "金魂币不足 70，翡翠天鹅轻叹未果（仍可通过湖畔调息回复）。"
                    isNeg = true
                    sound = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 70)
                    p = healFull()
                    e = e.copy(bijiRegenFloors = 5)
                    outcome = "翡翠天鹅碧姬降下【生命礼赞】（-70金）！状态全满，未来 5 层每回合回血 8%！"
                    sound = "HEAL"
                }
            }
            "endless_14_rest" -> {
                p = p.copy(
                    hp = (p.hp + (stats.maxHp * 0.35f).roundToInt()).coerceAtMost(stats.maxHp),
                    mp = (p.mp + (stats.maxMp * 0.35f).roundToInt()).coerceAtMost(stats.maxMp),
                    heritageYears = p.heritageYears + 400
                )
                outcome = "湖畔调息恢复 35% 生命与魂力，并获 +400 年魂环底蕴。"
                sound = "HEAL"
            }
            "endless_15_bone" -> {
                if (p.bones.isNotEmpty()) {
                    val slot = p.bones.keys.random()
                    val old = p.bones.getValue(slot)
                    val boosted = old.copy(
                        years = old.years + 12_000,
                        hpBonus = old.hpBonus + 45,
                        atkBonus = old.atkBonus + 12,
                        defBonus = old.defBonus + 9
                    )
                    p = p.copy(bones = p.bones + (slot to boosted))
                    outcome = "森林双王联手淬炼你的【${boosted.name}】！年限 +12,000 年，攻防暴涨！"
                } else {
                    val newBone = GameData.generateSpiritBone(stageIndex = 4, yearsBonusMult = 1.2f)
                    p = p.copy(bones = p.bones + (newBone.slot to newBone))
                    outcome = "受赠森林双王赐予的高阶魂骨【${newBone.name}】！"
                }
                sound = "FORGE"
            }
            "endless_15_gravity" -> {
                p = p.copy(baseDef = p.baseDef + 16, maxHp = p.maxHp + 55, heritageYears = p.heritageYears + 1_000)
                outcome = "感悟泰坦重力与天青迟钝法则：永久防御 +16、生命上限 +55、底蕴 +1,000 年。"
            }
            "endless_16_endure" -> {
                val loss = dmgPct(0.22f)
                p = p.copy(
                    maxMp = p.maxMp + 120,
                    baseCrit = (p.baseCrit + 0.05f).coerceAtMost(0.85f),
                    heritageYears = p.heritageYears + 1_200
                )
                outcome = "硬抗三道紫霄天雷余威（损血 $loss）！魂力上限 +120、暴击率 +5%、底蕴 +1,200 年！"
                sound = "FORGE"
            }
            "endless_16_ground" -> {
                val mpLoss = drainMpPct(0.25f)
                p = grantEventExp(p, 140)
                outcome = "引雷入地避过重击（耗蓝 $mpLoss MP），收获 +140 修炼经验。"
            }
            "endless_17_sublimate" -> {
                val baseList = if (p.usingTwinSoul && p.twinSoulId != null) p.twinRings else p.rings
                val candidateIdx = baseList.indexOfFirst { !it.isGodRing && it.years in 100_000 until 1_000_000 }
                val activeSoul = GameData.soulById(p.activeSoulId)
                val promoted = if (candidateIdx >= 0 && Random.nextFloat() < 0.45f) {
                    val oldR = baseList[candidateIdx]
                    val millionSkill = if (oldR.slotIndex == 6) {
                        GameEventsAndSkills.createMartialSoulAvatarSkill(activeSoul.element, 1_000_000, activeSoul.name)
                    } else {
                        GameEventsAndSkills.refreshSkillForRingYears(oldR.skill, 1_000_000, oldR.slotIndex, false)
                    }
                    val millionBonus = oldR.bonusSkill?.let {
                        GameEventsAndSkills.refreshSkillForRingYears(it, 1_000_000, oldR.slotIndex, true)
                    }
                    val millionR = GameEventsAndSkills.ensureDualSkillForRing(
                        ring = oldR.copy(years = 1_000_000, skill = millionSkill, bonusSkill = millionBonus),
                        excludeBaseNames = p.ownedSkillBaseNames,
                        activeSoulElement = activeSoul.element,
                        activeSoulName = activeSoul.name
                    )
                    val list = baseList.toMutableList().apply { set(candidateIdx, millionR) }
                    p = (if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = list) else p.copy(rings = list))
                    true
                } else false
                p = p.copy(
                    baseCrit = (p.baseCrit + 0.04f).coerceAtMost(0.88f),
                    godhood = p.godhood.copy(divineSense = p.godhood.divineSense + 35, divinePower = EndlessAndGodhoodEngine.gainDivinePower(p.godhood.divinePower, 30))
                )
                outcome = if (promoted) {
                    "造神奇迹降临！天梦冰蚕智慧献祭将你的十万年红环蜕变为【百万年璀璨魂环】！神识+35！"
                } else {
                    p = p.copy(heritageYears = p.heritageYears + 3_200)
                    "承接天梦冰蚕精神智慧！神识+35、暴击+4%、神力+30，获 +3,200 年深厚底蕴！"
                }
                sound = "FORGE"
            }
            "endless_17_spirit" -> {
                p = p.copy(maxMp = p.maxMp + 220, heritageYears = p.heritageYears + 2_200)
                p = healFull()
                outcome = "汲取天梦浩瀚精神魂力！魂力上限 +220、底蕴 +2,200 年且状态全满！"
                sound = "HEAL"
            }
            "endless_18_push" -> {
                if (Random.nextFloat() < 0.70f) {
                    val b = AbyssBlessing("seagod_stairs_${System.currentTimeMillis()}", "海神之光阶赐", "攻击+10%，防御+10%，生命上限+10%", atkPct = 0.10f, defPct = 0.10f, maxHpPct = 0.10f)
                    e = e.copy(blessings = e.blessings + b)
                    outcome = "成功连登多阶海神之光！全属性 +10% 永久加护！"
                    sound = "FORGE"
                } else {
                    val loss = dmgPct(0.28f)
                    outcome = "冲阶时海神威压骤增，震伤气血（-$loss HP）被弹下玉阶！"
                    isNeg = true
                    sound = "NEGATIVE"
                }
            }
            "endless_18_steady" -> {
                p = p.copy(baseDef = p.baseDef + 12, maxMp = p.maxMp + 80, backlashPenaltyPct = 0f)
                outcome = "止步稳妥炼化神光：防御 +12、魂力上限 +80 且反噬伤尽消。"
            }
            "endless_19_pull" -> {
                if (stats.atk >= 160) {
                    e = e.copy(goldenTridentPassive = true)
                    p = p.copy(godhood = p.godhood.copy(divinePower = EndlessAndGodhoodEngine.gainDivinePower(p.godhood.divinePower, 40)))
                    outcome = "一声清越戟鸣贯破苍穹！成功拔起十万八千斤三叉戟，觉醒【黄金十三戟】被动（魂技伤害 +15%，神力 +40）！"
                    sound = "FORGE"
                } else {
                    val mpLoss = drainMpPct(0.50f)
                    e = e.copy(goldenTridentPassive = true)
                    outcome = "以半数魂力（-$mpLoss MP）强撼黄金三叉戟，终于引动一缕【黄金十三戟】神意（魂技伤害 +15%）！"
                }
            }
            "endless_19_worship" -> {
                p = p.copy(maxMp = p.maxMp + 100, godhood = p.godhood.copy(divinePower = EndlessAndGodhoodEngine.gainDivinePower(p.godhood.divinePower, 25)))
                p = healFull()
                outcome = "静悟黄金戟潮汐律动，魂力上限 +100、神力 +25 且状态全满。"
                sound = "HEAL"
            }
            "endless_20_escort" -> {
                val seaBeastTpl = GameData.enemyTemplates.first { it.id == "abyss_leviathan" }
                combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
                    floor = e.currentFloor,
                    player = p,
                    endless = e,
                    customTemplate = seaBeastTpl,
                    onVictoryTag = "xiaobai_escort",
                    timeLimitTurns = 6
                )
                bonusGold = 180
                outcome = "挺身迎战海魂兽，掩护小白！"
            }
            "endless_20_cheer" -> {
                p = p.copy(gold = p.gold + 120, potions = p.potions + 1)
                outcome = "巧掷水雾脱身，小白甩尾赠予 +120 金魂币与 1 根香肠。"
                sound = "COIN"
            }
            "endless_21_judge" -> {
                val hasHoly = p.activeRings.any { it.element == ElementType.LIGHT || it.element == ElementType.FIRE } ||
                    GameData.soulById(p.activeSoulId).element in listOf(ElementType.LIGHT, ElementType.FIRE)
                if (hasHoly) {
                    val hadAffix = e.activeAffixes.isNotEmpty()
                    val trimmedAffixes = if (hadAffix) e.activeAffixes.drop(1) else emptyList()
                    val tool = p.spiritTool?.let { EndlessAndGodhoodEngine.reforgeSpiritTool(it) }
                        ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.EPIC)
                    p = p.copy(spiritTool = tool)
                    e = e.copy(
                        activeAffixes = trimmedAffixes,
                        purifiedAffixCount = e.purifiedAffixCount + if (hadAffix) 1 else 0
                    )
                    outcome = "体表光火神性得千仞雪认可！圣火净化 1 层深渊负面词缀，并强化【${tool.name}】！"
                    sound = "FORGE"
                } else {
                    val angelTpl = GameData.storyRivalById("qian_renxue")
                    combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
                        floor = e.currentFloor,
                        player = p,
                        endless = e,
                        customTemplate = angelTpl,
                        onVictoryTag = "angel_trial"
                    )
                    outcome = "千仞雪展开天使领域发出圣殿试炼！"
                }
            }
            "endless_21_offer" -> {
                if (p.gold < 110) {
                    outcome = "金魂币不足 110，天使圣殿未开启祈祷祭坛。"
                    isNeg = true
                    sound = "FAIL"
                } else {
                    p = p.copy(
                        gold = p.gold - 110,
                        backlashPenaltyPct = 0f,
                        hp = (p.hp + (stats.maxHp * 0.50f).roundToInt()).coerceAtMost(stats.maxHp)
                    )
                    outcome = "供奉天使圣殿（-110 金），反噬清除并恢复 50% 生命。"
                    sound = "HEAL"
                }
            }
            "endless_22_pact" -> {
                val nextBaseMax = (p.maxHp * 0.85f).roundToInt().coerceAtLeast(60)
                val tempP = p.copy(maxHp = nextBaseMax)
                val nextDerivedMax = CombatEngine.computeDerivedStats(tempP, talents, endless = e).maxHp
                val cut = (stats.maxHp - nextDerivedMax).coerceAtLeast(20)
                p = tempP.copy(hp = p.hp.coerceAtMost(nextDerivedMax))
                e = e.copy(rakshasaPactActive = true)
                outcome = "以一成半寿元气血（-$cut 上限）换取罗刹神契！永久穿甲 +15% 且持续剧毒/灼烧伤害 +50%！"
                isNeg = true
                sound = "NEGATIVE"
            }
            "endless_22_refuse" -> {
                p = p.copy(
                    hiddenWeapons = p.hiddenWeapons + 1,
                    hp = (p.hp + (stats.maxHp * 0.30f).roundToInt()).coerceAtMost(stats.maxHp),
                    godhood = p.godhood.copy(divineSense = p.godhood.divineSense + 15)
                )
                outcome = "坚守神识拒签魔契！神识 +15、恢复 30% 生命并拾得 1 枚唐门绝世暗器！"
            }
            "endless_23_craft" -> {
                if (p.gold < 140) {
                    outcome = "金魂币不足 140，无法启动明德堂九级锻台。"
                    isNeg = true
                    sound = "FAIL"
                } else {
                    val crafted = EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor + 10, ToolRarity.EPIC)
                    val cur = p.spiritTool
                    val finalTool = when {
                        cur == null -> crafted
                        crafted.rarity.scaleMult >= cur.rarity.scaleMult -> crafted.copy(enhanceLv = cur.enhanceLv)
                        else -> EndlessAndGodhoodEngine.reforgeSpiritTool(cur)
                    }
                    p = p.copy(gold = p.gold - 140, spiritTool = finalTool)
                    outcome = if (cur != null && crafted.rarity.scaleMult < cur.rarity.scaleMult) {
                        "明德堂以残谱为你直接重铸升阶原魂导器为【${finalTool.rarity.displayName} · ${finalTool.name}】！"
                    } else {
                        "在明德堂遗迹耗资 140 金打造出【${finalTool.rarity.displayName} · ${finalTool.name}】并继承强化直接装备！"
                    }
                    sound = "FORGE"
                }
            }
            "endless_23_salvage" -> {
                p = p.copy(gold = p.gold + 140, hiddenWeapons = p.hiddenWeapons + 1)
                outcome = "拆解明德堂备件获 +140 金魂币与 1 枚绝世破盾暗器！"
                sound = "COIN"
            }
            "endless_24_reforge" -> {
                val updatedTool = p.spiritTool?.let { EndlessAndGodhoodEngine.reforgeSpiritTool(it) }
                    ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.EPIC)
                p = p.copy(spiritTool = updatedTool)
                outcome = "神匠楼高亲自挥锤重铸！【${updatedTool.rarity.displayName} · ${updatedTool.name}】进阶至 +${updatedTool.enhanceLv}！"
                sound = "FORGE"
            }
            "endless_24_temper" -> {
                p = p.copy(baseAtk = p.baseAtk + 12, baseDef = p.baseDef + 12)
                outcome = "习得神匠锻体百炼法，永久攻击 +12、防御 +12！"
            }
            "endless_25_scroll" -> {
                if (p.gold < 130) {
                    outcome = "金魂币不足 130，未能购入九宝增幅卷轴。"
                    isNeg = true
                    sound = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 130, potions = p.potions + 2)
                    e = e.copy(nineTreasureScrollFloors = 3)
                    outcome = "展开【九宝增幅卷轴】！未来 3 层全属性暴涨 +30%，并获恢复香肠 +2！"
                    sound = "COIN"
                }
            }
            "endless_25_supply" -> {
                p = p.copy(potions = p.potions + 2, gold = p.gold + 85)
                outcome = "领取七宝商队战备补给：恢复香肠 +2、金魂币 +85。"
                sound = "COIN"
            }
            "endless_26_shallow" -> {
                p = p.copy(gold = p.gold + 145)
                outcome = "平稳采集外围深海沉银碎矿，安全获 +145 金魂币。"
                sound = "COIN"
            }
            "endless_26_deep" -> {
                if (Random.nextFloat() < 0.65f) {
                    val tool = p.spiritTool?.let { EndlessAndGodhoodEngine.reforgeSpiritTool(it) }
                        ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.EPIC)
                    p = p.copy(gold = p.gold + 320, spiritTool = tool)
                    outcome = "凿开沉银母矿大丰收！+320 金魂币，并锻升【${tool.name}】！"
                    sound = "COIN"
                } else {
                    val golemTpl = GameData.enemyTemplates.first { it.id == "mithril_golem" }
                    combatEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(e.currentFloor, p, e, customTemplate = golemTpl)
                    bonusGold = 240
                    outcome = "深入矿芯惊醒沉眠的护矿魂兽！"
                }
            }
            "endless_27_buy" -> {
                if (p.gold < 110) {
                    outcome = "金魂币不足 110，唐门暗器坊合上机括盒。"
                    isNeg = true
                    sound = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 110, hiddenWeapons = p.hiddenWeapons + 2)
                    outcome = "购入 2 枚唐门【暴雨梨花针/佛怒唐莲】（当前持有 ${p.hiddenWeapons} 枚），可在 Boss 战一键无视防御破盾重创！"
                    sound = "COIN"
                }
            }
            "endless_27_learn" -> {
                p = p.copy(hiddenWeapons = p.hiddenWeapons + 1, baseCrit = (p.baseCrit + 0.03f).coerceAtMost(0.88f))
                outcome = "习练唐门控鹤擒龙手法！获赠 1 枚暗器且永久暴击率 +3%。"
            }
            "endless_28_heart" -> {
                e = e.copy(affixImmuneFloors = 3)
                p = p.copy(hp = (p.hp + (stats.maxHp * 0.30f).roundToInt()).coerceAtMost(stats.maxHp))
                outcome = "通过乾坤问情谷本心拷问！免疫未来 3 层全部深渊负面词缀并恢复 30% 生命！"
                sound = "HEAL"
            }
            "endless_28_burn" -> {
                e = e.copy(godRuleAtkBonus = e.godRuleAtkBonus + 0.18f, godRuleDefBonus = e.godRuleDefBonus - 0.10f)
                outcome = "以情入剑焚燃神魂！攻击永久 +18%、防御 -10%。"
                sound = "FORGE"
            }
            "endless_29_bathe" -> {
                p = p.copy(
                    backlashPenaltyPct = 0f,
                    godhood = p.godhood.copy(divinePower = EndlessAndGodhoodEngine.gainDivinePower(p.godhood.divinePower, 35))
                )
                p = healFull()
                outcome = "黄金古树神辉倾泻而下！生命魂力全满、反噬尽去、神力充能 +35！"
                sound = "HEAL"
            }
            "endless_29_seed" -> {
                p = p.copy(maxHp = p.maxHp + 65, baseDef = p.baseDef + 14)
                outcome = "贴身珍藏黄金古树金叶，生命上限永久 +65、防御 +14！"
            }
            "endless_30_leap" -> {
                val nextBossFloor = ((e.currentFloor - 1) / 10 + 1) * 10
                val maxSafeFloor = (nextBossFloor - 1).coerceAtLeast(e.currentFloor)
                val targetFloor = minOf(e.currentFloor + 2, maxSafeFloor)
                val clearedFloor = maxOf(e.bestFloorThisRun, (targetFloor - 1).coerceAtLeast(e.currentFloor))
                p = grantEventExp(p.copy(gold = p.gold + 280), 320)
                if (targetFloor == e.currentFloor) {
                    val curStats = CombatEngine.computeDerivedStats(p, talents, endless = e)
                    p = p.copy(
                        hp = (p.hp + (curStats.maxHp * 0.25f).roundToInt()).coerceAtMost(curStats.maxHp),
                        mp = (p.mp + (curStats.maxMp * 0.25f).roundToInt()).coerceAtMost(curStats.maxMp)
                    )
                }
                e = e.copy(
                    currentFloor = targetFloor,
                    bestFloorThisRun = clearedFloor,
                    activeAffixes = EndlessAndGodhoodEngine.rollAffixesForFloor(targetFloor, e.activeAffixes, e.purifiedAffixCount),
                    eventExploredThisFloor = true
                )
                outcome = if (targetFloor > endless0.currentFloor) {
                    "乘神界时空加速直接跨越至第 $targetFloor 层（Boss 守关层前）！收获 +280 金魂币与 +320 经验！"
                } else {
                    "时空屏障稳固于第 $targetFloor 层前（守关 Boss 不可跨越），回溯滋养回复 25% 血蓝并获 +280 金与 +320 经验！"
                }
                sound = "FORGE"
            }
            "endless_30_bless" -> {
                val choices = EndlessAndGodhoodEngine.rollBlessingChoices(e.blessings)
                p = p.copy(mp = CombatEngine.computeDerivedStats(p, talents, endless = e).maxMp)
                e = e.copy(pendingBlessingChoices = choices)
                openBlessing = true
                outcome = "神界时空回溯开启三选一深渊赐福！"
            }
            "endless_31_destruction" -> {
                e = e.copy(godRuleAtkBonus = e.godRuleAtkBonus + 0.25f, godRuleTakenDmgMult = e.godRuleTakenDmgMult + 0.15f)
                outcome = "接纳【毁灭神谕】！我方输出 +25%，但承受伤害亦提升 15%！"
                isNeg = true
                sound = "NEGATIVE"
            }
            "endless_31_life" -> {
                val b = AbyssBlessing("oracle_life", "生命神谕加护", "生命上限 +20%，护盾/回血增强", maxHpPct = 0.20f)
                e = e.copy(blessings = e.blessings + b, godRuleHealShieldBonus = e.godRuleHealShieldBonus + 0.40f)
                outcome = "接纳【生命神谕】！生命上限永久 +20%，护盾与治疗效果 +40%！"
                sound = "HEAL"
            }
            "endless_32_absorb" -> {
                val b = AbyssBlessing("dragon_god_soul", "龙神金银双核", "全属性 +10%，神力上限满格充能", atkPct = 0.10f, defPct = 0.10f, maxHpPct = 0.10f, divineGainBonus = 5)
                p = p.copy(
                    godhood = p.godhood.copy(
                        divinePower = 100,
                        divineSense = p.godhood.divineSense + 20,
                        positionExp = p.godhood.positionExp + 500
                    )
                )
                e = e.copy(blessings = e.blessings + b)
                outcome = "吸收一缕至高龙神残魂！全属性 +10%、神力瞬满 100/100、神识 +20！"
                sound = "FORGE"
            }
            "endless_32_temper" -> {
                val tool = p.spiritTool?.let { EndlessAndGodhoodEngine.reforgeSpiritTool(it) }
                    ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.MYTHIC)
                p = p.copy(spiritTool = tool, heritageYears = p.heritageYears + 2_500)
                outcome = "以金银龙气重铸神器【${tool.name}】，并凝炼 +2,500 年魂环底蕴！"
                sound = "FORGE"
            }
            else -> return null
        }

        return EndlessEventResolution(
            player = p,
            endless = e,
            outcomeText = outcome,
            isNegative = isNeg,
            soundType = sound,
            triggerCombatEnemy = combatEnemy,
            triggerBonusGold = bonusGold,
            openBlessingPicker = openBlessing
        )
    }
}
