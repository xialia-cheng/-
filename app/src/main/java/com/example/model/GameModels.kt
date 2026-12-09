package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*

enum class GameDifficulty(
    val displayName: String,
    val badge: String,
    val description: String,
    val enemyHpMult: Float,
    val enemyAtkMult: Float,
    val negEventWeight: Float,
    val suddenEncounterChance: Float,
    val backlashMult: Float,
    val healMult: Float,
    val expMult: Float,
    val goldMult: Float,
    val divinityMult: Float,
    val accentColor: Color
) {
    NORMAL(
        displayName = "历练 · 普通",
        badge = "普通",
        description = "标准斗罗历练节奏，14层深度路径稳步破境，适合完整体验成神之路。",
        enemyHpMult = 1.00f,
        enemyAtkMult = 1.00f,
        negEventWeight = 0.50f,
        suddenEncounterChance = 0.08f,
        backlashMult = 1.00f,
        healMult = 1.00f,
        expMult = 1.00f,
        goldMult = 1.00f,
        divinityMult = 1.0f,
        accentColor = HpGreen
    ),
    HARD(
        displayName = "血斗 · 困难",
        badge = "困难",
        description = "魂兽体魄+24%、攻击+18%（前两章柔化），享经验+15%、金币+20%与神格点×1.5！",
        enemyHpMult = 1.24f,
        enemyAtkMult = 1.18f,
        negEventWeight = 0.52f,
        suddenEncounterChance = 0.12f,
        backlashMult = 1.15f,
        healMult = 0.92f,
        expMult = 1.15f,
        goldMult = 1.20f,
        divinityMult = 1.5f,
        accentColor = ElemFire
    ),
    SHURA(
        displayName = "修罗 · 炼狱",
        badge = "修罗",
        description = "魂兽体魄+46%、攻击+32%（前两章柔化），享经验+30%、金币+40%与神格点×2.2！",
        enemyHpMult = 1.46f,
        enemyAtkMult = 1.32f,
        negEventWeight = 0.54f,
        suddenEncounterChance = 0.16f,
        backlashMult = 1.28f,
        healMult = 0.86f,
        expMult = 1.30f,
        goldMult = 1.40f,
        divinityMult = 2.2f,
        accentColor = RingCrimson
    )
}

enum class SoulForm(val displayName: String, val badge: String, val perkDesc: String) {
    BEAST("兽武魂", "兽", "生命+10%、攻击+8%（融入基础池），释放魂技浮现像素兽影"),
    TOOL("器武魂", "器", "暴击率+8%、破甲成长高，悬浮像素神兵"),
    PLANT("植物系", "植", "生命+8%、治疗效率+12%与控制命中+12%，蔓延像素藤蔓阵"),
    SPECIAL("本体/特殊", "特", "精神力成长高，越级吸收成功率+10%")
}

enum class ElementType(
    val displayName: String,
    val shortLabel: String,
    val color: Color,
    val glowColor: Color,
    val particleDesc: String
) {
    GRASS("草/木", "草", ElemGrass, Color(0xFFB3FFC2), "像素绿蔓与2x2绿叶飘散"),
    EARTH("土/岩", "土", ElemEarth, Color(0xFFFFD599), "像素裂地纹与碎石岩盾"),
    FIRE("火", "火", ElemFire, Color(0xFFFFB28A), "上升火星方块与烈焰冲击波"),
    ICE("冰/水", "冰", ElemIce, Color(0xFFC2F3FF), "像素六角冰晶与冰块冻结"),
    THUNDER("雷", "雷", ElemThunder, Color(0xFFD1C4FF), "阶梯状紫蓝闪电链与闪白"),
    WIND("风", "风", ElemWind, Color(0xFFB5FFF0), "青色风刃残影与疾风像素线"),
    METAL("金/锐", "金", ElemMetal, Color(0xFFFFF0A8), "斜向金锐剑气斩痕与震动"),
    POISON("毒", "毒", ElemPoison, Color(0xFFE0B8FF), "剧毒冒泡像素球与腐蚀波纹"),
    LIGHT("光/神圣", "光", ElemLight, Color(0xFFFFFFD9), "金色圣光柱与神圣光羽"),
    DARK("暗/精神", "暗", ElemDark, Color(0xFFDFB8FF), "黑紫像素旋涡与暗角压暗")
}

enum class RingTier(
    val displayName: String,
    val shortName: String,
    val minYears: Int,
    val maxYears: Int,
    val statBonusPct: Float,
    val skillPowerMult: Float,
    val effectScale: Float,
    val extraArmorPen: Float,
    val extraStatusChance: Float,
    val trueDmgPct: Float,
    val primaryColor: Color,
    val edgeColor: Color,
    val glowColor: Color,
    val toothCount: Int,
    val baseSpinSpeed: Float,
    val isDoubleGear: Boolean = false,
    val skillCooldown: Int = 0,
    val baseMpCost: Int = 26,
    val visualScale: Float = 1.0f,
    val bandWidthMult: Float = 1.0f
) {
    TEN_YEAR(
        displayName = "十年魂环", shortName = "白", minYears = 10, maxYears = 99,
        statBonusPct = 0.05f, skillPowerMult = 1.00f, effectScale = 1.00f,
        extraArmorPen = 0.00f, extraStatusChance = 0.00f, trueDmgPct = 0.00f,
        primaryColor = RingWhite, edgeColor = Color(0xFFA0AEC0), glowColor = RingWhiteGlow,
        toothCount = 0, baseSpinSpeed = 24f, isDoubleGear = false,
        skillCooldown = 0, baseMpCost = 26, visualScale = 0.62f, bandWidthMult = 0.66f
    ),
    HUNDRED_YEAR(
        displayName = "百年魂环", shortName = "黄", minYears = 100, maxYears = 999,
        statBonusPct = 0.12f, skillPowerMult = 1.25f, effectScale = 1.10f,
        extraArmorPen = 0.03f, extraStatusChance = 0.03f, trueDmgPct = 0.00f,
        primaryColor = RingYellow, edgeColor = Color(0xFFD6B400), glowColor = RingYellowGlow,
        toothCount = 14, baseSpinSpeed = 34f, isDoubleGear = false,
        skillCooldown = 1, baseMpCost = 42, visualScale = 0.74f, bandWidthMult = 0.82f
    ),
    THOUSAND_YEAR(
        displayName = "千年魂环", shortName = "紫", minYears = 1000, maxYears = 9999,
        statBonusPct = 0.24f, skillPowerMult = 1.58f, effectScale = 1.22f,
        extraArmorPen = 0.06f, extraStatusChance = 0.06f, trueDmgPct = 0.00f,
        primaryColor = RingPurple, edgeColor = Color(0xFF6B1DB8), glowColor = RingPurpleGlow,
        toothCount = 18, baseSpinSpeed = 44f, isDoubleGear = false,
        skillCooldown = 2, baseMpCost = 78, visualScale = 0.88f, bandWidthMult = 1.00f
    ),
    TEN_THOUSAND_YEAR(
        displayName = "万年魂环", shortName = "黑", minYears = 10000, maxYears = 99999,
        statBonusPct = 0.45f, skillPowerMult = 2.05f, effectScale = 1.38f,
        extraArmorPen = 0.12f, extraStatusChance = 0.10f, trueDmgPct = 0.06f,
        primaryColor = RingBlack, edgeColor = RingBlackEdge, glowColor = RingBlackGlow,
        toothCount = 22, baseSpinSpeed = 56f, isDoubleGear = false,
        skillCooldown = 2, baseMpCost = 155, visualScale = 1.03f, bandWidthMult = 1.22f
    ),
    HUNDRED_THOUSAND_YEAR(
        displayName = "十万年魂环", shortName = "红", minYears = 100000, maxYears = 999999,
        statBonusPct = 0.85f, skillPowerMult = 2.80f, effectScale = 1.58f,
        extraArmorPen = 0.18f, extraStatusChance = 0.14f, trueDmgPct = 0.12f,
        primaryColor = RingCrimson, edgeColor = Color(0xFF9E001A), glowColor = RingCrimsonGlow,
        toothCount = 28, baseSpinSpeed = 70f, isDoubleGear = true,
        skillCooldown = 3, baseMpCost = 310, visualScale = 1.20f, bandWidthMult = 1.44f
    ),
    MILLION_YEAR(
        displayName = "百万年魂环", shortName = "金", minYears = 1000000, maxYears = 1999999,
        statBonusPct = 1.50f, skillPowerMult = 3.85f, effectScale = 1.80f,
        extraArmorPen = 0.25f, extraStatusChance = 0.18f, trueDmgPct = 0.18f,
        primaryColor = RingDivineGold, edgeColor = Color(0xFFB85A00), glowColor = RingDivineGlow,
        toothCount = 34, baseSpinSpeed = 88f, isDoubleGear = true,
        skillCooldown = 4, baseMpCost = 520, visualScale = 1.38f, bandWidthMult = 1.66f
    ),
    GOD_RING(
        displayName = "神环", shortName = "神", minYears = 10_000_000, maxYears = 99_999_999,
        statBonusPct = 1.15f, skillPowerMult = 4.25f, effectScale = 1.92f,
        extraArmorPen = 0.28f, extraStatusChance = 0.20f, trueDmgPct = 0.22f,
        primaryColor = Color(0xFFFFE57F), edgeColor = Color(0xFFD97706), glowColor = Color(0xFFFFF7D6),
        toothCount = 42, baseSpinSpeed = 104f, isDoubleGear = true,
        skillCooldown = 3, baseMpCost = 380, visualScale = 1.54f, bandWidthMult = 1.88f
    );

    companion object {
        fun fromYears(years: Int): RingTier = when {
            years >= 10_000_000 -> GOD_RING
            years >= 1_000_000 -> MILLION_YEAR
            years >= 100_000 -> HUNDRED_THOUSAND_YEAR
            years >= 10_000 -> TEN_THOUSAND_YEAR
            years >= 1_000 -> THOUSAND_YEAR
            years >= 100 -> HUNDRED_YEAR
            else -> TEN_YEAR
        }
    }
}

data class MartialSoul(
    val id: String,
    val name: String,
    val evolvedName: String,
    val form: SoulForm,
    val element: ElementType,
    val title: String,
    val description: String,
    val baseHp: Int,
    val baseMp: Int,
    val baseAtk: Int,
    val baseDef: Int,
    val baseSpd: Int,
    val baseCrit: Float,
    val spriteKey: String,
    val passiveTraitName: String = "",
    val passiveTraitDesc: String = "",
    val signatureArtName: String = "",
    val signatureArtDesc: String = "",
    val signatureCooldown: Int = 3,
    val innateSkillName: String = "武魂附体",
    val innateSkillDesc: String = "催动本命武魂凝聚基础魂力打击敌人"
) {
    val canShatterRings: Boolean
        get() = id == "clear_sky_hammer"
}

enum class SkillEffectType {
    DAMAGE,
    MULTI_HIT,
    SHIELD_SLAM,
    DRAIN_VAMP,
    BURN_STRIKE,
    FREEZE_STRIKE,
    STUN_THUNDER,
    POISON_BLAST,
    ARMOR_SHRED,
    HOLY_PURIFY_STRIKE,
    CURSE_SIPHON,
    MARTIAL_SOUL_AVATAR
}

data class SpiritSkill(
    val id: String,
    val name: String,
    val description: String,
    val element: ElementType,
    val multiplier: Float,
    val mpCost: Int,
    val effectType: SkillEffectType,
    val hitCount: Int = 1,
    val statusChance: Float = 0f,
    val shieldPct: Float = 0f,
    val healPct: Float = 0f,
    val armorPenPct: Float = 0f,
    val baseName: String = name
)

data class SpiritRing(
    val id: String,
    val slotIndex: Int, // 0..8 (mortal rings 1..9) or 9 (10th Innate God Ring)
    val years: Int,
    val element: ElementType,
    val secondaryElement: ElementType? = null,
    val sourceBeast: String,
    val skill: SpiritSkill,
    val bonusSkill: SpiritSkill? = null, // 100k+ red / 1M gold / God Ring grant a dual-skill bonus
    val isGodRing: Boolean = false,
    val godPosition: GodPosition? = null,
    val secondaryGodPosition: GodPosition? = null
) {
    val tier: RingTier get() = if (isGodRing) RingTier.GOD_RING else RingTier.fromYears(years)
    fun allElements(): List<ElementType> = listOfNotNull(element, secondaryElement)
}

enum class BoneSlot(val displayName: String, val statLabel: String) {
    HEAD("头骨", "精神 / 暴击"),
    TORSO("躯干骨", "生命 / 减伤"),
    LEFT_ARM("左臂骨", "攻击 / 破甲"),
    RIGHT_ARM("右臂骨", "魂技增伤"),
    LEFT_LEG("左腿骨", "速度先手"),
    RIGHT_LEG("右腿骨", "闪避反制")
}

data class SpiritBone(
    val id: String,
    val name: String,
    val slot: BoneSlot,
    val years: Int,
    val element: ElementType,
    val hpBonus: Int = 0,
    val atkBonus: Int = 0,
    val defBonus: Int = 0,
    val spdBonus: Int = 0,
    val critBonus: Float = 0f,
    val dodgeBonus: Float = 0f,
    val skillDmgBonus: Float = 0f,
    val enhanceLevel: Int = 0,
    val blessing: Int = 0
)

enum class SoulGuideSlot(val displayName: String, val shortLabel: String, val roleHint: String) {
    ATTACK("攻击魂导器", "攻击", "主攻 · 穿甲 · 暴击"),
    DEFENSE("防御护盾魂导器", "护盾", "主防 · 生命 · 护盾增幅"),
    SUPPORT("辅助回蓝魂导器", "回蓝", "每回合回蓝 · 续航"),
    SPECIAL("特殊功能魂导器", "特化", "速度 · 暴击 · 综合增幅")
}

enum class SoulGuideQuality(
    val displayName: String,
    val colorHex: Long,
    val statMultiplier: Float,
    val forgeWeight: Int
) {
    COMMON("普通", 0xFFB8C7E0, 1.00f, 45),
    RARE("精良", 0xFF4DA8FF, 1.35f, 33),
    EPIC("史诗", 0xFFC96BFF, 1.80f, 17),
    LEGENDARY("传说", 0xFFFFB020, 2.40f, 5)
}

data class SoulGuide(
    val id: String,
    val name: String,
    val slot: SoulGuideSlot,
    val grade: Int, // 1..9级
    val quality: SoulGuideQuality,
    val atkBonus: Int = 0,
    val defBonus: Int = 0,
    val hpBonus: Int = 0,
    val spdBonus: Int = 0,
    val armorPenPct: Float = 0f,
    val shieldBoostPct: Float = 0f,
    val mpRegenPerTurn: Int = 0,
    val critBonus: Float = 0f,
    val skillDmgBonus: Float = 0f,
    val enhanceLevel: Int = 0,
    val blessing: Int = 0
) {
    val gradeLabel: String get() = "${grade}级"
}

data class ExternalBone(
    val id: String,
    val name: String,
    val elements: List<ElementType>,
    val years: Int,
    val vampPct: Float,
    val dodgeBonus: Float,
    val bonusDmgPct: Float,
    val passiveDesc: String
) {
    val gradeLabel: String
        get() = when {
            years >= 100_000 -> "神级外附"
            years >= 10_000 -> "万年进化"
            years >= 2_500 -> "千年蜕变"
            else -> "百年初生"
        }
}

enum class SynergyId(
    val title: String,
    val reqA: ElementType,
    val reqB: ElementType,
    val description: String,
    val isConflict: Boolean = false
) {
    ROOT_GUARD("根深蒂固", ElementType.GRASS, ElementType.EARTH, "释放草系魂技额外获得最大生命8%岩盾"),
    VITAL_SPRING("生机滋养", ElementType.GRASS, ElementType.ICE, "治疗与吸血+30%，并额外回复6%魂力"),
    WIND_FLAME("风助火势", ElementType.FIRE, ElementType.WIND, "灼烧可触发暴击，攻击25%概率引爆灼烧"),
    MAGMA_CRUSH("熔岩重压", ElementType.EARTH, ElementType.FIRE, "岩盾击附加实增护盾35%火伤，护盾承伤碎裂反震45%吸收伤"),
    NEURO_SHOCK("神经麻痹", ElementType.THUNDER, ElementType.POISON, "攻击中毒目标时雷系眩晕概率翻倍"),
    ICE_FIRE_CLASH("冰火排斥", ElementType.ICE, ElementType.FIRE, "冰火相冲：魂技魂力消耗+30%（需冰火仙草破局）", true),
    ICE_FIRE_DUAL("冰火双极", ElementType.ICE, ElementType.FIRE, "仙草调和：冰火魂技附加18%无视防御双极真伤")
}

enum class NodeType(val label: String) {
    NORMAL_BEAST("魂兽"),
    ELITE_BEAST("精英"),
    EVENT("奇遇"),
    MYSTERY_FOG("迷雾"),
    CAMPFIRE("营地"),
    MERCHANT("黑市"),
    SPIRIT_SPRING("灵泉"),
    HUNTING_GROUND("猎魂"),
    BOSS("守关Boss"),
    GOD_TRIAL("神考试炼")
}

data class DungeonNode(
    val id: String,
    val row: Int,
    val col: Int, // 0, 1, 2
    val type: NodeType,
    val title: String,
    val cleared: Boolean = false,
    val nextIds: List<String> = emptyList()
)

data class DungeonStage(
    val index: Int, // 0..6 (7 Grand Chapters!)
    val name: String,
    val levelRange: String,
    val recommendedMinLv: Int,
    val recommendedMaxLv: Int,
    val bossName: String,
    val ambientDesc: String,
    val chapterPrologue: String = ""
)

enum class GodTrialPath(val displayName: String, val godTitle: String, val element: ElementType) {
    SEA_GOD("海神九考", "海神", ElementType.ICE),
    ASURA_GOD("修罗九考", "修罗神", ElementType.METAL),
    ANGEL_GOD("天使九考", "天使之神", ElementType.LIGHT),
    RAKSHASA_GOD("罗刹九考", "罗刹神", ElementType.DARK),
    LIFE_GOD("生命九考", "生命女神", ElementType.GRASS),
    DESTRUCTION_GOD("毁灭九考", "毁灭之神", ElementType.THUNDER);

    fun toGodPosition(): GodPosition = when (this) {
        SEA_GOD -> GodPosition.SEA_GOD
        ASURA_GOD -> GodPosition.ASURA_GOD
        ANGEL_GOD -> GodPosition.ANGEL_GOD
        RAKSHASA_GOD -> GodPosition.RAKSHASA_GOD
        LIFE_GOD -> GodPosition.LIFE_GOD
        DESTRUCTION_GOD -> GodPosition.DESTRUCTION_GOD
    }
}

data class EnemyTemplate(
    val id: String,
    val name: String,
    val stageIndex: Int,
    val isElite: Boolean,
    val isBoss: Boolean,
    val element: ElementType,
    val secondaryElement: ElementType? = null,
    val baseYears: Int,
    val hpScale: Float,
    val atkScale: Float,
    val defScale: Float,
    val spdBase: Int,
    val spriteKey: String,
    val specialSkillName: String,
    val introQuote: String = "",
    val isSpiritMaster: Boolean = false,
    val martialSoulId: String? = null,
    val presetRingYears: List<Int> = emptyList(),
    val storyRivalId: String? = null,
    val fixedLevel: Int? = null,
    val presetSkills: List<SpiritSkill> = emptyList(),
    val divineBossMechanic: String? = null,
    val dualGodPrimary: GodPosition? = null,
    val dualGodSecondary: GodPosition? = null
)

data class StatusState(
    val burnStacks: Int = 0,
    val burnAtkSnapshot: Int = 0,
    val poisonStacks: Int = 0,
    val frozenTurns: Int = 0,
    val stunnedTurns: Int = 0,
    val rootedTurns: Int = 0,
    val curseTurns: Int = 0,
    val blindTurns: Int = 0,
    val armorShredTurns: Int = 0
)

data class CombatEnemy(
    val template: EnemyTemplate,
    val level: Int,
    val ringYears: Int,
    val maxHp: Int,
    val hp: Int,
    val atk: Int,
    val def: Int,
    val spd: Int,
    val shield: Int = 0,
    val maxShield: Int = 0,
    val status: StatusState = StatusState(),
    val intentText: String = "蓄力扑击",
    val turnCounter: Int = 0,
    val isChargingSpecial: Boolean = false,
    val isEnraged: Boolean = false,
    val ccImmunityTurns: Int = 0,
    val isSpiritMaster: Boolean = false,
    val martialSoulId: String? = null,
    val maxMp: Int = 0,
    val mp: Int = 0,
    val rings: List<SpiritRing> = emptyList(),
    val ringCooldowns: Map<Int, Int> = emptyMap(),
    val lastCastRingIndex: Int = -1,
    val isEndlessFloor: Boolean = false,
    val endlessFloor: Int = 0,
    val endlessBossEnrageStacks: Int = 0,
    val endlessTimeLimitTurns: Int = 0,
    val enemyDivineSense: Int = 60,
    val avatarTurns: Int = 0,
    val onVictoryTag: String? = null,
    val vulnerableTurns: Int = 0,
    val dualGodPhase2Triggered: Boolean = false,
    val genesisPhase2Triggered: Boolean = false
)

data class PendingRingDrop(
    val years: Int,
    val element: ElementType,
    val secondaryElement: ElementType?,
    val sourceBeast: String,
    val skill: SpiritSkill,
    val bonusSkill: SpiritSkill?,
    val isSacrifice: Boolean = false
)

enum class EventTone(val label: String) {
    FORTUNE("奇缘天降"),
    MYSTERY("命运迷雾"),
    CALAMITY("突发灾厄"),
    AMBUSH("致命伏击")
}

data class DungeonEventOption(
    val id: String,
    val label: String,
    val previewEffect: String,
    val isRisky: Boolean = false
)

data class DungeonEvent(
    val id: String,
    val title: String,
    val description: String,
    val badge: String,
    val options: List<DungeonEventOption>,
    val tone: EventTone = EventTone.FORTUNE,
    val flavorQuote: String = "",
    val isForcedFate: Boolean = false
)

data class MerchantItem(
    val id: String,
    val name: String,
    val description: String,
    val cost: Int,
    val type: String, // POTION, HERB_LIMIT, BONE, RING_POLISH
    val purchased: Boolean = false
)

data class ReincarnationTalents(
    val divinityPoints: Int = 0,
    val totalGodAscensions: Int = 0,
    val innateBoostLv: Int = 0,       // +1 starting innate power per lv (max 3)
    val safeLimitLv: Int = 0,         // +15% ring absorption limit per lv (max 5)
    val startingGoldLv: Int = 0,      // +120 starting gold per lv, +1 potion per 2 lv (max 5)
    val gearResonanceLv: Int = 0,     // +6% all spirit ring skill damage per lv (max 5)
    val critMasteryLv: Int = 0,       // +3.5% crit chance & +8% crit dmg per lv (max 5)
    val elemAffinityLv: Int = 0,      // +4% same-element resonance & +6% burn/poison DoT per lv (max 5)
    val armorBreakLv: Int = 0,        // +3% extra armor pen & +10% shield-break dmg per lv (max 5)
    val soulPoolLv: Int = 0,          // +6% maxMp & +1.5% maxMp basic-attack regen per lv (max 5)
    val spiritCostCtrlLv: Int = 0,    // -4% ring skill MP cost per lv (max 4, up to -16%)
    val ironBodyLv: Int = 0,          // +6% maxHp, +5% DEF, +3% maxHp opening combat shield per lv (max 5)
    val agilityStepLv: Int = 0,       // +2 SPD, +2% dodge, +2% faster-than-enemy crit per lv (max 5)
    val fortuneHunterLv: Int = 0      // +8% EXP & heritage years, +5% elite bone drop, +6% bone years per lv (max 5)
) {
    companion object {
        fun upgradeCost(currentLevel: Int): Int = when (currentLevel) {
            0, 1 -> 3
            2, 3 -> 4
            else -> 5
        }
    }
}

data class PlayerState(
    val martialSoulId: String = "blue_silver_grass",
    val difficulty: GameDifficulty = GameDifficulty.NORMAL,
    val isEvolved: Boolean = false,
    val twinSoulId: String? = null,
    val usingTwinSoul: Boolean = false,
    val innatePower: Int = 9,
    val level: Int = 1,
    val exp: Int = 0,
    val maxHp: Int = 180,
    val hp: Int = 180,
    val maxMp: Int = 100,
    val mp: Int = 100,
    val baseAtk: Int = 24,
    val baseDef: Int = 14,
    val baseSpd: Int = 16,
    val baseCrit: Float = 0.12f,
    val shield: Int = 0,
    val gold: Int = 120,
    val potions: Int = 3,
    val rings: List<SpiritRing> = emptyList(),
    val twinRings: List<SpiritRing> = emptyList(),
    val bones: Map<BoneSlot, SpiritBone> = emptyMap(),
    val externalBone: ExternalBone? = null,
    val soulGuides: Map<SoulGuideSlot, SoulGuide> = emptyMap(),
    val craftForgePity: Int = 0,
    val craftLegendaryPity: Int = 0,
    val heritageYears: Int = 0,            // 20% of overwritten rings
    val absorbLimitBonusPct: Float = 0f,   // From Grandmaster / Herbs / Reincarnation
    val iceFireHarmonized: Boolean = false,// Unlocked at Ice-Fire Yin Yang Well
    val backlashPenaltyPct: Float = 0f,    // Recoverable at campfire
    val currentStageIndex: Int = 0,        // 0..6 (7 Grand Chapters)
    val elitesSlain: Int = 0,
    val bossesSlain: Int = 0,
    val godTrialPath: GodTrialPath? = null,
    val godTrialStage: Int = 0,            // 0..9
    val ascendedGodKing: Boolean = false,
    val phoenixRebirthUsed: Boolean = false,
    val seenEventIds: Set<String> = emptySet(),
    val defeatedStoryRivals: Set<String> = emptySet(),
    val spiritTool: SpiritTool? = null,
    val hiddenWeapons: Int = 0,
    val godhood: GodhoodState = GodhoodState(),
    val endlessBestClimb: Int = 0,
    val endlessBestApex: Int = 0,
    val slaughterDomainUnlocked: Boolean = false
) {
    val activeRings: List<SpiritRing>
        get() = if (usingTwinSoul && twinSoulId != null) {
            val innateGodRing = rings.firstOrNull { it.isGodRing }
            if (innateGodRing != null && twinRings.none { it.isGodRing }) twinRings + innateGodRing else twinRings
        } else {
            rings
        }

    val mortalRingsCount: Int
        get() = rings.count { !it.isGodRing }

    val activeMortalRingsCount: Int
        get() = activeRings.count { !it.isGodRing }

    val godRing: SpiritRing?
        get() = rings.firstOrNull { it.isGodRing } ?: twinRings.firstOrNull { it.isGodRing }

    val activeSoulId: String
        get() = if (usingTwinSoul && twinSoulId != null) twinSoulId else martialSoulId

    val ownedSkillBaseNames: Set<String>
        get() = activeRings.flatMap { r ->
            listOfNotNull(r.skill.baseName, r.bonusSkill?.baseName)
        }.toSet()

    val expToNextLevel: Int
        get() = 36 + level * 15 + (level / 10) * 22

    /**
     * Strict Douluo Continent canon:
     * 1-9 = 0 rings, 10-19 = max 1 ring, 20-29 = max 2 rings, ..., 90-100 = max 9 mortal rings.
     * The 10th Innate God Ring (isGodRing = true) sits outside mortal slots 0..8.
     */
    val maxUnlockedRingSlots: Int
        get() = (level / 10).coerceAtMost(9)

    /** True only when the currently active martial soul still has an unlocked empty mortal ring slot. */
    val canUnlockNextRingSlot: Boolean
        get() = activeMortalRingsCount < maxUnlockedRingSlots

    val nextBreakthroughLevel: Int?
        get() = if (mortalRingsCount >= 9) null else ((mortalRingsCount + 1) * 10).coerceAtMost(90)

    /**
     * Every 10 levels (10, 20, ..., 90) experience locks until the primary martial soul
     * fills that breakthrough mortal ring slot. Switching to twin soul does not falsely lock level.
     */
    val isLevelLocked: Boolean
        get() = level in 10..90 && level % 10 == 0 && mortalRingsCount < (level / 10)

    val requiredRingSlotForBreakthrough: Int
        get() = ((level / 10) - 1).coerceAtLeast(0)

    val realmTitle: String
        get() = when {
            godhood.unlocked && godhood.divineRank != DivineRank.MORTAL -> {
                if (godhood.divineRank == DivineRank.SUPREME_GOD_KING) "至高创世神王"
                else "${godhood.primaryPosition.displayName}·${godhood.divineRank.badge}"
            }
            ascendedGodKing -> "至高神王"
            level >= 100 -> godTrialPath?.godTitle ?: "百级神祇"
            level >= 99 -> "极限斗罗"
            level >= 95 -> "超级斗罗"
            level >= 91 -> "封号斗罗"
            level >= 81 -> "魂斗罗"
            level >= 71 -> "魂圣"
            level >= 61 -> "魂帝"
            level >= 51 -> "魂王"
            level >= 41 -> "魂宗"
            level >= 31 -> "魂尊"
            level >= 21 -> "大魂师"
            level >= 11 -> "魂师"
            else -> "魂士"
        }

    /** Gentle body-fortitude multiplier that scales with level without breaking Grandmaster Theory. */
    val levelLimitMultiplier: Float
        get() = 1f + (level - 10).coerceAtLeast(0) * 0.008f + (level / 10) * 0.05f

    /**
     * Grandmaster Yu Xiaogang's Ring Absorption Limit Theory:
     * Slot 1: 423y, Slot 2: 764y, Slot 3: 1,760y, Slot 4: 5,000y, Slot 5: 12,000y,
     * Slot 6: 25,000y, Slot 7: 50,000y, Slot 8: 85,000y, Slot 9: 100,000y.
     */
    fun safeAbsorptionLimit(ringSlotIndex: Int): Int {
        val baseCurve = when (ringSlotIndex) {
            0 -> 423
            1 -> 764
            2 -> 1_760
            3 -> 5_000
            4 -> 12_000
            5 -> 25_000
            6 -> 50_000
            7 -> 85_000
            else -> 100_000
        }
        val innateMult = 1f + (innatePower - 7).coerceAtLeast(0) * 0.08f
        val spiritEyesBonus = if (activeSoulId == "spirit_eyes") 0.18f else 0f
        val heritageMult = 1f + (heritageYears / 60_000f).coerceAtMost(0.80f)
        val totalMult = levelLimitMultiplier * innateMult * heritageMult * (1f + absorbLimitBonusPct + spiritEyesBonus)
        return (baseCurve * totalMult).toInt().coerceAtLeast(200)
    }
}

enum class GameScreen {
    TITLE,
    AWAKENING,
    DUNGEON_HUB,
    COMBAT,
    EVENT,
    CAMPFIRE,
    MERCHANT,
    SPIRIT_SPRING,
    HUNTING_GROUND,
    RING_ABSORB,
    GOD_TRIAL_SELECT,
    DIVINE_REALM,
    ENDLESS_HUB,
    ENDLESS_BLESSING,
    LEADERBOARD,
    VICTORY_GOD_KING,
    DEFEAT,
    REINCARNATION
}

enum class HubTab {
    DUNGEON,
    RINGS,
    BONES,
    CRAFTSMAN,
    CODEX
}
