package com.example.model

enum class EndlessModeType(
    val displayName: String,
    val boardKey: String,
    val subtitle: String
) {
    ROGUELIKE_CLIMB("无尽爬塔榜", "climb", "Lv.30 标准三环公平起跑 · 纯肉鸽构筑"),
    GOD_KING_APEX("神王巅峰榜", "apex", "继承当前存档或百级神王直冲深渊高层")
}

enum class ToolRarity(
    val displayName: String,
    val colorHex: Long,
    val scaleMult: Float
) {
    RARE("精良", 0xFF56C2FF, 1.0f),
    EPIC("史诗", 0xFFC074FF, 1.35f),
    LEGENDARY("传说", 0xFFFFB74D, 1.75f),
    MYTHIC("神匠绝世", 0xFFFF5263, 2.25f)
}

data class SpiritTool(
    val id: String,
    val name: String,
    val rarity: ToolRarity,
    val enhanceLv: Int = 0,
    val atkPct: Float = 0f,
    val defPct: Float = 0f,
    val critBonus: Float = 0f,
    val skillDmgPct: Float = 0f
) {
    val effectiveMult: Float
        get() = 1f + enhanceLv * 0.12f
}

enum class AbyssAffix(val title: String, val desc: String) {
    HEAL_REDUCED("枯竭诅咒", "治疗与回血效果 -25%"),
    ENEMY_TURN_SHIELD("深渊壁垒", "敌方每回合获得 5% 最大生命护盾"),
    MP_DRAIN_PRESSURE("魂力虹吸", "主动魂技耗蓝 +15%"),
    THORNS_CARAPACE("荆棘反甲", "攻击敌人承受 6% 伤害反震（不致死）"),
    ARMOR_HARDENED("玄铁硬化", "敌方防御 +18%"),
    ENEMY_HASTE("疾风压迫", "敌方速度 +20%"),
    BLOOD_FRENZY("嗜血狂潮", "敌方低血时攻击 +15%"),
    SHIELD_DECAY("碎盾侵蚀", "我方护盾吸收效率略降")
}

data class AbyssBlessing(
    val id: String,
    val name: String,
    val desc: String,
    val atkPct: Float = 0f,
    val defPct: Float = 0f,
    val maxHpPct: Float = 0f,
    val critBonus: Float = 0f,
    val skillDmgPct: Float = 0f,
    val mpCostReducePct: Float = 0f,
    val divineGainBonus: Int = 0
)

enum class GodPosition(
    val displayName: String,
    val domainName: String,
    val domainDesc: String,
    val element: ElementType,
    val divineSkillName: String,
    val divineSkillDesc: String,
    val divineCost: Int,
    val accentHex: Long,
    val domainTintHex: Long
) {
    SEA_GOD(
        displayName = "海神",
        domainName = "沧海神域",
        domainDesc = "魂技神技耗蓝 -30% · 每回合回复 6% 魂力并+4神力",
        element = ElementType.ICE,
        divineSkillName = "黄金十三戟 · 无定风波",
        divineSkillDesc = "沧海神力贯穿并强制冻结目标 1 回合",
        divineCost = 55,
        accentHex = 0xFF4AD8FF,
        domainTintHex = 0xFF0E3E5C
    ),
    ASURA_GOD(
        displayName = "修罗神",
        domainName = "修罗血域",
        domainDesc = "敌方无法闪避或获盾 · 低血斩杀增伤 +25%",
        element = ElementType.METAL,
        divineSkillName = "修罗审判 · 血剑绝斩",
        divineSkillDesc = "无视护盾与 75% 防御的极致真伤爆发",
        divineCost = 60,
        accentHex = 0xFFFF4D66,
        domainTintHex = 0xFF4A101E
    ),
    ANGEL_GOD(
        displayName = "天使之神",
        domainName = "太阳神域",
        domainDesc = "净化异常 · 灼烧伤害翻倍并每回合凝盾",
        element = ElementType.LIGHT,
        divineSkillName = "天使降临 · 太阳真火",
        divineSkillDesc = "圣炎焚世附 3 层灼烧与 22% 护盾",
        divineCost = 55,
        accentHex = 0xFFFFD864,
        domainTintHex = 0xFF4B370E
    ),
    RAKSHASA_GOD(
        displayName = "罗刹神",
        domainName = "罗刹魔域",
        domainDesc = "剧毒伤害 +50% · 技能附带 15% 吸血",
        element = ElementType.POISON,
        divineSkillName = "罗刹魔镰 · 噬魂劫",
        divineSkillDesc = "穿甲叠加 3 层剧毒并汲取 25% 伤害为生命",
        divineCost = 55,
        accentHex = 0xFFC864FF,
        domainTintHex = 0xFF33144D
    ),
    LIFE_GOD(
        displayName = "生命女神",
        domainName = "生命圣域",
        domainDesc = "每回合回复 10% 生命 · 免疫 1 次致死反伤",
        element = ElementType.GRASS,
        divineSkillName = "森罗复苏 · 生命礼赞",
        divineSkillDesc = "大幅回血 30% 并以神木缠绕敌方 1 回合",
        divineCost = 50,
        accentHex = 0xFF56E896,
        domainTintHex = 0xFF103F29
    ),
    DESTRUCTION_GOD(
        displayName = "毁灭之神",
        domainName = "毁灭雷域",
        domainDesc = "暴击率 +20% · 暴击伤害 +40%",
        element = ElementType.THUNDER,
        divineSkillName = "毁灭紫雷 · 灭世劫",
        divineSkillDesc = "超高暴击紫雷穿甲轰杀并震晕 1 回合",
        divineCost = 60,
        accentHex = 0xFF9F7AFF,
        domainTintHex = 0xFF28174A
    )
}

enum class DivineArmor(
    val godPosition: GodPosition,
    val displayName: String,
    val passiveName: String,
    val passiveDesc: String,
    val hpPct: Float = 0f,
    val atkPct: Float = 0f,
    val defPct: Float = 0f,
    val mpPct: Float = 0f,
    val spdFlat: Int = 0,
    val critBonus: Float = 0f,
    val critDmgBonus: Float = 0f,
    val armorPenBonus: Float = 0f,
    val dmgReductionPct: Float = 0f,
    val shieldBoostPct: Float = 0f,
    val dotDmgBonus: Float = 0f,
    val skillDmgBonus: Float = 0f,
    val vampPct: Float = 0f,
    val turnHpRegenPct: Float = 0f,
    val primaryHex: Long,
    val accentHex: Long,
    val auraHex: Long
) {
    SEA_GOD_ARMOR(
        godPosition = GodPosition.SEA_GOD,
        displayName = "海神八翼鎏金神装",
        passiveName = "海神之光",
        passiveDesc = "开战及每3回合凝结18%瀚海神盾；免疫冰冻；盾碎反冲120%防御破盾波",
        hpPct = 0.22f, defPct = 0.20f, mpPct = 0.25f, dmgReductionPct = 0.12f,
        primaryHex = 0xFF1D6FA5, accentHex = 0xFFFFD864, auraHex = 0xFF4AD8FF
    ),
    ASURA_ARMOR(
        godPosition = GodPosition.ASURA_GOD,
        displayName = "修罗血狱魔纹神装",
        passiveName = "修罗杀神铠",
        passiveDesc = "HP<55%额外+20%攻；受击反震18%真伤(≤80%攻)；免疫眩晕与诅咒",
        atkPct = 0.28f, critBonus = 0.12f, critDmgBonus = 0.35f, armorPenBonus = 0.18f,
        primaryHex = 0xFF3A0D16, accentHex = 0xFFFF3855, auraHex = 0xFFFF6B81
    ),
    ANGEL_ARMOR(
        godPosition = GodPosition.ANGEL_GOD,
        displayName = "六翼炽金天使神装",
        passiveName = "炽天使圣铠",
        passiveDesc = "回合末净化1项异常并回6%血；每战1次圣光免死回45%血",
        atkPct = 0.20f, defPct = 0.22f, hpPct = 0.18f, shieldBoostPct = 0.30f,
        primaryHex = 0xFFF7F1DC, accentHex = 0xFFFFC947, auraHex = 0xFFFFEA99
    ),
    RAKSHASA_ARMOR(
        godPosition = GodPosition.RAKSHASA_GOD,
        displayName = "紫冥魔纹罗刹神装",
        passiveName = "罗刹魔铠",
        passiveDesc = "受击反叠2层剧毒并诅咒1T；目标每层剧毒使其承受全伤害+5%",
        atkPct = 0.24f, spdFlat = 18, dotDmgBonus = 0.40f, vampPct = 0.12f,
        primaryHex = 0xFF2B1242, accentHex = 0xFFC864FF, auraHex = 0xFF8CFF6A
    ),
    LIFE_ARMOR(
        godPosition = GodPosition.LIFE_GOD,
        displayName = "翡翠森罗生命神装",
        passiveName = "生灵圣裳",
        passiveDesc = "过量治疗80%转神木护盾(上限40%血)；免疫毒/灼；每战1次生命免死回50%血",
        hpPct = 0.35f, defPct = 0.22f, turnHpRegenPct = 0.10f, dmgReductionPct = 0.15f,
        primaryHex = 0xFF14593C, accentHex = 0xFF66F5A8, auraHex = 0xFFA6FFD0
    ),
    DESTRUCTION_ARMOR(
        godPosition = GodPosition.DESTRUCTION_GOD,
        displayName = "紫霄雷霆毁灭神装",
        passiveName = "紫霄雷铠",
        passiveDesc = "暴击落雷追加65%攻紫雷真伤；每2回合自动震碎敌方30%护盾",
        atkPct = 0.26f, critBonus = 0.16f, critDmgBonus = 0.45f, skillDmgBonus = 0.25f,
        primaryHex = 0xFF1D1138, accentHex = 0xFFA77BFF, auraHex = 0xFFD0B3FF
    );

    companion object {
        fun forPosition(position: GodPosition): DivineArmor = entries.first { it.godPosition == position }
    }
}

enum class SuperArtifact(
    val displayName: String,
    val desc: String,
    val element: ElementType,
    val activeSkillName: String,
    val activeSkillDesc: String,
    val activeDivineCost: Int = 40,
    val activeCooldown: Int = 3,
    val accentHex: Long
) {
    SEA_GOD_TRIDENT(
        displayName = "海神三叉戟",
        desc = "每2次主动技触发水戟追击破甲；可主动释放【一去不返】",
        element = ElementType.ICE,
        activeSkillName = "黄金十三戟 · 一去不返",
        activeSkillDesc = "3.4x神伤 + 100%粉碎敌方全部护盾 + 2T定海易伤(+25%)",
        accentHex = 0xFF3CC7FF
    ),
    ASURA_DEMON_SWORD(
        displayName = "修罗魔剑",
        desc = "每2次主动技触发杀意剑气诅咒；可主动释放【审判断狱】",
        element = ElementType.METAL,
        activeSkillName = "修罗血剑 · 审判断狱",
        activeSkillDesc = "3.6x无视护盾与80%防御真伤斩，HP<40%斩杀+45% + 2T血狱诅咒",
        accentHex = 0xFFFF4D66
    ),
    ANGEL_HOLY_SWORD(
        displayName = "天使圣剑",
        desc = "每2次主动技触发圣炎剑弧凝盾；可主动释放【太阳真火裁决】",
        element = ElementType.LIGHT,
        activeSkillName = "天使圣剑 · 太阳真火裁决",
        activeSkillDesc = "3.2x圣炎巨剑劈斩 + 叠4层灼烧并立即引爆真伤 + 20%圣盾",
        accentHex = 0xFFFFD864
    ),
    RAKSHASA_SCYTHE(
        displayName = "罗刹魔镰",
        desc = "每2次主动技触发魔镰叠毒吸血；可主动释放【噬魂九劫】",
        element = ElementType.POISON,
        activeSkillName = "罗刹魔镰 · 噬魂九劫",
        activeSkillDesc = "2段合计3.3x魔镰收割 + 叠4层剧毒破甲2T + 吸25%血/回15%蓝",
        accentHex = 0xFFC864FF
    ),
    LIFE_ANCIENT_TREE(
        displayName = "生命古树",
        desc = "每2次主动技触发古树灵脉回血；可主动释放【创生神佑】",
        element = ElementType.GRASS,
        activeSkillName = "生命古树 · 创生神佑",
        activeSkillDesc = "2.7x古树镇压强制缠绕1T + 全净化 + 回32%生命与25%魂力",
        accentHex = 0xFF56E896
    ),
    DESTRUCTION_SCEPTER(
        displayName = "毁灭权杖",
        desc = "每2次主动技触发紫雷轰击碎盾；可主动释放【紫霄神罚雷】",
        element = ElementType.THUNDER,
        activeSkillName = "毁灭权杖 · 紫霄神罚雷",
        activeSkillDesc = "必暴3段合计3.5x天劫紫雷 + 85%震晕1T + 3T深度破甲",
        accentHex = 0xFF9F7AFF
    )
}

enum class DivineRank(
    val displayName: String,
    val badge: String,
    val statBonusPct: Float,
    val divineSenseBonus: Int,
    val promotionDivinityReward: Int,
    val sublimationHalfCost: Boolean
) {
    MORTAL("凡躯", "凡", 0f, 0, 0, false),
    TIER_3_GOD("三级神祇", "三级神", 0.12f, 25, 0, false),
    TIER_2_GOD("二级神祇", "二级神", 0.24f, 45, 6, false),
    TIER_1_MAIN_GOD("一级主神", "主神", 0.38f, 70, 10, true),
    GOD_KING("神王", "神王", 0.54f, 100, 15, true),
    SUPREME_GOD_KING("至高创世神王", "创世神王", 0.72f, 130, 25, true);

    fun nextRank(): DivineRank? = when (this) {
        MORTAL -> TIER_3_GOD
        TIER_3_GOD -> TIER_2_GOD
        TIER_2_GOD -> TIER_1_MAIN_GOD
        TIER_1_MAIN_GOD -> GOD_KING
        GOD_KING -> SUPREME_GOD_KING
        SUPREME_GOD_KING -> null
    }
}

data class GodhoodState(
    val unlocked: Boolean = false,
    val primaryPosition: GodPosition = GodPosition.SEA_GOD,
    val primaryLocked: Boolean = false,
    val secondaryPosition: GodPosition? = null,
    val secondaryLocked: Boolean = false,
    val pendingDualGodTarget: GodPosition? = null,
    val unlockedPositions: Set<GodPosition> = emptySet(),
    val divinePower: Int = 0,
    val divineSense: Int = 100,
    val positionExp: Int = 0,
    val activeDomainPosition: GodPosition? = null,
    val domainTurnsLeft: Int = 0,
    val positionSwapCooldown: Int = 0,
    val divineSkillCooldown: Int = 0,
    val artifactSkillCooldown: Int = 0,
    val superArtifact: SuperArtifact? = null,
    val artifactSkillCounter: Int = 0,
    val divineArmor: DivineArmor? = null,
    val secondaryDivineArmor: DivineArmor? = null,
    val divineRank: DivineRank = DivineRank.MORTAL,
    val clearedDivineBossIds: Set<String> = emptySet(),
    val claimedRankRewards: Set<String> = emptySet()
) {
    val divineResonanceLv: Int
        get() = (positionExp / 120).coerceIn(0, 10)

    val canChallengeDualGodTrial: Boolean
        get() = unlocked && !secondaryLocked && secondaryPosition == null &&
            divineRank.ordinal >= DivineRank.TIER_1_MAIN_GOD.ordinal
}

data class EndlessRunState(
    val active: Boolean = false,
    val modeType: EndlessModeType = EndlessModeType.ROGUELIKE_CLIMB,
    val currentFloor: Int = 1,
    val bestFloorThisRun: Int = 0,
    val abyssScore: Int = 0,
    val activeAffixes: List<AbyssAffix> = emptyList(),
    val blessings: List<AbyssBlessing> = emptyList(),
    val pendingBlessingChoices: List<AbyssBlessing> = emptyList(),
    val restShopAvailable: Boolean = false,
    val restHealedThisFloor: Boolean = false,
    val restForgedThisFloor: Boolean = false,
    val eventExploredThisFloor: Boolean = false,
    val pendingWaveCount: Int = 0,
    val foresightFloorsLeft: Int = 0,
    val xiaobaiAssistFloors: Int = 0,
    val bijiRegenFloors: Int = 0,
    val affixImmuneFloors: Int = 0,
    val bloodyMaryFloors: Int = 0,
    val nineTreasureScrollFloors: Int = 0,
    val asuraTempSwordFloors: Int = 0,
    val reviveTalismanActive: Boolean = false,
    val godRuleAtkBonus: Float = 0f,
    val godRuleDefBonus: Float = 0f,
    val godRuleTakenDmgMult: Float = 1f,
    val godRuleHealShieldBonus: Float = 0f,
    val goldenTridentPassive: Boolean = false,
    val rakshasaPactActive: Boolean = false,
    val crystalDragonUsedCount: Int = 0,
    val purifiedAffixCount: Int = 0,
    val seenEndlessEventIds: Set<String> = emptySet()
)

data class LeaderboardEntry(
    val playerId: String,
    val boardType: EndlessModeType,
    val nickname: String,
    val martialSoul: String,
    val godTitle: String,
    val level: Int,
    val maxFloor: Int,
    val score: Int,
    val ringSummary: String,
    val updatedAt: String = ""
)
