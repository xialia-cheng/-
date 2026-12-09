package com.example.data

import com.example.model.*
import kotlin.random.Random

/**
 * Modular catalog of 60 unique Douluo Spirit Ring Skills (6 per element, zero duplicates!)
 * and 22 richly written Random, Mystery, Calamity, and Ambush Events.
 */
object GameEventsAndSkills {

    private data class SkillTemplate(
        val baseName: String,
        val desc: String,
        val mult: Float,
        val effect: SkillEffectType,
        val hitCount: Int = 1,
        val statusChance: Float = 0f,
        val shieldPct: Float = 0f,
        val healPct: Float = 0f,
        val armorPenPct: Float = 0f
    )

    private val skillCatalog: Map<ElementType, List<SkillTemplate>> = mapOf(
        ElementType.GRASS to listOf(
            SkillTemplate("蓝银缠绕", "无数青藤破土盘卷，束缚敌躯并汲取精气", 1.24f, SkillEffectType.DRAIN_VAMP, statusChance = 0.36f, healPct = 0.16f),
            SkillTemplate("寄生毒种", "暗植蓝银种子入敌经脉，引爆剧毒并掠夺生机", 1.20f, SkillEffectType.POISON_BLAST, statusChance = 0.72f, healPct = 0.11f),
            SkillTemplate("蛛网束缚", "青金藤网遮天蔽日，强力禁锢敌方并封锁攻势", 1.28f, SkillEffectType.DRAIN_VAMP, statusChance = 0.48f, healPct = 0.13f),
            SkillTemplate("蓝银囚笼", "化藤为牢构筑坚壁，攻守兼备并汲取回元", 1.32f, SkillEffectType.SHIELD_SLAM, statusChance = 0.30f, shieldPct = 0.14f, healPct = 0.09f),
            SkillTemplate("森罗万象刺", "千道荆棘连环穿刺，3段猛攻锐不可当", 0.50f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.12f),
            SkillTemplate("蓝银霸王枪", "凝聚皇者血脉化作贯日木枪，贯穿破防且回血", 1.56f, SkillEffectType.DRAIN_VAMP, statusChance = 0.42f, healPct = 0.20f, armorPenPct = 0.25f)
        ),
        ElementType.EARTH to listOf(
            SkillTemplate("泰坦苍穹破", "借山岳重势一拳砸落，凝聚岩盾并震晕强敌", 1.28f, SkillEffectType.SHIELD_SLAM, statusChance = 0.30f, shieldPct = 0.15f),
            SkillTemplate("重力泥沼", "十倍重力领域压垮敌骨，强力碎甲并施加禁锢", 1.34f, SkillEffectType.ARMOR_SHRED, statusChance = 0.62f, armorPenPct = 0.26f),
            SkillTemplate("磐石裂空阵", "引动地脉升起厚重岩甲，同时反震压碎敌防", 1.22f, SkillEffectType.SHIELD_SLAM, statusChance = 0.26f, shieldPct = 0.20f),
            SkillTemplate("地动山摇击", "双拳震裂大地引发2段余波重击，势若奔雷", 0.73f, SkillEffectType.MULTI_HIT, hitCount = 2, shieldPct = 0.10f),
            SkillTemplate("星陨崩山印", "召落厚土陨石轰击敌阵，穿甲打击并筑盾", 1.48f, SkillEffectType.SHIELD_SLAM, statusChance = 0.35f, shieldPct = 0.16f, armorPenPct = 0.28f),
            SkillTemplate("大地重力崩灭", "泰坦真身倾压天地，摧枯拉朽并凝结铁壁岩盾", 1.60f, SkillEffectType.SHIELD_SLAM, statusChance = 0.40f, shieldPct = 0.20f, armorPenPct = 0.24f)
        ),
        ElementType.FIRE to listOf(
            SkillTemplate("凤凰火线", "炽白邪火如长龙吐息，引燃烈焰持续灼烧", 1.34f, SkillEffectType.BURN_STRIKE, statusChance = 0.74f),
            SkillTemplate("凤翼天翔", "烈焰双翼振起三道火浪，3段疾火焚敌", 0.51f, SkillEffectType.MULTI_HIT, hitCount = 3, statusChance = 0.38f),
            SkillTemplate("凤凰啸天击", "九天赤焰坠落轰爆，高额爆发并叠加深层灼烧", 1.50f, SkillEffectType.BURN_STRIKE, statusChance = 0.78f, armorPenPct = 0.18f),
            SkillTemplate("赤莲业火阵", "红莲业火焚烧敌防，熔穿护甲并引发焦灼", 1.42f, SkillEffectType.ARMOR_SHRED, statusChance = 0.68f, armorPenPct = 0.30f),
            SkillTemplate("阳炎爆裂斩", "聚火为刃劈斩而下，烈焰噬骨并护体生盾", 1.46f, SkillEffectType.BURN_STRIKE, statusChance = 0.75f, shieldPct = 0.10f),
            SkillTemplate("烈焰焚天爆", "十首火凤焚尽八荒，毁天灭地的终极炎爆", 1.64f, SkillEffectType.BURN_STRIKE, statusChance = 0.78f, armorPenPct = 0.25f)
        ),
        ElementType.ICE to listOf(
            SkillTemplate("冰帝之鳌", "极寒碧钳骤然斩落，高概率冰封敌方跳过回合", 1.30f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.42f, armorPenPct = 0.18f),
            SkillTemplate("极寒冰锥雨", "漫天霜晶化作3道寒锥连射，刺骨透寒", 0.51f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.16f),
            SkillTemplate("霜华凝盾破", "玄冰凝成琉璃冰甲抵御反击，同时冻结对手", 1.26f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.45f, shieldPct = 0.15f),
            SkillTemplate("冰封千里诀", "极北寒潮席卷战场，强力极寒冻结打击", 1.38f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.52f, armorPenPct = 0.22f),
            SkillTemplate("雪舞耀阳斩", "漫天飞雪暗藏凛冽剑意，碎甲重创并封寒", 1.48f, SkillEffectType.ARMOR_SHRED, statusChance = 0.62f, armorPenPct = 0.34f),
            SkillTemplate("极北永冻斩", "极致之冰斩断时间流动，高穿甲并强力冰封", 1.62f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.56f, armorPenPct = 0.28f)
        ),
        ElementType.THUNDER to listOf(
            SkillTemplate("雷霆万钧", "锯齿紫电如巨龙倾泻，高暴击且麻痹眩晕", 1.40f, SkillEffectType.STUN_THUNDER, statusChance = 0.38f, armorPenPct = 0.22f),
            SkillTemplate("雷霆龙爪", "电弧萦绕双爪连续2段撕裂，穿透护甲", 0.74f, SkillEffectType.MULTI_HIT, hitCount = 2, armorPenPct = 0.24f),
            SkillTemplate("紫电天罚", "召引九霄劫雷劈落敌顶，强力震晕并碎甲", 1.50f, SkillEffectType.STUN_THUNDER, statusChance = 0.44f, armorPenPct = 0.25f),
            SkillTemplate("狂雷裂地网", "地脉电流交织成网，麻痹敌方经脉并生盾", 1.34f, SkillEffectType.STUN_THUNDER, statusChance = 0.50f, shieldPct = 0.10f),
            SkillTemplate("极电奔雷闪", "身化雷光三瞬连斩，令强敌无从闪躲", 0.53f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.18f),
            SkillTemplate("九霄神雷链", "苍穹神雷连环降世，麻痹绝杀并无视高额防御", 1.63f, SkillEffectType.STUN_THUNDER, statusChance = 0.48f, armorPenPct = 0.32f)
        ),
        ElementType.WIND to listOf(
            SkillTemplate("疾风三连刃", "极速青色风刃3段连斩，每一击皆可独立暴击", 0.52f, SkillEffectType.MULTI_HIT, hitCount = 3),
            SkillTemplate("青鸾裂空刺", "化作流风瞬息破防，高额穿甲一击毙命", 1.44f, SkillEffectType.ARMOR_SHRED, statusChance = 0.62f, armorPenPct = 0.32f),
            SkillTemplate("骤雨狂风舞", "四道疾风残影连绵斩击，迅雷不及掩耳", 0.41f, SkillEffectType.MULTI_HIT, hitCount = 4),
            SkillTemplate("巽风护体斩", "乘风御气凝结风壁，灵动斩敌且回复护盾", 1.32f, SkillEffectType.SHIELD_SLAM, statusChance = 0.24f, shieldPct = 0.15f),
            SkillTemplate("扶摇九天破", "借九霄罡风俯冲绝杀，撕裂护甲并重创强敌", 1.52f, SkillEffectType.ARMOR_SHRED, statusChance = 0.66f, armorPenPct = 0.34f),
            SkillTemplate("飓风千羽斩", "漫天风羽化作暴风剑阵，4段极致连击", 0.44f, SkillEffectType.MULTI_HIT, hitCount = 4, armorPenPct = 0.18f)
        ),
        ElementType.METAL to listOf(
            SkillTemplate("乱披风重锤", "借势蓄力刚猛一砸，高穿甲并强力破甲", 1.48f, SkillEffectType.ARMOR_SHRED, statusChance = 0.68f, armorPenPct = 0.36f),
            SkillTemplate("七杀剑气斩", "凌厉剑芒直劈中宫，两段金锐连斩破铁如泥", 0.77f, SkillEffectType.MULTI_HIT, hitCount = 2, armorPenPct = 0.28f),
            SkillTemplate("庚金破军枪", "锐金枪意洞穿重甲，造成巨额破甲伤害", 1.56f, SkillEffectType.ARMOR_SHRED, statusChance = 0.72f, armorPenPct = 0.42f),
            SkillTemplate("剑道尘心诀", "万剑归宗化作3道剑影齐发，锐气逼人", 0.54f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.24f),
            SkillTemplate("玄铁镇魂砸", "重器沉击震荡敌魂，兼备破甲与护体罡气", 1.42f, SkillEffectType.SHIELD_SLAM, statusChance = 0.32f, shieldPct = 0.14f, armorPenPct = 0.30f),
            SkillTemplate("大须弥破甲斩", "昊天秘传霸道绝伦，高额穿甲彻底碎甲", 1.65f, SkillEffectType.ARMOR_SHRED, statusChance = 0.76f, armorPenPct = 0.45f)
        ),
        ElementType.POISON to listOf(
            SkillTemplate("碧磷紫毒阵", "释放浓郁碧磷紫雾，附加3层剧毒蚀骨真伤", 1.18f, SkillEffectType.POISON_BLAST, statusChance = 0.78f),
            SkillTemplate("幽冥蚀骨牙", "毒牙突袭注入腐血剧毒，同步吸取敌方生机", 1.28f, SkillEffectType.DRAIN_VAMP, statusChance = 0.68f, healPct = 0.15f),
            SkillTemplate("美杜莎凝望", "碧绿蛇瞳摄魂夺魄，毒蚀敌防并施加诅咒", 1.34f, SkillEffectType.CURSE_SIPHON, statusChance = 0.64f, armorPenPct = 0.24f),
            SkillTemplate("千蛛腐心雾", "两段毒浪连绵侵袭，令高防Boss寸步难行", 0.70f, SkillEffectType.MULTI_HIT, hitCount = 2, statusChance = 0.72f),
            SkillTemplate("九幽毒龙咬", "剧毒凝聚龙首噬敌，剧毒爆发并腐蚀护甲", 1.44f, SkillEffectType.POISON_BLAST, statusChance = 0.78f, armorPenPct = 0.28f),
            SkillTemplate("万毒蚀心爆", "引爆天地奇毒，倾泻恐怖剧毒与毁灭蚀伤", 1.56f, SkillEffectType.POISON_BLAST, statusChance = 0.78f, armorPenPct = 0.32f)
        ),
        ElementType.LIGHT to listOf(
            SkillTemplate("天使圣光斩", "沐浴金色圣芒斩落，净化异常并回复盾血", 1.36f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.40f, shieldPct = 0.12f, healPct = 0.10f),
            SkillTemplate("炽阳圣剑诀", "凝聚太阳真火铸成圣剑，破防并净化邪祟", 1.48f, SkillEffectType.ARMOR_SHRED, statusChance = 0.62f, armorPenPct = 0.32f, healPct = 0.08f),
            SkillTemplate("圣辉羽刃舞", "六翼震落三道圣光羽刃，连斩妖邪", 0.52f, SkillEffectType.MULTI_HIT, hitCount = 3, healPct = 0.06f),
            SkillTemplate("天使守护域", "降下神圣结界赋予厚盾回血，并以圣光反击", 1.26f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.36f, shieldPct = 0.18f, healPct = 0.13f),
            SkillTemplate("九宝琉璃耀", "七彩圣辉洞穿苍穹，高穿甲并强效回复魂体", 1.46f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.46f, armorPenPct = 0.26f, healPct = 0.12f),
            SkillTemplate("太阳神圣裁决", "唤来神界圣炎审判万物，涤荡乾坤并回元", 1.62f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.54f, shieldPct = 0.15f, healPct = 0.15f, armorPenPct = 0.28f)
        ),
        ElementType.DARK to listOf(
            SkillTemplate("灵魂冲击", "凝练无形精神利锥刺入识海，诅咒降攻并窃魂", 1.38f, SkillEffectType.CURSE_SIPHON, statusChance = 0.52f, armorPenPct = 0.26f),
            SkillTemplate("幽冥影分身", "暗影鬼魅分化3道利爪瞬袭，暴击致命", 0.53f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.20f),
            SkillTemplate("噬魂暗渊爪", "漆黑魔爪撕裂敌魂，剧烈吸血并施加虚弱", 1.34f, SkillEffectType.DRAIN_VAMP, statusChance = 0.46f, healPct = 0.18f),
            SkillTemplate("精神干扰波", "扭曲敌方神智令其陷入混乱，破防并窃取魂力", 1.32f, SkillEffectType.CURSE_SIPHON, statusChance = 0.65f, armorPenPct = 0.28f),
            SkillTemplate("修罗血月斩", "引动深渊杀气化作血刃，高穿甲斩杀强敌", 1.54f, SkillEffectType.ARMOR_SHRED, statusChance = 0.66f, armorPenPct = 0.38f),
            SkillTemplate("幽冥百爪斩", "暗影终极杀招倾泻而出，诅咒窃魂一击破苍穹", 1.64f, SkillEffectType.CURSE_SIPHON, statusChance = 0.68f, armorPenPct = 0.35f)
        )
    )

    /**
     * Generates a spirit skill for [element] while strictly avoiding any skill whose [SpiritSkill.baseName]
     * is already present in [excludeBaseNames]. Guarantees zero duplicate ring skills!
     */
    fun generateUniqueSkillForElement(
        element: ElementType,
        years: Int,
        slotIndex: Int,
        isBonus: Boolean = false,
        excludeBaseNames: Set<String> = emptySet(),
        avoidEffectType: SkillEffectType? = null
    ): SpiritSkill {
        val tier = RingTier.fromYears(years)
        val slotStep = when (tier) {
            RingTier.TEN_YEAR -> 4
            RingTier.HUNDRED_YEAR -> 6
            RingTier.THOUSAND_YEAR -> 10
            RingTier.TEN_THOUSAND_YEAR -> 18
            RingTier.HUNDRED_THOUSAND_YEAR -> 30
            RingTier.MILLION_YEAR -> 45
            RingTier.GOD_RING -> 38
        }
        val mp = (tier.baseMpCost + slotIndex.coerceAtMost(9) * slotStep).let {
            if (isBonus) (it * 0.85f).toInt() else it
        }

        val prefix = when (tier) {
            RingTier.TEN_YEAR -> "初阶"
            RingTier.HUNDRED_YEAR -> "百炼"
            RingTier.THOUSAND_YEAR -> "千机"
            RingTier.TEN_THOUSAND_YEAR -> "万劫"
            RingTier.HUNDRED_THOUSAND_YEAR -> "绝世"
            RingTier.MILLION_YEAR -> "百万"
            RingTier.GOD_RING -> "神赐"
        }

        val candidates = skillCatalog[element].orEmpty()
        val unowned = candidates.filter { it.baseName !in excludeBaseNames }
        val complementary = if (avoidEffectType != null) {
            unowned.filter { it.effect != avoidEffectType }
        } else emptyList()
        var actualElement = element
        val chosen = when {
            complementary.isNotEmpty() -> {
                if (isBonus || years >= 100_000) complementary.takeLast(2).random() else complementary.random()
            }
            unowned.isNotEmpty() -> {
                if (isBonus || years >= 100_000) {
                    unowned.takeLast(2).random()
                } else {
                    val pool = if (slotIndex <= 1 && unowned.size > 3) unowned.take(3) else unowned
                    pool.random()
                }
            }
            else -> {
                val fallbackElem = ElementType.entries.shuffled().firstOrNull { e ->
                    skillCatalog[e].orEmpty().any { it.baseName !in excludeBaseNames && (avoidEffectType == null || it.effect != avoidEffectType) }
                } ?: ElementType.entries.shuffled().firstOrNull { e ->
                    skillCatalog[e].orEmpty().any { it.baseName !in excludeBaseNames }
                } ?: element
                actualElement = fallbackElem
                val fallbackPool = skillCatalog[fallbackElem].orEmpty().filter { it.baseName !in excludeBaseNames }
                fallbackPool.randomOrNull() ?: candidates.random()
            }
        }

        val displayName = if (isBonus || tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal) {
            chosen.baseName
        } else {
            "${prefix}${chosen.baseName}"
        }
        val uid = "sk_${actualElement.name}_${slotIndex}_${years}_${if (isBonus) "b" else "a"}_${Random.nextInt(1000, 9999)}"

        // Calibrated tier scaling on secondary effects (extraArmorPen is applied once in CombatEngine)
        val scaledHitCount = if (chosen.effect == SkillEffectType.MULTI_HIT &&
            tier.ordinal >= RingTier.TEN_THOUSAND_YEAR.ordinal &&
            chosen.hitCount <= 3
        ) {
            chosen.hitCount + 1
        } else {
            chosen.hitCount
        }
        val effectiveMult = if (chosen.effect == SkillEffectType.MULTI_HIT && scaledHitCount * chosen.mult > 1.78f) {
            (1.78f / scaledHitCount.coerceAtLeast(1)).coerceAtLeast(0.32f)
        } else {
            chosen.mult
        }
        val scaledStatus = if (chosen.statusChance > 0f) {
            (chosen.statusChance + tier.extraStatusChance).coerceAtMost(0.78f)
        } else 0f
        val scaledShield = (chosen.shieldPct * tier.effectScale).coerceAtMost(0.36f)
        val scaledHeal = (chosen.healPct * tier.effectScale).coerceAtMost(0.30f)
        val scaledArmorPen = chosen.armorPenPct.coerceAtMost(0.55f)

        return SpiritSkill(
            id = uid,
            name = displayName,
            description = chosen.desc,
            element = actualElement,
            multiplier = effectiveMult, // Tier power leap is applied cleanly via CombatEngine.ringYearPowerMultiplier
            mpCost = mp,
            effectType = chosen.effect,
            hitCount = scaledHitCount,
            statusChance = scaledStatus,
            shieldPct = scaledShield,
            healPct = scaledHeal,
            armorPenPct = scaledArmorPen,
            baseName = chosen.baseName
        )
    }

    /**
     * Unified canon 7th Spirit Ring skill: 「武魂真身」.
     * Consumes cast turn to deal an immediate 1.15× Avatar shockwave + tier-scaled Avatar shield,
     * and grants 2 full subsequent turns of +50% all attributes & -15% same-element MP cost.
     */
    fun createMartialSoulAvatarSkill(
        element: ElementType,
        years: Int,
        soulName: String = ""
    ): SpiritSkill {
        val tier = RingTier.fromYears(years)
        val tierTag = when (tier) {
            RingTier.GOD_RING -> "神赐"
            RingTier.MILLION_YEAR -> "百万年"
            RingTier.HUNDRED_THOUSAND_YEAR -> "十万年"
            RingTier.TEN_THOUSAND_YEAR -> "万年"
            RingTier.THOUSAND_YEAR -> "千年"
            RingTier.HUNDRED_YEAR -> "百年"
            RingTier.TEN_YEAR -> "初阶"
        }
        val slotStep = when (tier) {
            RingTier.TEN_YEAR -> 4
            RingTier.HUNDRED_YEAR -> 6
            RingTier.THOUSAND_YEAR -> 10
            RingTier.TEN_THOUSAND_YEAR -> 18
            RingTier.HUNDRED_THOUSAND_YEAR -> 30
            RingTier.MILLION_YEAR -> 45
            RingTier.GOD_RING -> 38
        }
        val mp = tier.baseMpCost + 6 * slotStep
        val avatarShield = when {
            years >= 1_000_000 -> 0.26f
            years >= 100_000 -> 0.22f
            else -> 0.16f
        }
        val soulPrefix = if (soulName.isNotBlank()) "【$soulName】" else "本命"
        return SpiritSkill(
            id = "sk_avatar_${element.name}_${years}_${Random.nextInt(1000, 9999)}",
            name = "$tierTag·武魂真身",
            description = "解放$soulPrefix 第七魂环终极真身：瞬发1.15倍真身威压波并凝结护盾，随后2回合全属性+50%、同系魂技耗蓝-15%",
            element = element,
            multiplier = 1.15f,
            mpCost = mp,
            effectType = SkillEffectType.MARTIAL_SOUL_AVATAR,
            hitCount = 1,
            statusChance = 0f,
            shieldPct = avatarShield,
            healPct = 0f,
            armorPenPct = if (years >= 100_000) 0.22f else 0.15f,
            baseName = "武魂真身"
        )
    }

    /** Refreshes skill tier prefix, MP cost, and Avatar scaling after nurturing or 1M sublimation. */
    fun refreshSkillForRingYears(
        skill: SpiritSkill,
        years: Int,
        slotIndex: Int = 0,
        isBonus: Boolean = false
    ): SpiritSkill {
        val tier = RingTier.fromYears(years)
        val slotStep = when (tier) {
            RingTier.TEN_YEAR -> 4
            RingTier.HUNDRED_YEAR -> 6
            RingTier.THOUSAND_YEAR -> 10
            RingTier.TEN_THOUSAND_YEAR -> 18
            RingTier.HUNDRED_THOUSAND_YEAR -> 30
            RingTier.MILLION_YEAR -> 45
            RingTier.GOD_RING -> 38
        }
        val mp = (tier.baseMpCost + slotIndex.coerceAtMost(9) * slotStep).let { if (isBonus) (it * 0.85f).toInt() else it }
        if (skill.effectType == SkillEffectType.MARTIAL_SOUL_AVATAR) {
            val tierTag = when (tier) {
                RingTier.GOD_RING -> "神赐"
                RingTier.MILLION_YEAR -> "百万年"
                RingTier.HUNDRED_THOUSAND_YEAR -> "十万年"
                RingTier.TEN_THOUSAND_YEAR -> "万年"
                RingTier.THOUSAND_YEAR -> "千年"
                RingTier.HUNDRED_YEAR -> "百年"
                RingTier.TEN_YEAR -> "初阶"
            }
            val avatarShield = when {
                years >= 1_000_000 -> 0.26f
                years >= 100_000 -> 0.22f
                else -> 0.16f
            }
            return skill.copy(
                name = "$tierTag·武魂真身",
                mpCost = mp,
                shieldPct = avatarShield,
                armorPenPct = if (years >= 100_000) 0.22f else 0.15f
            )
        }
        val prefix = when (tier) {
            RingTier.TEN_YEAR -> "初阶"
            RingTier.HUNDRED_YEAR -> "百炼"
            RingTier.THOUSAND_YEAR -> "千机"
            RingTier.TEN_THOUSAND_YEAR -> "万劫"
            RingTier.HUNDRED_THOUSAND_YEAR -> "绝世"
            RingTier.MILLION_YEAR -> "百万"
            RingTier.GOD_RING -> "神赐"
        }
        val nextName = if (isBonus || tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal) {
            skill.baseName
        } else {
            "${prefix}${skill.baseName}"
        }
        val tpl = skillCatalog[skill.element].orEmpty().firstOrNull { it.baseName == skill.baseName }
        return if (tpl != null) {
            skill.copy(
                name = nextName,
                mpCost = mp,
                statusChance = if (tpl.statusChance > 0f) (tpl.statusChance + tier.extraStatusChance).coerceAtMost(0.78f) else skill.statusChance,
                shieldPct = (tpl.shieldPct * tier.effectScale).coerceAtMost(0.36f),
                healPct = (tpl.healPct * tier.effectScale).coerceAtMost(0.30f)
            )
        } else {
            skill.copy(name = nextName, mpCost = mp)
        }
    }

    /**
     * Guarantees every 100k-year (and 1M-year) ring possesses two distinct, complementary spirit skills,
     * and harmonizes slot 6 (7th ring) to activeSoulElement + Martial Soul Avatar when provided.
     */
    fun ensureDualSkillForRing(
        ring: SpiritRing,
        excludeBaseNames: Set<String> = emptySet(),
        activeSoulElement: ElementType? = null,
        activeSoulName: String = ""
    ): SpiritRing {
        var r = ring
        if (r.slotIndex == 6 && activeSoulElement != null) {
            val keepSec = r.secondaryElement ?: r.element.takeIf { it != activeSoulElement && r.years >= 100_000 }
            val avatarSkill = if (r.skill.effectType == SkillEffectType.MARTIAL_SOUL_AVATAR && r.skill.element == activeSoulElement) {
                refreshSkillForRingYears(r.skill, r.years, 6, false)
            } else {
                createMartialSoulAvatarSkill(activeSoulElement, r.years, activeSoulName)
            }
            r = r.copy(
                element = activeSoulElement,
                secondaryElement = keepSec?.takeIf { it != activeSoulElement },
                skill = avatarSkill
            )
        } else {
            r = r.copy(skill = refreshSkillForRingYears(r.skill, r.years, r.slotIndex, false))
        }
        r.bonusSkill?.let { b ->
            r = r.copy(bonusSkill = refreshSkillForRingYears(b, r.years, r.slotIndex, true))
        }
        if (r.years < 100_000 || r.bonusSkill != null) return r
        val second = generateUniqueSkillForElement(
            element = r.secondaryElement ?: r.element,
            years = r.years,
            slotIndex = r.slotIndex,
            isBonus = true,
            excludeBaseNames = excludeBaseNames + r.skill.baseName,
            avoidEffectType = r.skill.effectType
        )
        return r.copy(bonusSkill = second)
    }

    fun ensureCanonSeventhRingAndDualSkills(
        rings: List<SpiritRing>,
        activeSoulElement: ElementType? = null,
        activeSoulName: String = ""
    ): List<SpiritRing> {
        val used = rings.flatMap { listOfNotNull(it.skill.baseName, it.bonusSkill?.baseName) }.toMutableSet()
        return rings.map { ring ->
            ensureDualSkillForRing(
                ring = ring,
                excludeBaseNames = used,
                activeSoulElement = activeSoulElement,
                activeSoulName = activeSoulName
            ).also { migrated ->
                used += migrated.skill.baseName
                migrated.bonusSkill?.let { used += it.baseName }
            }
        }
    }

    /**
     * Generates richly written random events with a 50% / 50% negative-vs-positive balance,
     * bottleneck-exclusive ring-hunting encounters, and deduplication via [PlayerState.seenEventIds].
     */
    fun generateRandomEvent(
        stageIndex: Int,
        player: PlayerState,
        forceSudden: Boolean = false
    ): DungeonEvent {
        fun pickUnseen(pool: List<DungeonEvent>): DungeonEvent {
            val unseen = pool.filter { it.id !in player.seenEventIds }
            return (if (unseen.isNotEmpty()) unseen else pool).random()
        }

        // Bottleneck-exclusive hunting encounters have a 35% chance on non-forced events
        if (!forceSudden && (player.isLevelLocked || player.canUnlockNextRingSlot) && Random.nextFloat() < 0.35f) {
            return pickUnseen(buildBottleneckEvents(stageIndex, player))
        }

        val negativePool = buildNegativeEvents(stageIndex)
        val positivePool = buildPositiveEvents(stageIndex, player)
        val negChance = if (forceSudden) (player.difficulty.negEventWeight + 0.15f).coerceAtMost(0.75f) else player.difficulty.negEventWeight
        val isNegative = Random.nextFloat() < negChance
        return pickUnseen(if (isNegative) negativePool else positivePool)
    }

    private fun buildBottleneckEvents(stageIndex: Int, player: PlayerState): List<DungeonEvent> = listOf(
        DungeonEvent(
            id = "bottleneck_wounded_beast",
            title = "重伤高阶魂兽偶遇",
            description = "正值你冲击第${player.activeRings.size + 1}魂环瓶颈之际，前方林隙中竟伏着一只刚经历族群厮杀、气息紊乱的高阶魂兽！",
            badge = "破境 · 猎环",
            tone = EventTone.MYSTERY,
            flavorQuote = "“魂师破境讲究机缘——这正是千载难逢的越级良机！”",
            options = listOf(
                DungeonEventOption("bottleneck_hunt_wounded", "果断出手猎杀破境", "迎战该高阶魂兽（半血开局），胜则直接凝结破境魂环！", isRisky = true),
                DungeonEventOption("bottleneck_spare_wounded", "仁心留情助其包扎", "获赠魂兽遗留底蕴 +${450 + stageIndex * 600}年与少量金魂币")
            )
        ),
        DungeonEvent(
            id = "bottleneck_hunting_squad",
            title = "猎魂小队定向围猎",
            description = "一支经验老道的猎魂佣兵队认出了你的武魂气息，提出只要分润少许金魂币，便带你精准围猎一只本源同属性魂兽。",
            badge = "破境 · 同源",
            tone = EventTone.FORTUNE,
            flavorQuote = "“同属性本源魂环可享 +25% 魂技共鸣，这笔买卖绝不亏！”",
            options = listOf(
                DungeonEventOption("bottleneck_hire_squad", "支付 65 金魂币组队围猎", "立即遭遇与当前武魂同属性的魂兽，胜则凝结本源破境环！"),
                DungeonEventOption("bottleneck_decline_squad", "婉拒同行独自寻觅", "回复 20% 魂力并获得少许修炼经验")
            )
        )
    )

    /** 11 Negative Events (Calamities, Ambushes & Dark Cursed Traps) */
    private fun buildNegativeEvents(stageIndex: Int): List<DungeonEvent> = listOf(
        DungeonEvent(
            id = "poison_miasma_surge",
            title = "毒瘴噬魂潮",
            description = "林谷骤起墨绿毒雾，腐叶之下窜出无数碧磷瘴气！呼吸间魂力经脉如遭针刺，四周退路已被毒潮封死。",
            badge = "灾厄 · 毒瘴",
            tone = EventTone.CALAMITY,
            flavorQuote = "“魂兽未至，毒瘴先蚀骨——这便是猎魂险地的铁律。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("miasma_endure", "运转魂力硬抗突围", "损失14%~22%生命，但磨炼体魄上限+4%", isRisky = false),
                DungeonEventOption("miasma_burn_mp", "燃耗魂力化盾驱散", "消耗40%当前魂力，仅受轻微擦伤", isRisky = false),
                DungeonEventOption("miasma_pill", "服下1根恢复香肠解毒", "消耗1根香肠完全免伤并获得少量经验", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "rogue_bandit_ambush",
            title = "暗影劫魂盗贼团",
            description = "密道两侧骤然亮起三双血色魂环！一群专猎落单魂师的堕落盗贼拦住去路，刀锋直指你的储物魂导器。",
            badge = "伏击 · 劫道",
            tone = EventTone.AMBUSH,
            flavorQuote = "“留下金魂币与魂骨，或者把命留在这片荒林！”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("bandit_fight", "拔武魂迎战杀出重围！", "立即爆发精英伏击战，胜者掠夺双倍金魂币！", isRisky = true),
                DungeonEventOption("bandit_bribe", "丢出金魂币买路脱身", "破财消灾（损失35%金魂币，至少40金），安全离开", isRisky = false),
                DungeonEventOption("bandit_flee", "强行踏风逃遁", "55%概率无伤甩脱，失败将遭暗器背刺损失25%生命", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "meridian_backlash",
            title = "魂力暴走 · 经脉反噬",
            description = "连番激战令你体内尚未彻底炼化的魂环煞气突然冲撞奇经八脉！魂环不受控制地剧烈震颤，喉头涌上一口腥甜。",
            badge = "灾厄 · 反噬",
            tone = EventTone.CALAMITY,
            flavorQuote = "“贪求速成而不固本培元，终会引来魂力反噬。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("backlash_suppress", "盘膝强行镇压煞气", "损失18%生命与30%魂力，避开永久暗伤", isRisky = false),
                DungeonEventOption("backlash_channel", "赌命将煞气导入魂环", "45%概率底蕴+3500年；55%概率遭受重创并叠加8%反噬虚弱", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "blood_stele_curse",
            title = "血月古碑诅咒",
            description = "路旁半埋于焦土中的修罗古碑忽然渗出血光，一道诡异咒印径直没入你的眉心，周围空气温度骤降。",
            badge = "灾厄 · 魔咒",
            tone = EventTone.CALAMITY,
            flavorQuote = "“凡踏足此碑三步之内者，皆须以血或魂偿债。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("curse_bleed", "以精血洗去咒印", "损失20%当前生命，驱散邪咒且获得杀气淬炼（攻击+3）", isRisky = false),
                DungeonEventOption("curse_shatter", "全力一击劈碎血碑", "50%概率夺得古碑藏金；50%概率惊醒守碑凶兽爆发死战！", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "fake_elixir_scam",
            title = "黑市伪药 · 暗算失窃",
            description = "一名兜帽游商趁你歇脚之际递来号称“万年灵露”的玉瓶。甫一开盖，迷魂散便扑面而来，醒来时人影已杳！",
            badge = "灾厄 · 暗算",
            tone = EventTone.CALAMITY,
            flavorQuote = "“斗罗大陆最毒的往往不是曼陀罗蛇，而是人心。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("scam_accept", "咬牙清点损失继续赶路", "失窃25%金魂币且魂力紊乱，怒气化为警觉（经验+少量）", isRisky = false),
                DungeonEventOption("scam_chase", "循着气味追杀黑商", "50%追回双倍赃款；50%中其埋伏损失22%生命与1根香肠", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "sudden_thunder_tribulation",
            title = "天雷突降 · 无妄雷劫",
            description = "晴空毫无征兆地翻涌黑云，一道水桶粗的紫霄狂雷被你体内浓郁的魂环波动牵引，直劈头顶！",
            badge = "灾厄 · 天劫",
            tone = EventTone.CALAMITY,
            flavorQuote = "“逆天越级者，天地亦生嫉妒。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("thunder_dodge", "疾退翻滚避开雷心", "仅受14%余波雷伤，损耗少许魂力", isRisky = false),
                DungeonEventOption("thunder_temper", "引雷淬体硬撼天威", "重伤损失28%生命，但成功蜕变：魂环安全上限+12%、生命上限+18", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "beast_tide_ambush",
            title = "深渊兽潮突袭",
            description = "地面剧烈震颤，远处传来震耳欲聋的兽吼！一只处于狂暴发情期的凶悍精英魂兽撞断古树，红着眼向你猛扑而来！",
            badge = "伏击 · 兽潮",
            tone = EventTone.AMBUSH,
            flavorQuote = "“在星斗大森林里，猎人与猎物的身份只在瞬息之间互换。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("tide_battle", "释放魂环正面死战！", "立即进入精英魂兽伏击战，胜利可凝结高年份魂环！", isRisky = true),
                DungeonEventOption("tide_decoy", "抛掷1根香肠与金魂币诱敌", "消耗1根香肠与30金魂币惊险逃生（不足则被扑伤22%生命）", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "ancient_remnant_seize",
            title = "古神残魂夺舍危机",
            description = "一道破碎的幽暗神念从遗迹裂缝中钻出，妄图侵占你的识海！脑海中万千魔音轰鸣，意识几近涣散。",
            badge = "灾厄 · 夺舍",
            tone = EventTone.CALAMITY,
            flavorQuote = "“好一具绝佳的武魂躯壳……借本座重临世间吧！”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("remnant_resist", "紧守灵台爆发精神反噬", "耗尽50%魂力并损失12%生命，成功震碎残魂获得大量经验", isRisky = false),
                DungeonEventOption("remnant_devour", "冒险反吞残魂记忆", "40%概率全属性暴涨+暴击+4%；60%概率识海受创叠加10%反噬虚弱并掉血25%", isRisky = true)
            )
        ),
        DungeonEvent(
            id = "mystery_bone_gamble",
            title = "鬼市盲盒魂骨贩",
            description = "晦暗巷角蹲着一名蒙面老者，脚边摆着三只封印泥封的石匣。他沙哑笑道：“九十金魂币开一匣，里面可能是万年魂骨，也可能是一窝毒蛊。”",
            badge = "灾厄 · 鬼市",
            tone = EventTone.CALAMITY,
            flavorQuote = "“鬼市规矩：落子无悔，生死由天。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("gamble_open", "掷出90金魂币盲开石匣", "55%开出稀世魂骨；45%中腐骨毒蛊损失22%生命！", isRisky = true),
                DungeonEventOption("gamble_leave", "冷眼转身不贪便宜", "安稳离去，恢复12%魂力", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "blood_contract_dice",
            title = "血色赌魂契约",
            description = "虚空中浮现一具无面虚影，手中托着一枚刻满生与死的漆黑骨骰：“赌上三成鲜血，换一次脱胎换骨的奇迹，可敢一掷？”",
            badge = "灾厄 · 血契",
            tone = EventTone.CALAMITY,
            flavorQuote = "“平庸者求稳，成神者敢与天对赌。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("dice_roll", "割指滴血掷出宿命骨骰", "50%攻击永久+8且获220金魂币；50%失血30%且一无所获！", isRisky = true),
                DungeonEventOption("dice_refuse", "斩断契约幻象", "心志更加坚定，清除4%反噬虚弱", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "fallen_douluo_cave",
            title = "陨落封号斗罗险窟",
            description = "崖壁藤蔓之后竟藏着一具盘坐百年的白骨，骨指上戴着半枚暗淡储物戒，洞顶却悬着随时崩塌的禁制巨石与守墓凶兽！",
            badge = "伏击 · 禁制",
            tone = EventTone.AMBUSH,
            flavorQuote = "“生前九环耀世，身后禁制犹能诛杀贪心之辈。”",
            isForcedFate = true,
            options = listOf(
                DungeonEventOption("cave_loot", "冲入洞内夺取储物戒", "55%获魂骨+160金魂币；45%触发禁制落石重伤25%生命并引发伏击战！", isRisky = true),
                DungeonEventOption("cave_bow", "洞外躬身三拜致敬前辈", "心境澄明：恢复25%生命与魂力，获底蕴+2000年", isRisky = false)
            )
        )
    )

    /** 11 Positive Events (Fortunes, Relics & Enlightenments = 50% of total catalog) */
    private fun buildPositiveEvents(stageIndex: Int, player: PlayerState): List<DungeonEvent> {
        val pool = mutableListOf<DungeonEvent>()

        pool += DungeonEvent(
            id = "ancient_ring_altar",
            title = "荒古魂环祭坛",
            description = "一座布满青苔的远古血石祭坛仍在嗡嗡作响，中央悬浮着一团浓郁的魂力漩涡，正呼唤你上前温养魂环。",
            badge = "奇缘 · 祭坛",
            tone = EventTone.FORTUNE,
            flavorQuote = "“大机缘藏于古迹深处，静心者必有所获。”",
            options = listOf(
                DungeonEventOption("altar_infuse", "探手引流温养最低魂环", "损血12%，最低年限单环 +5%（上限+1,500年）", isRisky = true),
                DungeonEventOption("altar_pray", "汲取外围古战意精魄", "永久攻击+8、防御+5，并回复20%生命与魂力", isRisky = false)
            )
        )

        pool += DungeonEvent(
            id = "mist_stele_insight",
            title = "迷雾残碑参悟",
            description = "浓雾深处矗立着半截剑痕纵横的古碑，上面残缺的口诀暗合魂技运转的至理，隐隐与你的魂环产生共鸣。",
            badge = "奇缘 · 悟道",
            tone = EventTone.FORTUNE,
            flavorQuote = "“一字入魂可破境，静观剑意悟真章。”",
            options = listOf(
                DungeonEventOption("stele_deep", "强行推演残缺剑意", "60%吸收上限+18%且获大量经验；40%走火入魔损失20%生命与35%魂力", isRisky = true),
                DungeonEventOption("stele_copy", "拓印表层文字留待日后", "稳妥获得75金魂币与少量经验", isRisky = false)
            )
        )

        pool += DungeonEvent(
            id = "star_meteor_crater",
            title = "天外星陨魂坑",
            description = "焦黑的陨石坑中心闪耀着一缕炽热星髓，乃是锻造魂环与打磨武魂的绝世天材！",
            badge = "奇缘 · 星髓",
            tone = EventTone.FORTUNE,
            flavorQuote = "“天降神铁，得之可锻绝世环。”",
            options = listOf(
                DungeonEventOption("meteor_grab", "顶着余热强行采掘星髓", "损失16%生命，获得魂环底蕴+1,800年与吸收上限+10%", isRisky = true),
                DungeonEventOption("meteor_cool", "以魂力远程剥离碎屑", "安全获得95金魂币与1根恢复香肠", isRisky = false)
            )
        )

        pool += DungeonEvent(
            id = "grandmaster_theory",
            title = "大师理论指点",
            description = "玉小刚在古松下摊开泛黄的《武魂十大核心竞争力》，目光如炬地审视着你的魂环脉络：“没有废物的武魂，只有未曾破局的魂师。”",
            badge = "奇缘 · 传承",
            tone = EventTone.FORTUNE,
            flavorQuote = "“真正的强者，敢在极限边缘起舞。”",
            options = listOf(
                DungeonEventOption("limit_up", "请教越级吸收法门", "魂环安全吸收上限永久 +20%"),
                DungeonEventOption("exp_up", "演练先天魂力冥想法", "获得丰厚经验并回复40%魂力")
            )
        )

        pool += DungeonEvent(
            id = "seven_treasure_caravan",
            title = "七宝琉璃行商车队",
            description = "林道上驶来挂着琉璃宝塔徽记的华贵马车，车队护卫正与流寇对峙。见你气度不凡，管事拱手相邀共护前路。",
            badge = "奇缘 · 豪商",
            tone = EventTone.FORTUNE,
            flavorQuote = "“七宝有名，一曰力，二曰速，三曰财通天下。”",
            options = listOf(
                DungeonEventOption("caravan_escort", "护送车队通过险段", "获赠160金魂币 + 1根特制恢复香肠"),
                DungeonEventOption("caravan_trade", "向宗门长老求取淬体灵药", "生命上限永久+24，防御+4，并回复30%生命")
            )
        )

        pool += DungeonEvent(
            id = "god_smith_furnace",
            title = "神匠楼高残炉",
            description = "荒废铁匠铺中仍燃着一缕地火幽焰，案台留有神匠锻打魂导器与淬炼体魄的秘法残卷。",
            badge = "奇缘 · 神匠",
            tone = EventTone.FORTUNE,
            flavorQuote = "“百锻成钢，千锤成神。”",
            options = listOf(
                DungeonEventOption("furnace_forge", "借地火幽焰淬炼体魄", "生命上限永久+10%、防御+8，并回复25%生命"),
                DungeonEventOption("furnace_blade", "以神匠秘法锻打武魂锋芒", "永久攻击+10、暴击率+2%")
            )
        )

        if (!player.iceFireHarmonized && stageIndex >= 1) {
            pool += DungeonEvent(
                id = "ice_fire_well",
                title = "冰火两仪眼 · 仙草现世",
                description = "乳白寒泉与赤红炙泉如太极旋转交融！泉畔摇曳着传说中的【八角玄冰草】与【烈火杏娇疏】，天地灵气浓得化作实质。",
                badge = "绝世仙草",
                tone = EventTone.FORTUNE,
                flavorQuote = "“冰火同服，非死即神！”",
                options = listOf(
                    DungeonEventOption("take_ice_fire", "同时服下冰火双仙草", "彻底化解冰火排斥，解锁【冰火双极】真伤 + 吸收上限+25%"),
                    DungeonEventOption("take_vital", "采摘绮罗郁金香", "生命上限暴涨+25%，全状态回满并清除反噬")
                )
            )
        }

        if (!player.isEvolved) {
            pool += DungeonEvent(
                id = "soul_evolution",
                title = "武魂血脉觉醒祭坛",
                description = "古老神殿中央悬浮着一块上古血脉晶石。踏入光圈的刹那，你体内的武魂发出一声穿越万年的龙吟凤鸣！",
                badge = "武魂进化",
                tone = EventTone.FORTUNE,
                flavorQuote = "“打破血脉枷锁，方见真皇真神！”",
                options = listOf(
                    DungeonEventOption("evolve_now", "引动血脉共鸣（消耗80金魂币）", "武魂进化为终极形态，攻击/生命永久+22%、防御+18%（魂力+12%）！"),
                    DungeonEventOption("absorb_shard", "只汲取外围星辉微光", "获得120金魂币并恢复40%生命")
                )
            )
        }

        if (player.twinSoulId == null && stageIndex >= 1) {
            pool += DungeonEvent(
                id = "twin_awakening",
                title = "双生武魂秘境",
                description = "星斗圣泉倒映出你未曾察觉的左手虚影——一柄霸道神兵或圣洁羽翼正在血脉深处轰鸣苏醒！",
                badge = "隐藏觉醒",
                tone = EventTone.FORTUNE,
                flavorQuote = "“百年难遇之双生武魂，注定俯瞰大陆！”",
                options = listOf(
                    DungeonEventOption("awaken_twin", "觉醒第二武魂（昊天锤/六翼天使）", "解锁双生武魂切换与独立魂环槽，攻击+10%"),
                    DungeonEventOption("refine_main", "散去虚影反哺主武魂", "底蕴年限+2,600年，暴击率+6%")
                )
            )
        }

        if (player.externalBone == null) {
            pool += DungeonEvent(
                id = "external_bone_shrine",
                title = "外附魂骨秘窟",
                description = "坍塌的远古兽巢深处，两团散发妖异微光的外附魂骨正随呼吸般律动——它们能随宿主一生不断吞噬进化！",
                badge = "可成长外附",
                tone = EventTone.FORTUNE,
                flavorQuote = "“外附魂骨之珍贵，犹在十万年常规魂骨之上！”",
                options = listOf(
                    DungeonEventOption("pick_spider", "融合【八蛛矛】（草+毒）", "获得12%吸血与叠毒，每杀精英/Boss自动成长500年"),
                    DungeonEventOption("pick_wings", "融合【火龙翼】（火+风）", "获得15%闪避与16%火伤，每杀精英/Boss自动成长500年")
                )
            )
        }

        if (stageIndex >= 5) {
            pool += DungeonEvent(
                id = "beast_sacrifice",
                title = "十万年魂兽献祭",
                description = "月华洒在垂危的十万年灵兽身上，她回眸望向曾护她周全的你，毅然燃尽魂灵化作一圈凄美无暇的猩红神环！",
                badge = "十万年献祭",
                tone = EventTone.FORTUNE,
                flavorQuote = "“若有来世……愿不再为魂兽，与你共看人间星河。”",
                options = listOf(
                    DungeonEventOption("accept_sacrifice", "含泪承接十万年无痛献祭", "若当前有未满空槽则100%必成十万年红环，否则化为魂环底蕴！"),
                    DungeonEventOption("save_beast", "散尽半数魂力护其生机放行", "消耗50%当前魂力，获赠十万年魂骨1件 + 280金魂币")
                )
            )
        }

        if (stageIndex in 0..1) {
            pool += DungeonEvent(
                id = "spirit_hall_cert",
                title = "武魂殿魂师认证",
                description = "武魂分殿执事素云涛认出了你的魂力波动，邀请你进行魂师等级认证并按境界领取大陆补贴金魂币。",
                badge = "武魂分殿",
                tone = EventTone.FORTUNE,
                flavorQuote = "“大魂师每月十枚金魂币，魂尊更是百枚——绝不虚言！”",
                options = listOf(
                    DungeonEventOption("cert_register", "登记认证领取补贴", "按当前等级领取 +${70 + player.level * 5} 金魂币与修炼心得"),
                    DungeonEventOption("cert_refuse", "低调婉拒隐藏锋芒", "不入武魂殿名册，静心沉淀底蕴 +${300 + stageIndex * 400}年")
                )
            )
            pool += DungeonEvent(
                id = "shrek_exam",
                title = "史莱克怪物学院考核",
                description = "村口破旧木牌写着“只收怪物，不收普通人”。不动明王赵无极双臂环胸，笑吟吟地示意你接他一炷香试炼。",
                badge = "史莱克 · 考核",
                tone = EventTone.MYSTERY,
                flavorQuote = "“小怪物，只要能在老夫手下撑住，便破格录取你！”",
                options = listOf(
                    DungeonEventOption("shrek_fight", "正面迎战不动明王分影", "触发精英考验战，胜则大幅提升修为与战利品！", isRisky = true),
                    DungeonEventOption("shrek_outsmart", "以巧破力巧妙周旋", "消耗20%当前魂力，获得海量修炼经验与安全吸收上限+6%")
                )
            )
        }

        if (stageIndex in 0..2) {
            pool += DungeonEvent(
                id = "flender_pawnshop",
                title = "弗兰德的“奇珍”杂货铺",
                description = "戴着圆框眼镜的猫鹰魂圣搓着手推销角落里沾灰的古木匣：“看你骨骼惊奇，只要95金魂币，买不了吃亏！”",
                badge = "奸商 · 淘宝",
                tone = EventTone.MYSTERY,
                flavorQuote = "“这可是当年黄金铁三角走南闯北留下的宝贝！”",
                options = listOf(
                    DungeonEventOption("flender_buy", "花 95 金魂币买下古匣", "60%概率开出高年份魂骨或+20%吸环上限，40%只开出2根香肠", isRisky = true),
                    DungeonEventOption("flender_haggle", "犀利砍价套取修炼情报", "不花一分钱，白嫖修炼经验并回复 25% 魂力")
                )
            )
        }

        if (stageIndex in 1..2) {
            pool += DungeonEvent(
                id = "soto_arena_bet",
                title = "索托大斗魂场连胜盘口",
                description = "斗魂场霓虹高悬，主持人高喊着五连胜擂主的赔率。你可以押上赌注亲自登台夺魁，或在观战席细品魂技破绽。",
                badge = "大斗魂场",
                tone = EventTone.MYSTERY,
                flavorQuote = "“生死勿论，胜者通吃双倍赏金！”",
                options = listOf(
                    DungeonEventOption("soto_bet_fight", "押 80 金魂币登台打擂", "迎战斗魂精英，胜后额外获 +220 金魂币与高额经验！", isRisky = true),
                    DungeonEventOption("soto_spectate", "观战席复盘魂技破绽", "永久提升暴击率 +2% 并获得大量经验")
                )
            )
        }

        if (stageIndex in 2..4) {
            pool += DungeonEvent(
                id = "dugu_bo_herb_garden",
                title = "独孤博药圃 · 绝世仙草三选一",
                description = "毒斗罗暂离冰火两仪眼，药圃中三株散发冲天灵气的仙品药草正值花期，可惜灵力排斥只能择一服下！",
                badge = "绝世仙品",
                tone = EventTone.FORTUNE,
                flavorQuote = "“绮罗郁金、望穿秋水、八角玄冰……得其一便足可改命！”",
                options = listOf(
                    DungeonEventOption("herb_tulip", "服下【绮罗郁金香】", "武魂品质跃升：永久攻击+14、防御+8、魂力上限+90"),
                    DungeonEventOption("herb_water", "服下【望穿秋水露】", "洞察破绽：永久暴击率+6%、速度+6、经验大幅增长"),
                    DungeonEventOption("herb_icefire", "服下【冰火仙品】", "冰火炼体：解锁冰火调和，安全吸收上限+22%且回满状态")
                )
            )
            pool += DungeonEvent(
                id = "gengxin_blacksmith",
                title = "庚辛城神匠铁匠协会",
                description = "金属之都炉火冲天，神匠楼高门下弟子正在淬炼深海沉银与秘银护甲，邀你协助以魂力催火。",
                badge = "庚辛 · 神锻",
                tone = EventTone.FORTUNE,
                flavorQuote = "“好铁需经千锤百炼，魂师亦然。”",
                options = listOf(
                    DungeonEventOption("gengxin_forge", "支付 110 金魂币定制暗器护甲", "永久攻击+12、防御+12，并获赠2根恢复香肠"),
                    DungeonEventOption("gengxin_assist", "以自身魂力协助锻造", "消耗30%当前魂力，换取安全吸收上限+12%与海量经验")
                )
            )
            pool += DungeonEvent(
                id = "spirit_hall_patrol",
                title = "武魂殿巡查骑士团",
                description = "一队身披金纹重甲的圣殿骑士截断了峡谷去路，领队魂圣目光如电，正逐一盘查过往魂师的武魂出身。",
                badge = "圣殿 · 盘查",
                tone = EventTone.CALAMITY,
                flavorQuote = "“凡上三宗与可疑散修，一律押回武魂城审讯！”",
                options = listOf(
                    DungeonEventOption("patrol_bribe", "递上 90 金魂币打点放行", "平安离开，避免无谓血战"),
                    DungeonEventOption("patrol_stealth", "屏息绕行悬崖险道", "消耗25%当前魂力与10%生命，顺带发现一处灵髓获底蕴"),
                    DungeonEventOption("patrol_fight", "亮出武魂强行杀出重围", "迎战精英骑士，胜则夺取丰厚金魂币与魂骨几率！", isRisky = true)
                )
            )
        }

        if (stageIndex in 4..5) {
            pool += DungeonEvent(
                id = "slaughter_bloody_mary",
                title = "杀戮之王的血腥玛丽",
                description = "暗红高脚杯中晃动着散发致命诱惑的“黄泉露”。饮下它可令杀气暴涨，但也会侵蚀神智与经脉。",
                badge = "杀戮之都",
                tone = EventTone.MYSTERY,
                flavorQuote = "“欢迎来到堕落的乐园——喝下它，或者成为别人的养料。”",
                options = listOf(
                    DungeonEventOption("mary_drink", "一饮而尽汲取杀气", "永久攻击+22、暴击+4%，但承受12%生命反噬", isRisky = true),
                    DungeonEventOption("mary_refuse", "倾杯明志坚守本心", "彻底净化当前所有反噬并回复全部生命与魂力")
                )
            )
            pool += DungeonEvent(
                id = "hell_arena_gamble",
                title = "地狱杀戮场十连斩赌局",
                description = "腥风血雨的圆形斗场内，一名疯魔魂斗罗正在叫嚣十连胜。踏入场中不是生便是死，但胜者将汲取滔天杀意！",
                badge = "地狱杀戮场",
                tone = EventTone.AMBUSH,
                flavorQuote = "“九十九胜之后，便是地狱路的入口！”",
                options = listOf(
                    DungeonEventOption("hell_enter", "踏入杀戮场决一死战", "迎战杀戮精英，胜则获+260金魂币与海量经验！", isRisky = true),
                    DungeonEventOption("hell_scavenge", "趁乱在场外拾荒战利品", "安全获得 +110 金魂币与 1 根恢复香肠")
                )
            )
            pool += DungeonEvent(
                id = "ditian_dragon_pressure",
                title = "星斗兽神 · 帝天龙威降临",
                description = "黑金巨龙的虚影掠过生命之湖苍穹，八十万年凶兽之首的无上龙威瞬间压得方圆百里魂兽匍匐颤栗！",
                badge = "兽神 · 龙威",
                tone = EventTone.MYSTERY,
                flavorQuote = "“人类，能在吾之龙威下站着不倒，便饶你不死。”",
                options = listOf(
                    DungeonEventOption("ditian_endure", "咬牙盘膝硬抗龙威悟道", "损失25%当前生命，安全吸收上限+16%、底蕴+3,200年！", isRisky = true),
                    DungeonEventOption("ditian_bow", "收起杀意屏息敬畏退避", "全身而退，感悟森罗法则获得大量修炼经验")
                )
            )
        }

        if (stageIndex >= 5) {
            pool += DungeonEvent(
                id = "bosaixi_sea_light",
                title = "波赛西 · 海神之光阶梯",
                description = "大祭司波赛西立于九天霓虹之下，金色海神之光倾泻如瀑。顶着威压登阶可稳步淬炼魂环年限！",
                badge = "海神之光",
                tone = EventTone.FORTUNE,
                flavorQuote = "“穿过海神之光，你的魂环将沾染神界气息。”",
                options = listOf(
                    DungeonEventOption("bosaixi_climb", "顶压登阶淬炼魂环", "损血20%，全魂环年限+5%（单环上限+3,000年）并获海量经验", isRisky = true),
                    DungeonEventOption("bosaixi_bless", "沐浴圣光疗伤净体", "清除所有反噬并回满生命与魂力")
                )
            )
            pool += DungeonEvent(
                id = "tangchen_asura_stele",
                title = "唐晨 · 修罗传承残碑",
                description = "血色古碑矗立于潮汐绝壁之上，残留着初代昊天斗罗唐晨一缕不灭修罗剑意，凌厉锋芒直刺灵魂！",
                badge = "修罗 · 残碑",
                tone = EventTone.FORTUNE,
                flavorQuote = "“杀戮并非沉沦，以剑心御杀气，方可破境成神！”",
                options = listOf(
                    DungeonEventOption("tangchen_accept", "引修罗剑意入体洗礼", "损失18%生命，永久攻击+28、暴击率+5%", isRisky = true),
                    DungeonEventOption("tangchen_meditate", "碑前静坐参悟神级魂力", "魂力上限+180并获得海量修炼经验")
                )
            )
        }

        // ======================== 8 NEW ZERO-INFLATION DOULUO CANON EVENTS ========================
        if (stageIndex in 0..2) {
            pool += DungeonEvent(
                id = "tang_san_hidden_weapons",
                title = "唐门暗器坊 · 奇巧匣",
                description = "青石巷深处飘出冷冽精铁寒气，案上摆着诸葛神弩图纸与无声袖箭机括，匠师正寻觅身手敏捷的试器者。",
                badge = "唐门 · 暗器",
                tone = EventTone.FORTUNE,
                flavorQuote = "“暗器之道，贵在出其不意，攻其无备。”",
                options = listOf(
                    DungeonEventOption("tang_buy_weapon", "花 90 金魂币购入机括袖箭", "永久攻击+9、暴击率+3%"),
                    DungeonEventOption("tang_study_mech", "耗费魂力拆解诸葛神弩机括", "消耗25%当前魂力，永久速度+4并获丰厚经验")
                )
            )
        }

        if (stageIndex in 0..3) {
            pool += DungeonEvent(
                id = "qibao_glaze_support",
                title = "七宝琉璃宗商队试炼",
                description = "七宝琉璃宗弟子手托七彩宝塔在林间布阵护镖，见远方匪影逼近，急邀你并肩一战或先受宝塔增幅。",
                badge = "七宝 · 增幅",
                tone = EventTone.FORTUNE,
                flavorQuote = "“七宝转出有琉璃，一曰力，二曰速，三曰魂！”",
                options = listOf(
                    DungeonEventOption("qibao_buff", "接受七宝琉璃塔体魄增幅", "生命上限永久+32、防御+6，并回复25%生命"),
                    DungeonEventOption("qibao_defend", "护镖迎战伏击悍匪", "触发精英伏击战，胜后额外赏金 +185 金魂币！", isRisky = true)
                )
            )
        }

        if (stageIndex in 1..4) {
            pool += DungeonEvent(
                id = "clear_sky_trial_cliff",
                title = "昊天宗重力铁索崖",
                description = "云雾缭绕的绝壁间悬着玄铁锁链，每踏出一步皆承受数倍重力压迫，乃是昊天弟子磨砺筋骨的绝地。",
                badge = "昊天 · 试炼",
                tone = EventTone.FORTUNE,
                flavorQuote = "“负重前行者，方能挥出乱披风之势。”",
                options = listOf(
                    DungeonEventOption("cliff_climb", "负重攀登铁索绝壁", "损失16%生命，永久攻击+11、防御+7", isRisky = true),
                    DungeonEventOption("cliff_wind", "借峡谷罡风轻身巧渡", "永久速度+5并回复35%魂力")
                )
            )
        }

        if (stageIndex in 2..5) {
            pool += DungeonEvent(
                id = "polar_blizzard_cave",
                title = "极北暴雪冰窟",
                description = "凛冽暴风雪骤然封山，刺骨寒潮顺着冰洞裂隙倒灌而来，稍有不慎便会冻伤经脉。",
                badge = "极北 · 寒潮",
                tone = EventTone.CALAMITY,
                flavorQuote = "“极北之地，连魂力都会在风雪中冻结。”",
                options = listOf(
                    DungeonEventOption("blizzard_push", "运功硬扛寒潮锻骨突围", "损失18%生命与25%魂力，永久防御+10、生命上限+28", isRisky = true),
                    DungeonEventOption("blizzard_sausage", "食用 1 根恢复香肠御寒休整", "消耗1根香肠无伤度过，魂力回满并回复25%生命")
                )
            )
        }

        if (stageIndex in 1..5) {
            pool += DungeonEvent(
                id = "soul_bone_black_market",
                title = "暗市魂骨拍卖会",
                description = "幽暗地下黑市灯火摇曳，拍卖师掀开红布露出一截微光流转的兽骨，场下却已有蒙面劫匪蠢蠢欲动。",
                badge = "黑市 · 竞拍",
                tone = EventTone.MYSTERY,
                flavorQuote = "“黑市无规矩，价高者得，力强者夺。”",
                options = listOf(
                    DungeonEventOption("black_market_bid", "出价 160 金魂币竞拍魂骨", "直接拍得当前章节高阶魂骨 1 件"),
                    DungeonEventOption("black_market_ambush", "暗中截杀黑市夺宝悍匪", "触发精英战，胜后额外赏金 +140 金魂币并高几率夺骨！", isRisky = true)
                )
            )
            pool += DungeonEvent(
                id = "star_dou_beast_duel",
                title = "星斗双兽争霸残局",
                description = "古木倾倒的谷地中，两头强横魂兽血战至两败俱伤，一头已遁走，另一头浑身浴血仍在低吼戒备。",
                badge = "星斗 · 残局",
                tone = EventTone.MYSTERY,
                flavorQuote = "“鹬蚌相争，正是猎魂良机。”",
                options = listOf(
                    DungeonEventOption("duel_strike", "趁其重伤突袭收割", "迎战半血精英魂兽，胜后额外赏金 +120 金魂币！", isRisky = true),
                    DungeonEventOption("duel_gather", "绕后采摘谷畔灵草离去", "安全回复35%生命与30%魂力，并获1根恢复香肠")
                )
            )
        }

        if (stageIndex >= 3) {
            pool += DungeonEvent(
                id = "angel_statue_resonance",
                title = "武魂城天使神像共鸣",
                description = "巍峨六翼天使雕像矗立在圣殿广场，金辉倾泻而下，既可净化暗伤，亦能以神威淬炼神识。",
                badge = "圣殿 · 神像",
                tone = EventTone.FORTUNE,
                flavorQuote = "“沐浴圣光者得新生，直视神威者见锋芒。”",
                options = listOf(
                    DungeonEventOption("angel_pray", "供奉 120 金魂币祈祷净体", "清除所有反噬，生命上限永久+45并回满生命"),
                    DungeonEventOption("angel_gaze", "直视天使双眸硬抗神威", "损失18%生命，永久暴击率+4%、安全吸收上限+14%", isRisky = true)
                )
            )
        }

        if (stageIndex >= 4) {
            pool += DungeonEvent(
                id = "abyssal_tide_whirlpool",
                title = "魔鲸海域暗流漩涡",
                description = "漆黑海面陡然裂开巨型漩涡，深海魔兽趁乱搅动暗流扑来，船舷在狂涛中吱呀作响！",
                badge = "魔鲸 · 漩涡",
                tone = EventTone.AMBUSH,
                flavorQuote = "“怒海无情，唯破浪者生。”",
                options = listOf(
                    DungeonEventOption("tide_break", "燃烧魂力强行破浪突围", "消耗35%当前魂力脱险，永久速度+6、防御+6"),
                    DungeonEventOption("tide_fight", "立于船头斩杀深海凶兽", "触发精英海兽战，胜后额外赏金 +240 金魂币！", isRisky = true)
                )
            )
        }

        // ======================== 6 CANON STORY RIVAL DUEL EVENTS ========================
        if (stageIndex in 0..1) {
            pool += DungeonEvent(
                id = "story_duel_dai_mubai",
                title = "剧情对决 · 邪眸白虎戴沐白",
                description = "索托城外松林间，金发重瞳的史莱克老大抱臂而立，三道「黄·黄·紫」魂环缓缓升腾：“敢接我邪眸白虎三招吗？”",
                badge = "剧情 · 魂师对决",
                tone = EventTone.MYSTERY,
                flavorQuote = "“白虎护身障、白虎烈光波——亮出你的魂环吧！”",
                options = listOf(
                    DungeonEventOption("duel_rival_dai_mubai", "应战！与戴沐白展开 1v1 魂师切磋", "对手自带3环与AI魂技，胜后获丰厚金魂币、经验与底蕴！", isRisky = true),
                    DungeonEventOption("duel_rival_salute", "拱手论道切磋心得", "安全获得修炼经验并回复 25% 魂力")
                )
            )
        }

        if (stageIndex in 1..2) {
            pool += DungeonEvent(
                id = "story_duel_tang_san",
                title = "剧情对决 · 千手修罗唐三",
                description = "深蓝劲装少年负手而立，四道「黄·黄·紫·黑」越级魂环律动，蓝银藤蔓自指尖悄然蔓延：“以武会友，点到为止。”",
                badge = "剧情 · 魂师对决",
                tone = EventTone.MYSTERY,
                flavorQuote = "“没有废物的武魂，只有废物的魂师——请赐教！”",
                options = listOf(
                    DungeonEventOption("duel_rival_tang_san", "全力迎战千手修罗唐三", "对手自带4环越级万年环与AI战术，胜后奖厚礼！", isRisky = true),
                    DungeonEventOption("duel_rival_salute", "切磋魂力运转法门", "安全获得修炼经验并回复 25% 魂力")
                )
            )
        }

        if (stageIndex in 2..3) {
            pool += DungeonEvent(
                id = "story_duel_hu_liena",
                title = "剧情对决 · 黄金一代胡列娜",
                description = "绯红圣女礼袍在林风中猎猎作响，五道「黄·黄·紫·紫·黑」魂环升起，妖魅狐火照亮眉眼：“能抵挡我的魅惑，你便有资格被武魂殿记住。”",
                badge = "剧情 · 魂师对决",
                tone = EventTone.MYSTERY,
                flavorQuote = "“黄金一代的骄傲，不容轻视！”",
                options = listOf(
                    DungeonEventOption("duel_rival_hu_liena", "迎战武魂殿圣女胡列娜", "对手自带5环妖狐魂技与控场AI，胜后获丰厚战利品！", isRisky = true),
                    DungeonEventOption("duel_rival_salute", "凝神静气避其锋芒", "安全获得修炼经验并回复 25% 魂力")
                )
            )
        }

        if (stageIndex in 3..4) {
            pool += DungeonEvent(
                id = "story_duel_dugu_bo",
                title = "剧情对决 · 毒斗罗独孤博",
                description = "落日森林碧雾翻涌，墨绿长发老者凌空而立，九道封号斗罗魂环压得百兽噤声：“小怪物，敢不敢接老夫碧磷蛇皇几招？”",
                badge = "剧情 · 封号对决",
                tone = EventTone.MYSTERY,
                flavorQuote = "“普天之下论群战用毒，老夫第二，无人敢称第一！”",
                options = listOf(
                    DungeonEventOption("duel_rival_dugu_bo", "直面九环封号斗罗独孤博", "对手自带9环碧磷蛇皇AI，胜后获巨额赏金与高阶魂骨几率！", isRisky = true),
                    DungeonEventOption("duel_rival_salute", "以药理见解讨教前辈", "安全获得修炼经验并回复 25% 魂力")
                )
            )
        }

        if (stageIndex in 4..5) {
            pool += DungeonEvent(
                id = "story_duel_qian_renxue",
                title = "剧情对决 · 天使圣女千仞雪",
                description = "纯金圣光劈开阴云，六翼天使羽翼在身后完全展开，八道魂环中赫然悬浮着一圈炽烈十万年红环：“凡人，沐浴在天使裁决之下吧。”",
                badge = "剧情 · 天使对决",
                tone = EventTone.MYSTERY,
                flavorQuote = "“天使降临，邪祟退散——亮出你最强的魂技！”",
                options = listOf(
                    DungeonEventOption("duel_rival_qian_renxue", "挑战八环天使圣女千仞雪", "对手自带8环含十万年红环AI，胜后奖丰厚战利品！", isRisky = true),
                    DungeonEventOption("duel_rival_salute", "肃立致意暂避锋芒", "安全获得修炼经验并回复 25% 魂力")
                )
            )
        }

        if (stageIndex >= 5) {
            pool += DungeonEvent(
                id = "story_duel_bibi_dong",
                title = "剧情对决 · 武魂殿教皇比比东",
                description = "紫金教皇冠冕映着暗紫雷光，九道魂环齐亮——末尾两圈竟是令人窒息的十万年血红神环！“能走到这一步，你配见识教皇的真正实力。”",
                badge = "剧情 · 教皇巅峰",
                tone = EventTone.MYSTERY,
                flavorQuote = "“死亡蛛皇降临——让我看看你的神王之路究竟有多远！”",
                options = listOf(
                    DungeonEventOption("duel_rival_bibi_dong", "决战九环教皇比比东", "终极魂师AI对决（含十万年双红环），胜后奖绝世战利品！", isRisky = true),
                    DungeonEventOption("duel_rival_salute", "沉心感应教皇威压悟道", "安全获得修炼经验并回复 25% 魂力")
                )
            )
        }

        return pool
    }
}
