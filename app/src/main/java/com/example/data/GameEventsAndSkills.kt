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
            SkillTemplate("蓝银缠绕", "无数青藤破土盘卷，束缚敌躯并汲取精气（36%缠绕+吸血）", 1.38f, SkillEffectType.DRAIN_VAMP, statusChance = 0.36f, healPct = 0.24f),
            SkillTemplate("寄生毒种", "暗植蓝银种子入敌经脉，引爆剧毒并掠夺生机", 1.30f, SkillEffectType.POISON_BLAST, statusChance = 0.85f, healPct = 0.14f),
            SkillTemplate("蛛网束缚", "青金藤网遮天蔽日，强力禁锢敌方并封锁攻势", 1.44f, SkillEffectType.DRAIN_VAMP, statusChance = 0.52f, healPct = 0.18f),
            SkillTemplate("蓝银囚笼", "化藤为牢构筑坚壁，攻守兼备并汲取回元", 1.48f, SkillEffectType.SHIELD_SLAM, statusChance = 0.32f, shieldPct = 0.18f, healPct = 0.12f),
            SkillTemplate("森罗万象刺", "千道荆棘连环穿刺，3段猛攻锐不可当", 0.58f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.15f),
            SkillTemplate("蓝银霸王枪", "凝聚皇者血脉化作贯日木枪，贯穿破防且大额回血", 1.88f, SkillEffectType.DRAIN_VAMP, statusChance = 0.45f, healPct = 0.32f, armorPenPct = 0.30f)
        ),
        ElementType.EARTH to listOf(
            SkillTemplate("泰坦苍穹破", "借山岳重势一拳砸落，凝聚18%岩盾并震晕强敌", 1.44f, SkillEffectType.SHIELD_SLAM, statusChance = 0.32f, shieldPct = 0.18f),
            SkillTemplate("重力泥沼", "十倍重力领域压垮敌骨，强力碎甲并施加禁锢", 1.50f, SkillEffectType.ARMOR_SHRED, statusChance = 0.65f, armorPenPct = 0.32f),
            SkillTemplate("磐石裂空阵", "引动地脉升起厚重岩甲，同时反震压碎敌防", 1.36f, SkillEffectType.SHIELD_SLAM, statusChance = 0.28f, shieldPct = 0.26f),
            SkillTemplate("地动山摇击", "双拳震裂大地引发2段余波重击，势若奔雷", 0.88f, SkillEffectType.MULTI_HIT, hitCount = 2, shieldPct = 0.12f),
            SkillTemplate("星陨崩山印", "召落厚土陨石轰击敌阵，无视大额护甲并筑盾", 1.72f, SkillEffectType.SHIELD_SLAM, statusChance = 0.38f, shieldPct = 0.20f, armorPenPct = 0.35f),
            SkillTemplate("大地重力崩灭", "泰坦真身倾压天地，摧枯拉朽并凝结铁壁岩盾", 1.92f, SkillEffectType.SHIELD_SLAM, statusChance = 0.45f, shieldPct = 0.25f, armorPenPct = 0.28f)
        ),
        ElementType.FIRE to listOf(
            SkillTemplate("凤凰火线", "炽白邪火如长龙吐息，引燃2层烈焰持续灼烧", 1.54f, SkillEffectType.BURN_STRIKE, statusChance = 0.82f),
            SkillTemplate("凤翼天翔", "烈焰双翼振起三道火浪，3段疾火焚敌", 0.60f, SkillEffectType.MULTI_HIT, hitCount = 3, statusChance = 0.40f),
            SkillTemplate("凤凰啸天击", "九天赤焰坠落轰爆，高额爆发并叠加深层灼烧", 1.76f, SkillEffectType.BURN_STRIKE, statusChance = 0.90f, armorPenPct = 0.22f),
            SkillTemplate("赤莲业火阵", "红莲业火焚烧敌防，熔穿护甲并引发持续焦灼", 1.62f, SkillEffectType.ARMOR_SHRED, statusChance = 0.72f, armorPenPct = 0.38f),
            SkillTemplate("阳炎爆裂斩", "聚火为刃劈斩而下，烈焰噬骨并护体生盾", 1.68f, SkillEffectType.BURN_STRIKE, statusChance = 0.85f, shieldPct = 0.12f),
            SkillTemplate("烈焰焚天爆", "十首火凤焚尽八荒，毁天灭地的终极炎爆", 1.96f, SkillEffectType.BURN_STRIKE, statusChance = 0.95f, armorPenPct = 0.30f)
        ),
        ElementType.ICE to listOf(
            SkillTemplate("冰帝之鳌", "极寒碧钳骤然斩落，44%概率冰封敌方跳过回合", 1.48f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.44f, armorPenPct = 0.20f),
            SkillTemplate("极寒冰锥雨", "漫天霜晶化作3道寒锥连射，刺骨透寒", 0.61f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.18f),
            SkillTemplate("霜华凝盾破", "玄冰凝成琉璃冰甲抵御反击，同时冻结对手", 1.42f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.48f, shieldPct = 0.18f),
            SkillTemplate("冰封千里诀", "极北寒潮席卷战场，高概率绝对零度冰冻", 1.56f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.58f, armorPenPct = 0.25f),
            SkillTemplate("雪舞耀阳斩", "漫天飞雪暗藏凛冽剑意，碎甲重创并封寒", 1.74f, SkillEffectType.ARMOR_SHRED, statusChance = 0.65f, armorPenPct = 0.42f),
            SkillTemplate("极北永冻斩", "极致之冰斩断时间流动，高穿甲并强力冰封", 1.94f, SkillEffectType.FREEZE_STRIKE, statusChance = 0.62f, armorPenPct = 0.35f)
        ),
        ElementType.THUNDER to listOf(
            SkillTemplate("雷霆万钧", "锯齿紫电如巨龙倾泻，高暴击且38%麻痹眩晕", 1.62f, SkillEffectType.STUN_THUNDER, statusChance = 0.38f, armorPenPct = 0.25f),
            SkillTemplate("雷霆龙爪", "电弧萦绕双爪连续2段撕裂，穿透护甲", 0.90f, SkillEffectType.MULTI_HIT, hitCount = 2, armorPenPct = 0.28f),
            SkillTemplate("紫电天罚", "召引九霄劫雷劈落敌顶，强力震晕并碎甲", 1.74f, SkillEffectType.STUN_THUNDER, statusChance = 0.46f, armorPenPct = 0.30f),
            SkillTemplate("狂雷裂地网", "地脉电流交织成网，高概率麻痹敌方经脉", 1.52f, SkillEffectType.STUN_THUNDER, statusChance = 0.56f, shieldPct = 0.12f),
            SkillTemplate("极电奔雷闪", "身化雷光三瞬连斩，令强敌无从闪躲", 0.63f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.20f),
            SkillTemplate("九霄神雷链", "苍穹神雷连环降世，麻痹绝杀并无视高额防御", 1.96f, SkillEffectType.STUN_THUNDER, statusChance = 0.52f, armorPenPct = 0.40f)
        ),
        ElementType.WIND to listOf(
            SkillTemplate("疾风三连刃", "极速青色风刃3段连斩，每一击皆可独立暴击", 0.62f, SkillEffectType.MULTI_HIT, hitCount = 3),
            SkillTemplate("青鸾裂空刺", "化作流风瞬息破防，高额穿甲一击毙命", 1.68f, SkillEffectType.ARMOR_SHRED, statusChance = 0.65f, armorPenPct = 0.38f),
            SkillTemplate("骤雨狂风舞", "四道疾风残影连绵斩击，迅雷不及掩耳", 0.50f, SkillEffectType.MULTI_HIT, hitCount = 4),
            SkillTemplate("巽风护体斩", "乘风御气凝结风壁，灵动斩敌且回复护盾", 1.48f, SkillEffectType.SHIELD_SLAM, statusChance = 0.25f, shieldPct = 0.18f),
            SkillTemplate("扶摇九天破", "借九霄罡风俯冲绝杀，撕裂护甲并重创强敌", 1.82f, SkillEffectType.ARMOR_SHRED, statusChance = 0.70f, armorPenPct = 0.42f),
            SkillTemplate("飓风千羽斩", "漫天风羽化作暴风剑阵，4段极致连击", 0.56f, SkillEffectType.MULTI_HIT, hitCount = 4, armorPenPct = 0.22f)
        ),
        ElementType.METAL to listOf(
            SkillTemplate("乱披风重锤", "借势蓄力刚猛一砸，无视45%防御并强力破甲", 1.78f, SkillEffectType.ARMOR_SHRED, statusChance = 0.72f, armorPenPct = 0.45f),
            SkillTemplate("七杀剑气斩", "凌厉剑芒直劈中宫，两段金锐连斩破铁如泥", 0.94f, SkillEffectType.MULTI_HIT, hitCount = 2, armorPenPct = 0.35f),
            SkillTemplate("庚金破军枪", "锐金枪意洞穿重甲，造成巨额无视防御伤害", 1.86f, SkillEffectType.ARMOR_SHRED, statusChance = 0.78f, armorPenPct = 0.52f),
            SkillTemplate("剑道尘心诀", "万剑归宗化作3道剑影齐发，锐气逼人", 0.65f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.28f),
            SkillTemplate("玄铁镇魂砸", "重器沉击震荡敌魂，兼备破甲与护体罡气", 1.64f, SkillEffectType.SHIELD_SLAM, statusChance = 0.35f, shieldPct = 0.16f, armorPenPct = 0.36f),
            SkillTemplate("大须弥破甲斩", "昊天秘传霸道绝伦，无视55%护甲彻底碎甲", 2.02f, SkillEffectType.ARMOR_SHRED, statusChance = 0.85f, armorPenPct = 0.55f)
        ),
        ElementType.POISON to listOf(
            SkillTemplate("碧磷紫毒阵", "释放浓郁碧磷紫雾，附加3层剧毒蚀骨真伤", 1.32f, SkillEffectType.POISON_BLAST, statusChance = 0.90f),
            SkillTemplate("幽冥蚀骨牙", "毒牙突袭注入腐血剧毒，同步吸取敌方生机", 1.44f, SkillEffectType.DRAIN_VAMP, statusChance = 0.75f, healPct = 0.22f),
            SkillTemplate("美杜莎凝望", "碧绿蛇瞳摄魂夺魄，毒蚀敌防并施加诅咒", 1.50f, SkillEffectType.CURSE_SIPHON, statusChance = 0.68f, armorPenPct = 0.28f),
            SkillTemplate("千蛛腐心雾", "两段毒浪连绵侵袭，令高防Boss寸步难行", 0.82f, SkillEffectType.MULTI_HIT, hitCount = 2, statusChance = 0.80f),
            SkillTemplate("九幽毒龙咬", "剧毒凝聚龙首噬敌，剧毒爆发并彻底腐蚀护甲", 1.64f, SkillEffectType.POISON_BLAST, statusChance = 0.95f, armorPenPct = 0.35f),
            SkillTemplate("万毒蚀心爆", "引爆天地奇毒，倾泻恐怖剧毒与毁灭蚀伤", 1.86f, SkillEffectType.POISON_BLAST, statusChance = 1.0f, armorPenPct = 0.38f)
        ),
        ElementType.LIGHT to listOf(
            SkillTemplate("天使圣光斩", "沐浴金色圣芒斩落，净化异常并回复护盾与生机", 1.56f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.42f, shieldPct = 0.14f, healPct = 0.12f),
            SkillTemplate("炽阳圣剑诀", "凝聚太阳真火铸成圣剑，破防并净化邪祟", 1.76f, SkillEffectType.ARMOR_SHRED, statusChance = 0.65f, armorPenPct = 0.40f, healPct = 0.10f),
            SkillTemplate("圣辉羽刃舞", "六翼震落三道圣光羽刃，连斩妖邪", 0.62f, SkillEffectType.MULTI_HIT, hitCount = 3, healPct = 0.08f),
            SkillTemplate("天使守护域", "降下神圣结界赋予厚盾回血，并以圣光反击", 1.42f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.38f, shieldPct = 0.24f, healPct = 0.18f),
            SkillTemplate("九宝琉璃耀", "七彩圣辉洞穿苍穹，高穿甲并强效回复魂体", 1.68f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.50f, armorPenPct = 0.32f, healPct = 0.16f),
            SkillTemplate("太阳神圣裁决", "唤来神界圣炎审判万物，涤荡乾坤并大幅回元", 1.96f, SkillEffectType.HOLY_PURIFY_STRIKE, statusChance = 0.60f, shieldPct = 0.18f, healPct = 0.20f, armorPenPct = 0.35f)
        ),
        ElementType.DARK to listOf(
            SkillTemplate("灵魂冲击", "凝练无形精神利锥刺入识海，诅咒降攻并窃魂", 1.60f, SkillEffectType.CURSE_SIPHON, statusChance = 0.56f, armorPenPct = 0.30f),
            SkillTemplate("幽冥影分身", "暗影鬼魅分化3道利爪瞬袭，暴击致命", 0.63f, SkillEffectType.MULTI_HIT, hitCount = 3, armorPenPct = 0.22f),
            SkillTemplate("噬魂暗渊爪", "漆黑魔爪撕裂敌魂，剧烈吸血并施加虚弱诅咒", 1.54f, SkillEffectType.DRAIN_VAMP, statusChance = 0.50f, healPct = 0.26f),
            SkillTemplate("精神干扰波", "扭曲敌方神智令其陷入混乱，破防并窃取魂力", 1.50f, SkillEffectType.CURSE_SIPHON, statusChance = 0.72f, armorPenPct = 0.34f),
            SkillTemplate("修罗血月斩", "引动深渊杀气化作血刃，无视大额防御斩杀", 1.84f, SkillEffectType.ARMOR_SHRED, statusChance = 0.70f, armorPenPct = 0.48f),
            SkillTemplate("幽冥百爪斩", "暗影终极杀招倾泻而出，诅咒窃魂一击破苍穹", 1.98f, SkillEffectType.CURSE_SIPHON, statusChance = 0.75f, armorPenPct = 0.42f)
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
        excludeBaseNames: Set<String> = emptySet()
    ): SpiritSkill {
        val tier = RingTier.fromYears(years)
        // Dramatic MP cost scaling by RingTier & slotIndex so high-tier ultimates demand deep MP pools
        val mp = when (tier) {
            RingTier.TEN_YEAR -> 18 + slotIndex * 4
            RingTier.HUNDRED_YEAR -> 30 + slotIndex * 6
            RingTier.THOUSAND_YEAR -> 55 + slotIndex * 10
            RingTier.TEN_THOUSAND_YEAR -> 110 + slotIndex * 20
            RingTier.HUNDRED_THOUSAND_YEAR -> 240 + slotIndex * 35
            RingTier.MILLION_YEAR -> 480 + slotIndex * 50
        }.let { if (isBonus) (it * 0.85f).toInt() else it }

        val prefix = when (tier) {
            RingTier.TEN_YEAR -> "初阶"
            RingTier.HUNDRED_YEAR -> "百炼"
            RingTier.THOUSAND_YEAR -> "千机"
            RingTier.TEN_THOUSAND_YEAR -> "万劫"
            RingTier.HUNDRED_THOUSAND_YEAR -> "绝世"
            RingTier.MILLION_YEAR -> "神赐"
        }

        val candidates = skillCatalog[element].orEmpty()
        val unowned = candidates.filter { it.baseName !in excludeBaseNames }
        var actualElement = element
        val chosen = when {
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

        // Dramatic tier scaling on secondary effects (shield, heal, control chance, armor pen, extra hits)
        val scaledHitCount = if (chosen.effect == SkillEffectType.MULTI_HIT && tier.ordinal >= RingTier.THOUSAND_YEAR.ordinal) {
            chosen.hitCount + if (tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal) 2 else 1
        } else {
            chosen.hitCount
        }
        val scaledStatus = if (chosen.statusChance > 0f) {
            (chosen.statusChance + tier.extraStatusChance).coerceAtMost(0.96f)
        } else 0f
        val scaledShield = (chosen.shieldPct * tier.effectScale).coerceAtMost(0.65f)
        val scaledHeal = (chosen.healPct * tier.effectScale).coerceAtMost(0.55f)
        val scaledArmorPen = (chosen.armorPenPct + tier.extraArmorPen).coerceAtMost(0.82f)

        return SpiritSkill(
            id = uid,
            name = displayName,
            description = chosen.desc,
            element = actualElement,
            multiplier = chosen.mult, // Tier power leap is applied cleanly via CombatEngine.ringYearPowerMultiplier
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
     * Generates richly written random events weighted by difficulty, bottleneck state,
     * and deduplicated via [PlayerState.seenEventIds].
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

        val calamityPool = buildCalamityAndAmbushEvents(stageIndex)
        val mysteryPool = buildMysteryEvents(stageIndex)
        val fortunePool = buildFortuneEvents(stageIndex, player)

        val negWeight = if (forceSudden) {
            (player.difficulty.negEventWeight + 0.24f).coerceAtMost(0.84f)
        } else {
            player.difficulty.negEventWeight
        }
        val mysteryWeight = if (forceSudden) 0.14f else 0.30f

        val roll = Random.nextFloat()
        return when {
            roll < negWeight -> pickUnseen(calamityPool)
            roll < (negWeight + mysteryWeight).coerceAtMost(0.92f) -> pickUnseen(mysteryPool)
            else -> pickUnseen(fortunePool)
        }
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

    private fun buildCalamityAndAmbushEvents(stageIndex: Int): List<DungeonEvent> = listOf(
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
        )
    )

    private fun buildMysteryEvents(stageIndex: Int): List<DungeonEvent> = listOf(
        DungeonEvent(
            id = "mystery_bone_gamble",
            title = "鬼市盲盒魂骨贩",
            description = "晦暗巷角蹲着一名蒙面老者，脚边摆着三只封印泥封的石匣。他沙哑笑道：“九十金魂币开一匣，里面可能是万年魂骨，也可能是一窝毒蛊。”",
            badge = "迷雾 · 赌运",
            tone = EventTone.MYSTERY,
            flavorQuote = "“鬼市规矩：落子无悔，生死由天。”",
            options = listOf(
                DungeonEventOption("gamble_open", "掷出90金魂币盲开石匣", "55%开出稀世魂骨；45%中腐骨毒蛊损失22%生命！", isRisky = true),
                DungeonEventOption("gamble_leave", "冷眼转身不贪便宜", "安稳离去，恢复12%魂力", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "ancient_ring_altar",
            title = "荒古魂环祭坛",
            description = "一座布满青苔的远古血石祭坛仍在嗡嗡作响，中央悬浮着一团极不稳定的浓缩魂力漩涡，正呼唤你伸手触碰。",
            badge = "迷雾 · 祭坛",
            tone = EventTone.MYSTERY,
            flavorQuote = "“大机缘往往与大凶险同根而生。”",
            options = listOf(
                DungeonEventOption("altar_infuse", "将手探入漩涡淬炼魂环", "58%所有魂环年限暴涨+22%；42%漩涡炸裂损失26%生命！", isRisky = true),
                DungeonEventOption("altar_pray", "只在外围静坐感应", "稳妥获得经验并回复20%生命与魂力", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "blood_contract_dice",
            title = "血色赌魂契约",
            description = "虚空中浮现一具无面虚影，手中托着一枚刻满生与死的漆黑骨骰：“赌上三成鲜血，换一次脱胎换骨的奇迹，可敢一掷？”",
            badge = "迷雾 · 契约",
            tone = EventTone.MYSTERY,
            flavorQuote = "“平庸者求稳，成神者敢与天对赌。”",
            options = listOf(
                DungeonEventOption("dice_roll", "割指滴血掷出宿命骨骰", "50%攻击永久+8且获220金魂币；50%失血30%且一无所获！", isRisky = true),
                DungeonEventOption("dice_refuse", "斩断契约幻象", "心志更加坚定，清除4%反噬虚弱", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "mist_stele_insight",
            title = "迷雾残碑参悟",
            description = "浓雾深处矗立着半截剑痕纵横的古碑，上面残缺的口诀似乎暗合魂技运转的至理，却也隐藏着走火入魔的凶险。",
            badge = "迷雾 · 悟道",
            tone = EventTone.MYSTERY,
            flavorQuote = "“一字入魂可破境，一念偏差便成魔。”",
            options = listOf(
                DungeonEventOption("stele_deep", "强行推演残缺剑意", "60%吸收上限+18%且获大量经验；40%走火入魔损失20%生命与35%魂力", isRisky = true),
                DungeonEventOption("stele_copy", "拓印表层文字留待日后", "获得75金魂币与少量经验", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "fallen_douluo_cave",
            title = "陨落封号斗罗洞府",
            description = "崖壁藤蔓之后竟藏着一具盘坐百年的白骨，骨指上戴着半枚暗淡储物戒，洞顶却悬着随时崩塌的禁制巨石。",
            badge = "迷雾 · 遗府",
            tone = EventTone.MYSTERY,
            flavorQuote = "“生前九环耀世，身后不过一抔枯骨。”",
            options = listOf(
                DungeonEventOption("cave_loot", "冲入洞内夺取储物戒", "55%获魂骨+160金魂币；45%触发禁制落石重伤25%生命并引发伏击战！", isRisky = true),
                DungeonEventOption("cave_bow", "洞外躬身三拜致敬前辈", "心境澄明：恢复25%生命与魂力，获底蕴+2000年", isRisky = false)
            )
        ),
        DungeonEvent(
            id = "star_meteor_crater",
            title = "天外星陨魂坑",
            description = "焦黑的陨石坑中心闪耀着一缕炽热星髓，周围焦土却弥漫着灼魂辐射，靠近一步皮肤便隐隐作痛。",
            badge = "迷雾 · 星髓",
            tone = EventTone.MYSTERY,
            flavorQuote = "“天降神铁，得之可锻绝世环。”",
            options = listOf(
                DungeonEventOption("meteor_grab", "顶着辐射强行采掘星髓", "损失16%生命，必然提升魂环底蕴+4500年与吸收上限+10%", isRisky = true),
                DungeonEventOption("meteor_cool", "以魂力远程剥离碎屑", "安全获得95金魂币与1根恢复香肠", isRisky = false)
            )
        )
    )

    private fun buildFortuneEvents(stageIndex: Int, player: PlayerState): List<DungeonEvent> {
        val pool = mutableListOf<DungeonEvent>()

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
            description = "荒废铁匠铺中仍燃着一缕地火幽焰，案台留有神匠锻打魂导器与温养魂环的秘法残卷。",
            badge = "奇缘 · 神匠",
            tone = EventTone.FORTUNE,
            flavorQuote = "“百锻成钢，千锤成神。”",
            options = listOf(
                DungeonEventOption("furnace_forge", "以地火温养所有已装备魂环", "所有已装备魂环年限提升 +15%！"),
                DungeonEventOption("furnace_blade", "淬炼武魂锋芒", "永久攻击+6、暴击率+3%")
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
                    DungeonEventOption("evolve_now", "引动血脉共鸣（消耗80金魂币）", "武魂进化为终极形态，攻击/生命/魂力永久+22%！"),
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
                    DungeonEventOption("awaken_twin", "觉醒第二武魂（昊天锤/六翼天使）", "解锁双生武魂切换与独立魂环槽，攻击+12%"),
                    DungeonEventOption("refine_main", "散去虚影反哺主武魂", "底蕴年限+8500年，暴击率+6%")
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

        if (stageIndex >= 3) {
            pool += DungeonEvent(
                id = "beast_sacrifice",
                title = "十万年魂兽献祭",
                description = "月华洒在垂危的十万年灵兽身上，她回眸望向曾护她周全的你，毅然燃尽魂灵化作一圈凄美无暇的猩红神环！",
                badge = "十万年献祭",
                tone = EventTone.FORTUNE,
                flavorQuote = "“若有来世……愿不再为魂兽，与你共看人间星河。”",
                options = listOf(
                    DungeonEventOption("accept_sacrifice", "含泪承接十万年无痛献祭", "若当前有未满空槽则100%必成十万年红环，否则化为巨额底蕴！"),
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
                    DungeonEventOption("ditian_endure", "咬牙盘膝硬抗龙威悟道", "损失25%当前生命，但安全吸收上限+20%、底蕴+8000年！", isRisky = true),
                    DungeonEventOption("ditian_bow", "收起杀意屏息敬畏退避", "全身而退，感悟森罗法则获得大量修炼经验")
                )
            )
        }

        if (stageIndex >= 5) {
            pool += DungeonEvent(
                id = "bosaixi_sea_light",
                title = "波赛西 · 海神之光阶梯",
                description = "大祭司波赛西立于九天霓虹之下，金色海神之光倾泻如瀑。顶着威压登阶可大幅淬炼魂环年限！",
                badge = "海神之光",
                tone = EventTone.FORTUNE,
                flavorQuote = "“穿过海神之光，你的魂环将沾染神界气息。”",
                options = listOf(
                    DungeonEventOption("bosaixi_climb", "顶压登阶淬炼全部魂环", "损失15%生命，全魂环年限暴涨+12%且获海量经验！", isRisky = true),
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
                    DungeonEventOption("tangchen_meditate", "碑前静坐参悟神级魂力", "魂力上限+240并获得海量修炼经验")
                )
            )
        }

        return pool
    }
}
