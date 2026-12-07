package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ChiptuneAudioEngine
import com.example.data.GameData
import com.example.data.SaveStorage
import com.example.engine.*
import com.example.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

data class UiState(
    val screen: GameScreen = GameScreen.TITLE,
    val hubTab: HubTab = HubTab.DUNGEON,
    val isMuted: Boolean = false,
    val isBgmEnabled: Boolean = true,
    val hasSavedRun: Boolean = false,
    val talents: ReincarnationTalents = ReincarnationTalents(),
    val player: PlayerState = PlayerState(),
    val dungeonNodes: List<DungeonNode> = emptyList(),
    val currentNodeId: String? = null,
    val combatEnemy: CombatEnemy? = null,
    val isPlayerTurn: Boolean = true,
    val shatterBuffTurns: Int = 0,
    val shatteredRingSlots: Set<Int> = emptySet(),
    val combatLogs: List<String> = emptyList(),
    val latestVfx: VfxBurstEvent? = null,
    val floatingNumbers: List<FloatingNumberEvent> = emptyList(),
    val pendingRingDrop: PendingRingDrop? = null,
    val lastAbsorbMessage: String? = null,
    val activeEvent: DungeonEvent? = null,
    val eventOutcomeText: String? = null,
    val merchantItems: List<MerchantItem> = emptyList(),
    val pendingBoneDrop: SpiritBone? = null,
    val lastBannerNotice: String? = null,
    val isGodTrialCombat: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = SaveStorage(application.applicationContext)
    val audio = ChiptuneAudioEngine()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var vfxSeq = 1L

    init {
        val loadedTalents = storage.loadTalents()
        val hasRun = storage.hasActiveRun()
        val loadedPlayer = storage.loadPlayer()
        _uiState.update {
            it.copy(
                talents = loadedTalents,
                hasSavedRun = hasRun && loadedPlayer != null,
                player = loadedPlayer ?: PlayerState()
            )
        }
        audio.startBgm()
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audio.isMuted = next
        _uiState.update { it.copy(isMuted = next) }
        if (!next) audio.playUiTap()
    }

    fun toggleBgm() {
        val next = !_uiState.value.isBgmEnabled
        audio.isBgmEnabled = next
        _uiState.update { it.copy(isBgmEnabled = next) }
        audio.playUiTap()
    }

    fun playRingPreviewSound(tier: RingTier) {
        audio.playSpiritRingResonance(tier)
    }

    fun playSoulPreviewSound(element: ElementType) {
        audio.playSoulSelect(element)
    }

    fun goToScreen(screen: GameScreen) {
        audio.playUiTap()
        _uiState.update { it.copy(screen = screen, lastBannerNotice = null) }
    }

    fun selectHubTab(tab: HubTab) {
        audio.playTabSwitch()
        _uiState.update { it.copy(hubTab = tab) }
    }

    fun continueSavedRun() {
        val saved = storage.loadPlayer() ?: return
        val topTier = saved.activeRings.maxByOrNull { it.years }?.tier ?: RingTier.HUNDRED_YEAR
        audio.playSpiritRingResonance(topTier)
        val floorNodes = GameData.generateDungeonFloor(saved.currentStageIndex)
        _uiState.update {
            it.copy(
                player = saved,
                dungeonNodes = floorNodes,
                currentNodeId = null,
                screen = GameScreen.DUNGEON_HUB,
                hubTab = HubTab.DUNGEON
            )
        }
    }

    fun startNewRun(soulId: String) {
        val soul = GameData.soulById(soulId)
        val talents = _uiState.value.talents
        val innate = (Random.nextInt(7, 11) + talents.innateBoostLv).coerceAtMost(10)
        // Grant an awakened starter 10-year/100-year serrated ring so the player immediately commands
        // animated serrated gear spirit rings and high-FPS elemental skills on Turn 1!
        val starterYears = if (innate >= 10) 128 else 88
        val starterSkill = GameData.generateSkillForElement(soul.element, starterYears, 0)
        val starterRing = SpiritRing(
            id = "starter_ring_${System.currentTimeMillis()}",
            slotIndex = 0,
            years = starterYears,
            element = soul.element,
            sourceBeast = "觉醒伴生魂灵",
            skill = starterSkill
        )

        val basePlayer = PlayerState(
            martialSoulId = soul.id,
            innatePower = innate,
            level = innate, // Douluo canon: Innate spirit power IS your starting soul rank!
            exp = 0,
            maxHp = soul.baseHp,
            hp = soul.baseHp,
            maxMp = soul.baseMp,
            mp = soul.baseMp,
            baseAtk = soul.baseAtk,
            baseDef = soul.baseDef,
            baseSpd = soul.baseSpd,
            baseCrit = soul.baseCrit,
            gold = 120 + talents.startingGoldLv * 120,
            potions = 3,
            rings = listOf(starterRing),
            absorbLimitBonusPct = talents.safeLimitLv * 0.15f,
            currentStageIndex = 0
        )
        val derived = CombatEngine.computeDerivedStats(basePlayer, talents)
        val readyPlayer = basePlayer.copy(hp = derived.maxHp, mp = derived.maxMp)
        val floor = GameData.generateDungeonFloor(0)

        storage.saveAll(readyPlayer, talents)
        audio.playAwakeningFanfare()

        _uiState.update {
            it.copy(
                player = readyPlayer,
                hasSavedRun = true,
                dungeonNodes = floor,
                currentNodeId = null,
                screen = GameScreen.DUNGEON_HUB,
                hubTab = HubTab.DUNGEON,
                lastBannerNotice = "武魂【${soul.name}】觉醒成功！先天魂力 ${innate} 级，伴生锯齿魂环已激活！"
            )
        }
    }

    fun getReachableNodeIds(): Set<String> {
        val state = _uiState.value
        val curId = state.currentNodeId
        return if (curId == null) {
            state.dungeonNodes.filter { it.row == 0 && !it.cleared }.map { it.id }.toSet()
        } else {
            val cur = state.dungeonNodes.firstOrNull { it.id == curId }
            cur?.nextIds?.toSet() ?: emptySet()
        }
    }

    fun enterDungeonNode(nodeId: String) {
        val state = _uiState.value
        if (nodeId !in getReachableNodeIds()) return
        val node = state.dungeonNodes.firstOrNull { it.id == nodeId } ?: return
        audio.playBlip()

        when (node.type) {
            NodeType.NORMAL_BEAST -> startCombat(node, elite = false, boss = false)
            NodeType.ELITE_BEAST -> startCombat(node, elite = true, boss = false)
            NodeType.BOSS -> startCombat(node, elite = true, boss = true)
            NodeType.EVENT -> {
                audio.playEventDiscover()
                val evt = GameData.generateEventForStage(state.player.currentStageIndex, state.player)
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        activeEvent = evt,
                        eventOutcomeText = null,
                        screen = GameScreen.EVENT
                    )
                }
            }
            NodeType.CAMPFIRE -> {
                audio.playHeal()
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        screen = GameScreen.CAMPFIRE
                    )
                }
            }
            NodeType.MERCHANT -> {
                audio.playCoinBuy()
                val stock = GameData.generateMerchantStock(state.player.currentStageIndex)
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        merchantItems = stock,
                        screen = GameScreen.MERCHANT
                    )
                }
            }
            NodeType.GOD_TRIAL -> {
                audio.playSpiritRingResonance(RingTier.MILLION_YEAR)
                _uiState.update { it.copy(screen = GameScreen.GOD_TRIAL_SELECT) }
            }
        }
    }

    private fun startCombat(node: DungeonNode?, elite: Boolean, boss: Boolean, customEnemy: CombatEnemy? = null, godTrial: Boolean = false) {
        val state = _uiState.value
        val enemy = customEnemy ?: CombatEngine.spawnEnemy(
            template = GameData.enemiesForStage(state.player.currentStageIndex, elite, boss),
            playerLevel = state.player.level,
            stageIndex = state.player.currentStageIndex
        )
        audio.playEncounterStart(isBoss = boss || godTrial)
        val updatedNodes = if (node != null) markCleared(state.dungeonNodes, node.id) else state.dungeonNodes
        _uiState.update {
            it.copy(
                currentNodeId = node?.id ?: it.currentNodeId,
                dungeonNodes = updatedNodes,
                combatEnemy = enemy,
                isPlayerTurn = true,
                shatterBuffTurns = 0,
                shatteredRingSlots = emptySet(),
                isGodTrialCombat = godTrial,
                combatLogs = listOf("遭遇【${enemy.template.name}】(${enemy.ringYears}年 · ${enemy.template.element.displayName})！"),
                floatingNumbers = emptyList(),
                screen = GameScreen.COMBAT
            )
        }
    }

    fun startGodTrialBattle(path: GodTrialPath) {
        val state = _uiState.value
        val nextTrial = (state.player.godTrialStage + 1).coerceIn(1, 9)
        val p = state.player.copy(godTrialPath = path)
        val template = GameData.godTrialBoss(path, nextTrial)
        val enemy = CombatEngine.spawnEnemy(template, max(95, p.level), 4)
        _uiState.update { it.copy(player = p) }
        audio.playSpiritRingResonance(RingTier.HUNDRED_THOUSAND_YEAR)
        startCombat(null, elite = true, boss = true, customEnemy = enemy, godTrial = true)
    }

    fun playerBasicAttack() {
        val state = _uiState.value
        if (!state.isPlayerTurn || state.combatEnemy == null) return
        val enemy = state.combatEnemy
        val player = state.player
        val soul = GameData.soulById(player.activeSoulId)
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns)

        val (dmg, isCrit) = CombatEngine.calculateSkillHitDamage(
            atk = stats.atk,
            skillMultiplier = 1.0f,
            ringYears = 0,
            isSameElement = false,
            skillBonusPct = 0f,
            enemyDef = enemy.def,
            armorPenPct = if (soul.form == SoulForm.TOOL) 0.15f else 0f,
            enemyArmorShred = enemy.status.armorShredTurns > 0,
            critChance = stats.critChance,
            critMult = stats.critMultiplier
        )

        audio.playBasicAttack(soul.element, isCrit)

        // Basic attack restores +14 MP
        val newMp = (player.mp + 14).coerceAtMost(stats.maxMp)
        var newHp = player.hp
        var newStatus = enemy.status

        // External bone passive (e.g. Eight Spider Lances vamp + poison)
        val ext = player.externalBone
        if (ext != null && ext.vampPct > 0f) {
            newHp = (newHp + (dmg * ext.vampPct).roundToInt()).coerceAtMost(stats.maxHp)
            if (ElementType.POISON in ext.elements) {
                newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 1).coerceAtMost(9))
            }
        }

        val updatedEnemy = enemy.copy(hp = (enemy.hp - dmg).coerceAtLeast(0), status = newStatus)
        val updatedPlayer = player.copy(hp = newHp, mp = newMp)

        emitVfx(VfxKind.ELEMENT_STRIKE, soul.element, toEnemy = true, intensity = if (isCrit) 1.2f else 0.85f)
        emitPopup(if (isCrit) "暴击 -$dmg!" else "-$dmg", isOnEnemy = true, isCrit = isCrit, colorHex = if (isCrit) 0xFFFFE082 else 0xFFFFFFFF)

        appendLog("普攻【${soul.name}】造成 $dmg 伤害${if (isCrit) "（暴击！）" else ""}，回复14魂力。")
        finalizePlayerAction(updatedPlayer, updatedEnemy)
    }

    fun playerCastRingSkill(ring: SpiritRing, useBonusSkill: Boolean = false) {
        val state = _uiState.value
        if (!state.isPlayerTurn || state.combatEnemy == null) return
        if (ring.slotIndex in state.shatteredRingSlots) return

        val skill = if (useBonusSkill && ring.bonusSkill != null) ring.bonusSkill else ring.skill
        val player = state.player
        val enemy = state.combatEnemy
        val soul = GameData.soulById(player.activeSoulId)
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns)

        val clashActive = SynergyId.ICE_FIRE_CLASH in stats.activeSynergies
        val mpCost = if (clashActive) (skill.mpCost * 1.30f).roundToInt() else skill.mpCost
        if (player.mp < mpCost) {
            audio.playFail()
            appendLog("魂力不足！释放【${skill.name}】需要 $mpCost 魂力。")
            return
        }

        val isSameElement = skill.element == soul.element || ring.element == soul.element
        var totalDmg = 0
        var anyCrit = false
        val hits = skill.hitCount.coerceAtLeast(1)

        repeat(hits) {
            val (hitDmg, crit) = CombatEngine.calculateSkillHitDamage(
                atk = stats.atk,
                skillMultiplier = skill.multiplier,
                ringYears = ring.years,
                isSameElement = isSameElement,
                skillBonusPct = stats.skillDmgBonus,
                enemyDef = enemy.def,
                armorPenPct = skill.armorPenPct,
                enemyArmorShred = enemy.status.armorShredTurns > 0,
                critChance = stats.critChance + if (skill.effectType == SkillEffectType.STUN_THUNDER) 0.12f else 0f,
                critMult = stats.critMultiplier
            )
            totalDmg += hitDmg
            if (crit) anyCrit = true
        }
        // Signature 2-Layer Spirit Ring Tier + Elemental Cast Audio!
        audio.playRingSkillCast(ring.tier, skill.element, anyCrit)

        // Ice-Fire Dual Polarity true damage bonus!
        var extraLog = ""
        if (SynergyId.ICE_FIRE_DUAL in stats.activeSynergies && (skill.element == ElementType.ICE || skill.element == ElementType.FIRE)) {
            val trueDmg = (totalDmg * 0.18f).roundToInt().coerceAtLeast(5)
            totalDmg += trueDmg
            extraLog += " [冰火双极+${trueDmg}真伤]"
        }

        var newHp = player.hp
        var newMp = (player.mp - mpCost).coerceAtLeast(0)
        var newShield = player.shield
        var newEnemyStatus = enemy.status

        // Skill secondary effects & 5 Synergy Resonances
        val controlBonus = if (soul.form == SoulForm.PLANT) 0.12f else 0f
        when (skill.effectType) {
            SkillEffectType.DRAIN_VAMP -> {
                val vitalBoost = if (SynergyId.VITAL_SPRING in stats.activeSynergies) 1.30f else 1f
                val heal = (totalDmg * skill.healPct * vitalBoost).roundToInt().coerceAtLeast(8)
                newHp = (newHp + heal).coerceAtMost(stats.maxHp)
                if (SynergyId.VITAL_SPRING in stats.activeSynergies) {
                    newMp = (newMp + (stats.maxMp * 0.10f).roundToInt()).coerceAtMost(stats.maxMp)
                    extraLog += " [生机滋养回蓝]"
                }
                if (Random.nextFloat() < skill.statusChance + controlBonus) {
                    newEnemyStatus = newEnemyStatus.copy(rootedTurns = 1)
                    extraLog += " [缠绕]"
                }
                emitPopup("+$heal HP", isOnEnemy = false, colorHex = 0xFF47D967)
            }
            SkillEffectType.SHIELD_SLAM -> {
                val addShield = (stats.maxHp * skill.shieldPct).roundToInt()
                newShield += addShield
                if (SynergyId.MAGMA_CRUSH in stats.activeSynergies) {
                    val magma = (addShield * 0.80f).roundToInt()
                    totalDmg += magma
                    extraLog += " [熔岩重压+$magma]"
                }
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(stunnedTurns = 1)
                    extraLog += " [眩晕]"
                }
                emitPopup("+$addShield 盾", isOnEnemy = false, colorHex = 0xFFF29D38)
            }
            SkillEffectType.BURN_STRIKE -> {
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(
                        burnStacks = (newEnemyStatus.burnStacks + 2).coerceAtMost(8),
                        burnAtkSnapshot = stats.atk
                    )
                    extraLog += " [灼烧+2]"
                }
                if (SynergyId.WIND_FLAME in stats.activeSynergies && newEnemyStatus.burnStacks > 0 && Random.nextFloat() < 0.35f) {
                    val detonate = (stats.atk * 0.55f * newEnemyStatus.burnStacks).roundToInt()
                    totalDmg += detonate
                    extraLog += " [风助火势引爆+$detonate]"
                }
            }
            SkillEffectType.FREEZE_STRIKE -> {
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(frozenTurns = 1)
                    extraLog += " [冰冻]"
                }
            }
            SkillEffectType.STUN_THUNDER -> {
                val stunProb = if (SynergyId.NEURO_SHOCK in stats.activeSynergies && newEnemyStatus.poisonStacks > 0) {
                    (skill.statusChance * 2f).coerceAtMost(0.95f)
                } else skill.statusChance
                if (Random.nextFloat() < stunProb) {
                    newEnemyStatus = newEnemyStatus.copy(stunnedTurns = 1)
                    extraLog += if (SynergyId.NEURO_SHOCK in stats.activeSynergies && newEnemyStatus.poisonStacks > 0) " [神经麻痹!]" else " [麻痹]"
                }
            }
            SkillEffectType.POISON_BLAST -> {
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(
                        poisonStacks = (newEnemyStatus.poisonStacks + 3).coerceAtMost(10),
                        armorShredTurns = 2
                    )
                    extraLog += " [剧毒+3]"
                }
            }
            SkillEffectType.ARMOR_SHRED -> {
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(armorShredTurns = 3)
                    extraLog += " [破甲]"
                }
            }
            SkillEffectType.HOLY_PURIFY_STRIKE -> {
                val addShield = (stats.maxHp * skill.shieldPct).roundToInt()
                val heal = (stats.maxHp * skill.healPct).roundToInt()
                newShield += addShield
                newHp = (newHp + heal).coerceAtMost(stats.maxHp)
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(blindTurns = 1)
                    extraLog += " [致盲]"
                }
            }
            SkillEffectType.CURSE_SIPHON -> {
                newMp = (newMp + 16).coerceAtMost(stats.maxMp)
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(curseTurns = 2)
                    extraLog += " [诅咒降攻]"
                }
            }
            else -> {}
        }

        // Grass + Earth synergy: Root Guard (+8% maxHP rock shield on Grass skills)
        if (skill.element == ElementType.GRASS && SynergyId.ROOT_GUARD in stats.activeSynergies) {
            val rootShield = (stats.maxHp * 0.08f).roundToInt()
            newShield += rootShield
            extraLog += " [根深蒂固+${rootShield}盾]"
        }

        // External bone passive vamp
        player.externalBone?.let { ext ->
            if (ext.vampPct > 0f) {
                newHp = (newHp + (totalDmg * ext.vampPct * 0.6f).roundToInt()).coerceAtMost(stats.maxHp)
            }
        }

        val updatedEnemy = enemy.copy(hp = (enemy.hp - totalDmg).coerceAtLeast(0), status = newEnemyStatus)
        val updatedPlayer = player.copy(hp = newHp, mp = newMp, shield = newShield)

        // Trigger signature Serrated Gear Ring Rise + Elemental High-FPS Particle Burst!
        emitVfx(
            kind = VfxKind.RING_CAST_RISE,
            element = skill.element,
            ringSlotIndex = ring.slotIndex,
            ringTier = ring.tier,
            toEnemy = true,
            intensity = if (anyCrit) 1.35f else 1.05f
        )
        emitPopup(
            text = if (anyCrit) "CRIT -$totalDmg!" else "-$totalDmg",
            isOnEnemy = true,
            isCrit = anyCrit,
            colorHex = if (anyCrit) 0xFFFFE082 else 0xFF80E5FF
        )

        val affLabel = if (isSameElement) "（同属+25%）" else ""
        appendLog("第${ring.slotIndex + 1}魂技【${skill.name}】$affLabel 造成 $totalDmg 伤害！$extraLog")
        finalizePlayerAction(updatedPlayer, updatedEnemy)
    }

    /**
     * Iconic Douluo "炸环" (Ring Shatter): fractures the highest available serrated gear ring
     * into 110+ spinning glowing tooth shards, dealing colossal blast damage & granting 2 turns of 2.25x-2.65x ATK!
     */
    fun playerShatterRing() {
        val state = _uiState.value
        if (!state.isPlayerTurn || state.combatEnemy == null) return
        val available = state.player.activeRings.filter { it.slotIndex !in state.shatteredRingSlots }
        val targetRing = available.maxByOrNull { it.years } ?: return

        val player = state.player
        val enemy = state.combatEnemy
        val soul = GameData.soulById(player.activeSoulId)
        val stats = CombatEngine.computeDerivedStats(player, state.talents, shatterBuffTurns = 2)

        audio.playRingShatter(targetRing.tier)
        val blastDmg = (stats.atk * (2.1f + targetRing.tier.statBonusPct * 1.4f)).roundToInt()
        val updatedEnemy = enemy.copy(hp = (enemy.hp - blastDmg).coerceAtLeast(0))
        val updatedPlayer = player.copy(mp = (player.mp + 30).coerceAtMost(stats.maxMp))

        _uiState.update {
            it.copy(
                shatterBuffTurns = 2,
                shatteredRingSlots = it.shatteredRingSlots + targetRing.slotIndex
            )
        }

        emitVfx(
            kind = VfxKind.RING_SHATTER,
            element = targetRing.element,
            ringSlotIndex = targetRing.slotIndex,
            ringTier = targetRing.tier,
            toEnemy = true,
            intensity = 1.6f
        )
        emitPopup("炸环 -$blastDmg!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFF4D6A)
        appendLog("【大须弥炸环】引爆第${targetRing.slotIndex + 1}环(${targetRing.tier.displayName})！造成 $blastDmg 毁灭爆伤，2回合攻击力暴涨！")
        finalizePlayerAction(updatedPlayer, updatedEnemy)
    }

    fun playerUsePotion() {
        val state = _uiState.value
        if (!state.isPlayerTurn || state.combatEnemy == null) return
        if (state.player.potions <= 0) {
            audio.playFail()
            return
        }
        val stats = CombatEngine.computeDerivedStats(state.player, state.talents, state.shatterBuffTurns)
        val healHp = (stats.maxHp * 0.45f).roundToInt()
        val healMp = (stats.maxMp * 0.35f).roundToInt()
        val p = state.player.copy(
            potions = state.player.potions - 1,
            hp = (state.player.hp + healHp).coerceAtMost(stats.maxHp),
            mp = (state.player.mp + healMp).coerceAtMost(stats.maxMp)
        )
        audio.playHeal()
        emitVfx(VfxKind.HEAL_BURST, ElementType.GRASS, toEnemy = false)
        emitPopup("+$healHp HP", isOnEnemy = false, colorHex = 0xFF47D967)
        appendLog("食用奥斯卡恢复大香肠，回复 $healHp 生命与 $healMp 魂力！")
        finalizePlayerAction(p, state.combatEnemy)
    }

    private fun finalizePlayerAction(updatedPlayer: PlayerState, updatedEnemy: CombatEnemy) {
        if (updatedEnemy.hp <= 0) {
            handleCombatVictory(updatedPlayer, updatedEnemy)
            return
        }

        _uiState.update {
            it.copy(
                player = updatedPlayer,
                combatEnemy = updatedEnemy,
                isPlayerTurn = false
            )
        }

        // Enemy turn after crisp VFX pause
        viewModelScope.launch {
            delay(620L)
            executeEnemyTurn()
        }
    }

    private fun executeEnemyTurn() {
        val state = _uiState.value
        val enemy0 = state.combatEnemy ?: return
        var player = state.player
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns)
        var enemy = enemy0
        var st = enemy.status

        // 1. Start-of-turn DoT: Poison (% max HP true damage) & Burn (ATK-based fire damage)
        if (st.poisonStacks > 0) {
            val poisonDmg = (enemy.maxHp * 0.025f * st.poisonStacks).roundToInt().coerceAtLeast(4)
            enemy = enemy.copy(hp = (enemy.hp - poisonDmg).coerceAtLeast(0))
            audio.playStatusTick(ElementType.POISON)
            emitVfx(VfxKind.STATUS_TICK, ElementType.POISON, toEnemy = true, intensity = 0.6f)
            emitPopup("毒 -$poisonDmg", isOnEnemy = true, colorHex = 0xFFB566FF)
            appendLog("剧毒发作，${enemy.template.name} 受到 $poisonDmg 真实伤害！")
            if (enemy.hp <= 0) {
                handleCombatVictory(player, enemy)
                return
            }
        }
        if (st.burnStacks > 0) {
            val burnBase = (max(stats.atk, st.burnAtkSnapshot) * 0.22f * st.burnStacks).roundToInt().coerceAtLeast(4)
            val burnCrit = SynergyId.WIND_FLAME in stats.activeSynergies && Random.nextFloat() < stats.critChance
            val burnDmg = if (burnCrit) (burnBase * stats.critMultiplier).roundToInt() else burnBase
            enemy = enemy.copy(hp = (enemy.hp - burnDmg).coerceAtLeast(0))
            audio.playStatusTick(ElementType.FIRE)
            emitVfx(VfxKind.STATUS_TICK, ElementType.FIRE, toEnemy = true, intensity = 0.6f)
            emitPopup(if (burnCrit) "灼暴 -$burnDmg" else "灼 -$burnDmg", isOnEnemy = true, colorHex = 0xFFFF6E40)
            appendLog("烈焰灼烧造成 $burnDmg 伤害！")
            if (enemy.hp <= 0) {
                handleCombatVictory(player, enemy)
                return
            }
        }

        // 2. Skip-turn control checks: Freeze / Stun / Root
        val skipped = when {
            st.frozenTurns > 0 -> {
                st = st.copy(frozenTurns = st.frozenTurns - 1)
                appendLog("${enemy.template.name} 处于【冰冻】状态，无法行动！")
                true
            }
            st.stunnedTurns > 0 -> {
                st = st.copy(stunnedTurns = st.stunnedTurns - 1)
                appendLog("${enemy.template.name} 被【眩晕麻痹】，跳过本回合！")
                true
            }
            st.rootedTurns > 0 -> {
                st = st.copy(rootedTurns = st.rootedTurns - 1)
                appendLog("${enemy.template.name} 被蓝银藤蔓【缠绕】挣脱失败！")
                true
            }
            else -> false
        }

        if (!skipped) {
            val isBlindMiss = st.blindTurns > 0 && Random.nextFloat() < 0.55f
            val isDodge = Random.nextFloat() < stats.dodgeChance
            if (isBlindMiss || isDodge) {
                audio.playDodge()
                emitPopup("闪避!", isOnEnemy = false, colorHex = 0xFF45E6C8)
                appendLog("身法灵动！闪避了 ${enemy.template.name} 的攻击！")
            } else {
                val isSpecial = (enemy.turnCounter % 3 == 2)
                val rawDmg = CombatEngine.calculateEnemyDamage(
                    enemyAtk = enemy.atk,
                    isSpecial = isSpecial,
                    playerDef = stats.def,
                    enemyCursed = st.curseTurns > 0
                )
                emitVfx(VfxKind.ENEMY_ATTACK, enemy.template.element, toEnemy = false, intensity = if (isSpecial) 1.2f else 0.9f)

                var remaining = rawDmg
                var newShield = player.shield
                if (newShield > 0) {
                    val absorbed = minOf(newShield, remaining)
                    newShield -= absorbed
                    remaining -= absorbed
                    audio.playShieldBlock()
                    // Magma Crush synergy: shield broken explodes 80% shield fire dmg back!
                    if (newShield == 0 && SynergyId.MAGMA_CRUSH in stats.activeSynergies) {
                        val blast = (absorbed * 0.80f).roundToInt().coerceAtLeast(8)
                        enemy = enemy.copy(hp = (enemy.hp - blast).coerceAtLeast(0))
                        emitPopup("熔岩 -$blast", isOnEnemy = true, colorHex = 0xFFFF5729)
                        appendLog("【熔岩重压】护盾碎裂反震 $blast 火伤！")
                    }
                } else {
                    audio.playEnemyHit(isSpecial)
                }
                var newHp = (player.hp - remaining).coerceAtLeast(0)

                // Evil Fire Phoenix Rebirth passive!
                val soul = GameData.soulById(player.activeSoulId)
                if (newHp <= 0 && soul.id == "evil_phoenix" && !player.phoenixRebirthUsed) {
                    newHp = (stats.maxHp * 0.45f).roundToInt()
                    player = player.copy(hp = newHp, shield = newShield, phoenixRebirthUsed = true)
                    emitVfx(VfxKind.HEAL_BURST, ElementType.FIRE, toEnemy = false)
                    emitPopup("浴火重生!", isOnEnemy = false, isCrit = true, colorHex = 0xFFFF5729)
                    appendLog("【邪火凤凰 · 浴火重生】触发！涅槃恢复45%生命！")
                } else {
                    player = player.copy(hp = newHp, shield = newShield)
                    emitPopup("-$rawDmg", isOnEnemy = false, colorHex = 0xFFFF3855)
                    val moveName = if (isSpecial) "【${enemy.template.specialSkillName}】" else "猛烈扑击"
                    appendLog("${enemy.template.name} 施展 $moveName，对你造成 $rawDmg 伤害！")
                }
            }
        }

        // Decrement debuff durations & advance enemy intent
        st = st.copy(
            curseTurns = (st.curseTurns - 1).coerceAtLeast(0),
            blindTurns = (st.blindTurns - 1).coerceAtLeast(0),
            armorShredTurns = (st.armorShredTurns - 1).coerceAtLeast(0)
        )
        val nextTurn = enemy.turnCounter + 1
        val nextIntent = if (nextTurn % 3 == 2) "高危：${enemy.template.specialSkillName}" else "准备撕咬扑击"
        enemy = enemy.copy(status = st, turnCounter = nextTurn, intentText = nextIntent)

        if (enemy.hp <= 0) {
            handleCombatVictory(player, enemy)
            return
        }

        if (player.hp <= 0) {
            handleDefeat(player)
            return
        }

        // Passive turn MP regen + tick shatter buff
        val nextMp = (player.mp + 8).coerceAtMost(stats.maxMp)
        val nextShatter = (_uiState.value.shatterBuffTurns - 1).coerceAtLeast(0)
        _uiState.update {
            it.copy(
                player = player.copy(mp = nextMp),
                combatEnemy = enemy,
                shatterBuffTurns = nextShatter,
                isPlayerTurn = true
            )
        }
    }

    private fun handleCombatVictory(player0: PlayerState, enemy: CombatEnemy) {
        audio.playVictory()
        var p = player0.copy(shield = 0)
        val state = _uiState.value
        val talents = state.talents

        val goldGain = when {
            enemy.template.isBoss -> 150 + p.currentStageIndex * 65
            enemy.template.isElite -> 80 + p.currentStageIndex * 35
            else -> 42 + p.currentStageIndex * 20
        }
        val expGain = when {
            enemy.template.isBoss -> 160 + p.currentStageIndex * 95
            enemy.template.isElite -> 95 + p.currentStageIndex * 55
            else -> 58 + p.currentStageIndex * 34
        }
        val innateExpMult = 1f + (p.innatePower - 7).coerceAtLeast(0) * 0.14f
        val totalExp = (expGain * innateExpMult).roundToInt()

        p = p.copy(
            gold = p.gold + goldGain,
            elitesSlain = p.elitesSlain + if (enemy.template.isElite) 1 else 0,
            bossesSlain = p.bossesSlain + if (enemy.template.isBoss) 1 else 0
        )

        // Growable External Spirit Bone (+500 years per Elite/Boss kill!)
        if ((enemy.template.isElite || enemy.template.isBoss) && p.externalBone != null) {
            val eb = p.externalBone!!
            p = p.copy(externalBone = eb.copy(years = (eb.years + 500).coerceAtMost(200_000)))
        }

        // Apply EXP & check level-ups (respecting 10-level breakthrough lock!)
        p = applyExpWithLevelLock(p, totalExp, talents)

        // God Trial Victory progression!
        if (state.isGodTrialCombat) {
            val nextTrialStage = p.godTrialStage + 1
            p = p.copy(godTrialStage = nextTrialStage)
            if (nextTrialStage >= 9) {
                // Ascend to God King! Award Divinity Points for Reincarnation
                val earnedDivinity = 12 + p.bossesSlain * 2 + p.activeRings.count { it.years >= 100_000 } * 3
                val newTalents = talents.copy(
                    divinityPoints = talents.divinityPoints + earnedDivinity,
                    totalGodAscensions = talents.totalGodAscensions + 1
                )
                p = p.copy(level = 100, ascendedGodKing = true)
                audio.playGodAscension()
                storage.saveAll(p, newTalents)
                _uiState.update {
                    it.copy(
                        player = p,
                        talents = newTalents,
                        combatEnemy = null,
                        screen = GameScreen.VICTORY_GOD_KING,
                        lastBannerNotice = "九考功成！你击败旧神晋升【至高神王】，结算 $earnedDivinity 轮回神格点！"
                    )
                }
                return
            } else {
                // Drop a high-tier ring from God Trial guardians too!
                val drop = CombatEngine.createRingDropFromEnemy(enemy, p.activeRings.size.coerceAtMost(8))
                storage.saveAll(p, talents)
                _uiState.update {
                    it.copy(
                        player = p,
                        combatEnemy = null,
                        pendingRingDrop = drop,
                        lastAbsorbMessage = null,
                        screen = GameScreen.RING_ABSORB,
                        lastBannerNotice = "通过${p.godTrialPath?.displayName}第${nextTrialStage}考！"
                    )
                }
                return
            }
        }

        // Standard Dungeon Boss/Elite/Normal drops
        var boneDrop: SpiritBone? = null
        if (enemy.template.isBoss || (enemy.template.isElite && Random.nextFloat() < 0.45f)) {
            boneDrop = GameData.generateSpiritBone(p.currentStageIndex, enemy.template.element)
            val existing = p.bones[boneDrop.slot]
            if (existing == null || boneDrop.years > existing.years) {
                p = p.copy(bones = p.bones + (boneDrop.slot to boneDrop))
            }
        }

        // Boss ALWAYS drops a serrated Spirit Ring; Elites 85% chance; Normal beasts 35% chance if locked or early
        val shouldDropRing = enemy.template.isBoss || enemy.template.isElite || p.isLevelLocked || Random.nextFloat() < 0.38f

        // Advance stage floor after defeating Floor Boss (or open God Trials on Stage 4 Boss)
        var nextNodes = state.dungeonNodes
        var nextNodeId = state.currentNodeId
        var stageNotice = "击败 ${enemy.template.name}！获得 +$goldGain 金魂币, +$totalExp 经验" +
            if (boneDrop != null) "，并融合【${boneDrop.name}】！" else "。"

        if (enemy.template.isBoss) {
            if (p.currentStageIndex < 4) {
                val nextStage = p.currentStageIndex + 1
                p = p.copy(currentStageIndex = nextStage)
                nextNodes = GameData.generateDungeonFloor(nextStage)
                nextNodeId = null
                stageNotice += " 已解锁新副本：【${GameData.dungeonStages[nextStage].name}】！"
            } else {
                stageNotice += " 终极海神岛已通关！现在可开启【四大神考】登顶神王！"
            }
        }

        storage.saveAll(p, talents)

        if (shouldDropRing) {
            val drop = CombatEngine.createRingDropFromEnemy(enemy, p.activeRings.size.coerceAtMost(8))
            audio.playRingDropCondense(RingTier.fromYears(drop.years))
            _uiState.update {
                it.copy(
                    player = p,
                    dungeonNodes = nextNodes,
                    currentNodeId = nextNodeId,
                    combatEnemy = null,
                    pendingRingDrop = drop,
                    pendingBoneDrop = boneDrop,
                    lastAbsorbMessage = null,
                    lastBannerNotice = stageNotice,
                    screen = GameScreen.RING_ABSORB
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    player = p,
                    dungeonNodes = nextNodes,
                    currentNodeId = nextNodeId,
                    combatEnemy = null,
                    pendingBoneDrop = boneDrop,
                    lastBannerNotice = stageNotice,
                    screen = GameScreen.DUNGEON_HUB
                )
            }
        }
    }

    private fun applyExpWithLevelLock(p0: PlayerState, expGain: Int, talents: ReincarnationTalents): PlayerState {
        var p = p0.copy(exp = p0.exp + expGain)
        while (p.exp >= p.expToNextLevel && p.level < 100 && !p.isLevelLocked) {
            p = p.copy(
                exp = p.exp - p.expToNextLevel,
                level = p.level + 1,
                maxHp = p.maxHp + 18 + p.level / 2,
                maxMp = p.maxMp + 6,
                baseAtk = p.baseAtk + 3 + p.level / 12,
                baseDef = p.baseDef + 2 + p.level / 18,
                baseSpd = p.baseSpd + if (p.level % 4 == 0) 1 else 0
            )
            val derived = CombatEngine.computeDerivedStats(p, talents)
            p = p.copy(hp = derived.maxHp, mp = derived.maxMp)
        }
        return p
    }

    /**
     * Absorb the dropped serrated gear Spirit Ring into a new slot or overwrite an existing slot.
     * Applies the exact over-limit success formula & converts 20% overwritten years into Heritage.
     */
    fun absorbPendingRing(targetSlotIndex: Int) {
        val state = _uiState.value
        val drop = state.pendingRingDrop ?: return
        var p = state.player
        val currentList = p.activeRings.toMutableList()
        val isOverwrite = targetSlotIndex < currentList.size

        val rate = CombatEngine.calculateAbsorptionSuccessRate(p, drop.years, targetSlotIndex, drop.isSacrifice)
        val roll = Random.nextInt(1, 101)
        val succeeded = roll <= rate

        if (succeeded) {
            val absorbedTier = RingTier.fromYears(drop.years)
            audio.playRingAbsorbSuccess(absorbedTier)
            val newRing = SpiritRing(
                id = "ring_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
                slotIndex = targetSlotIndex,
                years = drop.years,
                element = drop.element,
                secondaryElement = drop.secondaryElement,
                sourceBeast = drop.sourceBeast,
                skill = drop.skill,
                bonusSkill = drop.bonusSkill
            )
            var heritageGain = 0
            if (isOverwrite) {
                val oldRing = currentList[targetSlotIndex]
                heritageGain = (oldRing.years * 0.20f).roundToInt()
                currentList[targetSlotIndex] = newRing
            } else {
                currentList.add(newRing.copy(slotIndex = currentList.size))
            }

            p = if (p.usingTwinSoul && p.twinSoulId != null) {
                p.copy(twinRings = currentList, heritageYears = p.heritageYears + heritageGain)
            } else {
                p.copy(rings = currentList, heritageYears = p.heritageYears + heritageGain)
            }

            // If player was level-locked at 10/20/..90, absorbing unlocks breakthrough immediately!
            if (p.level < 100 && !p.isLevelLocked && p.exp >= p.expToNextLevel) {
                p = applyExpWithLevelLock(p, 0, state.talents)
            } else if (p.level in 10..90 && p.level % 10 == 0 && !p.isLevelLocked) {
                // Immediate breakthrough bump to next realm rank!
                p = applyExpWithLevelLock(p, p.expToNextLevel, state.talents)
            }

            val derived = CombatEngine.computeDerivedStats(p, state.talents)
            p = p.copy(hp = derived.maxHp, mp = derived.maxMp)
            storage.saveAll(p, state.talents)

            val msg = "吸收成功！获得【${newRing.tier.displayName} · ${newRing.years}年】锯齿魂环！" +
                if (heritageGain > 0) " 旧环20%年限(+${heritageGain}年)化作底蕴！" else ""
            _uiState.update {
                it.copy(
                    player = p,
                    pendingRingDrop = null,
                    lastBannerNotice = msg,
                    screen = if (p.currentStageIndex == 4 && p.bossesSlain >= 5 && p.godTrialPath == null) GameScreen.GOD_TRIAL_SELECT else GameScreen.DUNGEON_HUB
                )
            }
        } else {
            audio.playRingAbsorbFail()
            // Over-limit backlash: ring shatters and -10% max HP penalty (recoverable at Campfire)
            val newPenalty = (p.backlashPenaltyPct + 0.10f).coerceAtMost(0.35f)
            p = p.copy(backlashPenaltyPct = newPenalty)
            val derived = CombatEngine.computeDerivedStats(p, state.talents)
            p = p.copy(hp = p.hp.coerceAtMost(derived.maxHp))
            storage.saveAll(p, state.talents)

            _uiState.update {
                it.copy(
                    player = p,
                    pendingRingDrop = null,
                    lastBannerNotice = "越级吸收反噬！(判定 $roll > 成功率 $rate%) 魂环消散，生命上限暂时降低10%（可在营地疗伤恢复）。",
                    screen = GameScreen.DUNGEON_HUB
                )
            }
        }
    }

    fun discardPendingRing() {
        audio.playBlip()
        val state = _uiState.value
        val drop = state.pendingRingDrop
        val heritageGain = ((drop?.years ?: 0) * 0.10f).roundToInt()
        val p = state.player.copy(heritageYears = state.player.heritageYears + heritageGain)
        storage.saveAll(p, state.talents)
        _uiState.update {
            it.copy(
                player = p,
                pendingRingDrop = null,
                lastBannerNotice = "放弃吸收，炼化残余魂力获得 +$heritageGain 年底蕴。",
                screen = GameScreen.DUNGEON_HUB
            )
        }
    }

    fun chooseEventOption(optionId: String) {
        val state = _uiState.value
        val evt = state.activeEvent ?: return
        var p = state.player
        val stats = CombatEngine.computeDerivedStats(p, state.talents)
        var outcome = ""

        when (optionId) {
            "limit_up" -> {
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.22f)
                outcome = "玉小刚倾囊相授！魂环安全吸收上限永久 +22%！"
            }
            "exp_up" -> {
                p = applyExpWithLevelLock(p, 140 + p.currentStageIndex * 90, state.talents)
                p = p.copy(mp = (p.mp + (stats.maxMp * 0.35f).roundToInt()).coerceAtMost(stats.maxMp))
                outcome = "经脉通明，魂力大涨并回复大量状态！"
            }
            "take_ice_fire" -> {
                p = p.copy(iceFireHarmonized = true, absorbLimitBonusPct = p.absorbLimitBonusPct + 0.25f)
                outcome = "冰火炼金身成功！彻底解除【冰火排斥】，激活【冰火双极】真伤且吸收上限 +25%！"
            }
            "take_vital" -> {
                p = p.copy(maxHp = (p.maxHp * 1.25f).roundToInt())
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = d.maxHp, mp = d.maxMp)
                outcome = "服下绮罗郁金香，生命上限暴涨25%并恢复至巅峰！"
            }
            "evolve_now" -> {
                if (p.gold >= 80) {
                    p = p.copy(gold = p.gold - 80, isEvolved = true)
                    val soul = GameData.soulById(p.martialSoulId)
                    val d = CombatEngine.computeDerivedStats(p, state.talents)
                    p = p.copy(hp = d.maxHp, mp = d.maxMp)
                    outcome = "血脉蜕变！武魂进化为终极形态【${soul.evolvedName}】，全属性飙升22%！"
                } else {
                    outcome = "金魂币不足80，未能激活血脉晶石。"
                }
            }
            "absorb_shard" -> {
                p = p.copy(gold = p.gold + 120, hp = (p.hp + (stats.maxHp * 0.4f).roundToInt()).coerceAtMost(stats.maxHp))
                outcome = "吸收外围晶石微光，获得120金魂币并恢复40%生命。"
            }
            "awaken_twin" -> {
                val secondId = if (p.martialSoulId == "clear_sky_hammer") "six_winged_angel" else "clear_sky_hammer"
                val secondSoul = GameData.soulById(secondId)
                val bonusRing = SpiritRing(
                    id = "twin_init_${System.currentTimeMillis()}",
                    slotIndex = 0,
                    years = 1500,
                    element = secondSoul.element,
                    sourceBeast = "双生本命魂灵",
                    skill = GameData.generateSkillForElement(secondSoul.element, 1500, 0)
                )
                p = p.copy(twinSoulId = secondId, twinRings = listOf(bonusRing))
                outcome = "左手神光冲霄！觉醒双生武魂【${secondSoul.name}】，可在魂环殿自由切换！"
            }
            "refine_main" -> {
                p = p.copy(heritageYears = p.heritageYears + 8000, baseCrit = (p.baseCrit + 0.06f).coerceAtMost(0.6f))
                outcome = "秘泉能量反哺主武魂，底蕴 +8000年，暴击率 +6%！"
            }
            "pick_spider" -> {
                p = p.copy(externalBone = GameData.externalBoneSpiderLances())
                outcome = "融合稀有可成长外附魂骨【八蛛矛】！击杀精英与Boss将不断进化！"
            }
            "pick_wings" -> {
                p = p.copy(externalBone = GameData.externalBoneFireWings())
                outcome = "融合稀有可成长外附魂骨【火龙翼】！闪避与火伤巨幅提升！"
            }
            "accept_sacrifice" -> {
                val soul = GameData.soulById(p.activeSoulId)
                val drop = PendingRingDrop(
                    years = 100_000,
                    element = soul.element,
                    secondaryElement = ElementType.LIGHT,
                    sourceBeast = "十万年柔骨灵兽(献祭)",
                    skill = GameData.generateSkillForElement(soul.element, 100_000, p.activeRings.size.coerceAtMost(8), false),
                    bonusSkill = GameData.generateSkillForElement(ElementType.LIGHT, 100_000, p.activeRings.size.coerceAtMost(8), true),
                    isSacrifice = true
                )
                storage.saveAll(p, state.talents)
                audio.playRingDropCondense(RingTier.HUNDRED_THOUSAND_YEAR)
                _uiState.update {
                    it.copy(
                        player = p,
                        activeEvent = null,
                        pendingRingDrop = drop,
                        screen = GameScreen.RING_ABSORB
                    )
                }
                return
            }
            "save_beast" -> {
                val bone = GameData.generateSpiritBone(4, ElementType.LIGHT)
                p = p.copy(gold = p.gold + 240, bones = p.bones + (bone.slot to bone))
                outcome = "灵兽感激离去，留下【${bone.name}】与240金魂币！"
            }
        }

        audio.playLevelUp()
        storage.saveAll(p, state.talents)
        _uiState.update { it.copy(player = p, eventOutcomeText = outcome) }
    }

    fun closeEventToHub() {
        audio.playUiTap()
        _uiState.update { it.copy(activeEvent = null, eventOutcomeText = null, screen = GameScreen.DUNGEON_HUB) }
    }

    fun campfireAction(mode: String) {
        val state = _uiState.value
        var p = state.player
        val stats = CombatEngine.computeDerivedStats(p, state.talents)
        var notice = ""
        when (mode) {
            "HEAL" -> {
                audio.playHeal()
                p = p.copy(hp = stats.maxHp, mp = stats.maxMp, backlashPenaltyPct = 0f)
                notice = "营地疗伤完毕！生命、魂力回满，越级吸收反噬暗伤已彻底痊愈！"
            }
            "MEDITATE" -> {
                audio.playLevelUp()
                val gain = 120 + p.currentStageIndex * 75
                p = applyExpWithLevelLock(p, gain, state.talents)
                p = p.copy(mp = stats.maxMp)
                notice = "篝火冥想修炼，获得 +$gain 经验与满额魂力！"
            }
            "FORGE_RING" -> {
                audio.playRingForge()
                val upgraded = p.activeRings.map { r -> r.copy(years = (r.years * 1.18f).roundToInt()) }
                p = if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = upgraded) else p.copy(rings = upgraded)
                notice = "淬炼锯齿魂环！所有已装备魂环年限提升 18%！"
            }
        }
        storage.saveAll(p, state.talents)
        _uiState.update { it.copy(player = p, lastBannerNotice = notice, screen = GameScreen.DUNGEON_HUB) }
    }

    fun buyMerchantItem(itemId: String) {
        val state = _uiState.value
        val item = state.merchantItems.firstOrNull { it.id == itemId && !it.purchased } ?: return
        var p = state.player
        if (p.gold < item.cost) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "金魂币不足！需要 ${item.cost} 金魂币。") }
            return
        }

        p = p.copy(gold = p.gold - item.cost)
        var notice = "购买成功：【${item.name}】！"
        when (item.type) {
            "POTION" -> {
                audio.playCoinBuy()
                p = p.copy(potions = p.potions + 2)
            }
            "HERB_LIMIT" -> {
                audio.playCoinBuy()
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.18f)
            }
            "BONE" -> {
                audio.playSpiritRingResonance(RingTier.THOUSAND_YEAR)
                val b = GameData.generateSpiritBone(p.currentStageIndex)
                p = p.copy(bones = p.bones + (b.slot to b))
                notice = "开启魂骨匣，装备【${b.name}】！"
            }
            "RING_POLISH" -> {
                audio.playRingForge()
                val polished = p.activeRings.map { it.copy(years = (it.years * 1.25f).roundToInt()) }
                p = if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = polished) else p.copy(rings = polished)
                notice = "锯齿魂环锻造成功，全体魂环年限暴涨 25%！"
            }
        }

        storage.saveAll(p, state.talents)
        val updatedStock = state.merchantItems.map { if (it.id == itemId) it.copy(purchased = true) else it }
        _uiState.update { it.copy(player = p, merchantItems = updatedStock, lastBannerNotice = notice) }
    }

    fun toggleTwinMartialSoul() {
        val state = _uiState.value
        val p = state.player
        if (p.twinSoulId == null) return
        audio.playTwinSoulSwap()
        val toggled = p.copy(usingTwinSoul = !p.usingTwinSoul)
        storage.saveAll(toggled, state.talents)
        _uiState.update { it.copy(player = toggled, lastBannerNotice = "已切换武魂：【${GameData.soulById(toggled.activeSoulId).name}】！") }
    }

    fun upgradeReincarnationTalent(talentKey: String) {
        val state = _uiState.value
        val t = state.talents
        val cost = 3
        if (t.divinityPoints < cost) {
            audio.playFail()
            return
        }
        val next = when (talentKey) {
            "innate" -> if (t.innateBoostLv < 3) t.copy(divinityPoints = t.divinityPoints - cost, innateBoostLv = t.innateBoostLv + 1) else t
            "limit" -> if (t.safeLimitLv < 5) t.copy(divinityPoints = t.divinityPoints - cost, safeLimitLv = t.safeLimitLv + 1) else t
            "gold" -> if (t.startingGoldLv < 5) t.copy(divinityPoints = t.divinityPoints - cost, startingGoldLv = t.startingGoldLv + 1) else t
            "gear" -> if (t.gearResonanceLv < 5) t.copy(divinityPoints = t.divinityPoints - cost, gearResonanceLv = t.gearResonanceLv + 1) else t
            "crit" -> if (t.critMasteryLv < 5) t.copy(divinityPoints = t.divinityPoints - cost, critMasteryLv = t.critMasteryLv + 1) else t
            else -> t
        }
        if (next != t) {
            audio.playLevelUp()
            storage.saveAll(if (state.hasSavedRun) state.player else null, next)
            _uiState.update { it.copy(talents = next) }
        }
    }

    private fun handleDefeat(player: PlayerState) {
        audio.playFail()
        // Award consolation Divinity Points based on progression so every run fuels reincarnation!
        val earned = (player.bossesSlain * 2 + player.level / 15).coerceAtLeast(1)
        val newTalents = _uiState.value.talents.copy(divinityPoints = _uiState.value.talents.divinityPoints + earned)
        storage.clearActiveRun()
        storage.saveAll(null, newTalents)
        _uiState.update {
            it.copy(
                player = player,
                talents = newTalents,
                hasSavedRun = false,
                combatEnemy = null,
                screen = GameScreen.DEFEAT,
                lastBannerNotice = "虽败犹荣！本轮探索沉淀了 $earned 点轮回神格点。"
            )
        }
    }

    fun exportSaveCode(): String {
        val s = _uiState.value
        return storage.exportSaveCode(if (s.hasSavedRun) s.player else null, s.talents)
    }

    fun importSaveCode(code: String): Boolean {
        val result = storage.importSaveCode(code) ?: return false
        val (p, t) = result
        audio.playLevelUp()
        _uiState.update {
            it.copy(
                talents = t,
                player = p ?: it.player,
                hasSavedRun = p != null,
                dungeonNodes = if (p != null) GameData.generateDungeonFloor(p.currentStageIndex) else it.dungeonNodes
            )
        }
        return true
    }

    private fun markCleared(nodes: List<DungeonNode>, id: String): List<DungeonNode> =
        nodes.map { if (it.id == id) it.copy(cleared = true) else it }

    private fun appendLog(msg: String) {
        _uiState.update { it.copy(combatLogs = (listOf(msg) + it.combatLogs).take(6)) }
    }

    private fun emitVfx(
        kind: VfxKind,
        element: ElementType,
        ringSlotIndex: Int = -1,
        ringTier: RingTier? = null,
        toEnemy: Boolean = true,
        intensity: Float = 1f
    ) {
        val evt = VfxBurstEvent(
            id = vfxSeq++,
            kind = kind,
            element = element,
            ringSlotIndex = ringSlotIndex,
            ringTier = ringTier,
            toEnemy = toEnemy,
            intensity = intensity
        )
        _uiState.update { it.copy(latestVfx = evt) }
    }

    private fun emitPopup(text: String, isOnEnemy: Boolean, isCrit: Boolean = false, colorHex: Long) {
        val pop = FloatingNumberEvent(
            id = vfxSeq++,
            text = text,
            isOnEnemy = isOnEnemy,
            isCrit = isCrit,
            colorHex = colorHex
        )
        _uiState.update { it.copy(floatingNumbers = (it.floatingNumbers.takeLast(3) + pop)) }
    }
}
