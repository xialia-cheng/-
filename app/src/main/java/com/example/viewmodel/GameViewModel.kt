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
    val eventOutcomeIsNegative: Boolean = false,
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

    fun playDifficultyPreviewSound(difficulty: GameDifficulty) {
        audio.playDifficultySelect(difficulty)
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
        val clampedStage = saved.currentStageIndex.coerceIn(0, GameData.dungeonStages.lastIndex)
        val safePlayer = saved.copy(currentStageIndex = clampedStage)
        val topTier = safePlayer.activeRings.maxByOrNull { it.years }?.tier ?: RingTier.HUNDRED_YEAR
        audio.playSpiritRingResonance(topTier)
        val floorNodes = GameData.generateDungeonFloor(clampedStage)
        _uiState.update {
            it.copy(
                player = safePlayer,
                dungeonNodes = floorNodes,
                currentNodeId = null,
                screen = GameScreen.DUNGEON_HUB,
                hubTab = HubTab.DUNGEON
            )
        }
    }

    fun startNewRun(soulId: String, difficulty: GameDifficulty = GameDifficulty.NORMAL) {
        val soul = GameData.soulById(soulId)
        val talents = _uiState.value.talents
        val innate = (Random.nextInt(7, 11) + talents.innateBoostLv).coerceAtMost(10)
        val starterYears = if (innate >= 10) 128 else 88
        val starterSkill = GameData.generateSkillForElement(
            element = soul.element,
            years = starterYears,
            slotIndex = 0,
            excludeBaseNames = emptySet()
        )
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
            difficulty = difficulty,
            innatePower = innate,
            level = innate,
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
            potions = if (difficulty == GameDifficulty.SHURA) 2 else 3,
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
                lastBannerNotice = "【${difficulty.displayName}】武魂【${soul.name}】觉醒！先天魂力 ${innate} 级，伴生锯齿环【${starterSkill.name}】已燃起！"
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
        val player = state.player

        // Unpredictable mid-journey sudden random encounter on non-Boss combat trails!
        // Reduces pure predictable selection and injects roguelike tension & negative fates.
        if ((node.type == NodeType.NORMAL_BEAST || node.type == NodeType.ELITE_BEAST) && node.row >= 1) {
            if (Random.nextFloat() < player.difficulty.suddenEncounterChance) {
                val suddenEvt = GameData.generateEventForStage(
                    stageIndex = player.currentStageIndex,
                    player = player,
                    forceSudden = true
                )
                openEventScreen(node, suddenEvt)
                return
            }
        }

        when (node.type) {
            NodeType.NORMAL_BEAST -> startCombat(node, elite = false, boss = false)
            NodeType.ELITE_BEAST -> startCombat(node, elite = true, boss = false)
            NodeType.BOSS -> startCombat(node, elite = true, boss = true)

            NodeType.MYSTERY_FOG -> {
                // Unknown Fog Tile: hidden outcome rolled only upon stepping inside!
                val roll = Random.nextFloat()
                when {
                    roll < 0.44f -> {
                        val evt = GameData.generateEventForStage(player.currentStageIndex, player, forceSudden = true)
                        openEventScreen(node, evt)
                    }
                    roll < 0.72f -> {
                        // Sudden Elite Beast Ambush out of the fog!
                        startCombat(node, elite = true, boss = false, audioMode = "AMBUSH")
                    }
                    roll < 0.88f -> {
                        val evt = GameData.generateEventForStage(player.currentStageIndex, player, forceSudden = false)
                        openEventScreen(node, evt)
                    }
                    roll < 0.94f -> {
                        audio.playCampfireOpen()
                        _uiState.update {
                            it.copy(
                                currentNodeId = node.id,
                                dungeonNodes = markCleared(it.dungeonNodes, node.id),
                                screen = GameScreen.CAMPFIRE
                            )
                        }
                    }
                    else -> {
                        audio.playMerchantOpen()
                        val stock = GameData.generateMerchantStock(player.currentStageIndex)
                        _uiState.update {
                            it.copy(
                                currentNodeId = node.id,
                                dungeonNodes = markCleared(it.dungeonNodes, node.id),
                                merchantItems = stock,
                                lastBannerNotice = "拨开迷雾，竟撞见一名神出鬼没的黑市行商！",
                                screen = GameScreen.MERCHANT
                            )
                        }
                    }
                }
            }

            NodeType.EVENT -> {
                val evt = GameData.generateEventForStage(player.currentStageIndex, player, forceSudden = false)
                openEventScreen(node, evt)
            }

            NodeType.CAMPFIRE -> {
                audio.playCampfireOpen()
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        screen = GameScreen.CAMPFIRE
                    )
                }
            }

            NodeType.MERCHANT -> {
                audio.playMerchantOpen()
                val stock = GameData.generateMerchantStock(player.currentStageIndex)
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        merchantItems = stock,
                        lastBannerNotice = null,
                        screen = GameScreen.MERCHANT
                    )
                }
            }

            NodeType.GOD_TRIAL -> {
                audio.playGodTrialStart()
                _uiState.update { it.copy(screen = GameScreen.GOD_TRIAL_SELECT) }
            }
        }
    }

    private fun openEventScreen(node: DungeonNode, evt: DungeonEvent) {
        when (evt.tone) {
            EventTone.AMBUSH -> audio.playAmbushAlarm()
            EventTone.CALAMITY -> audio.playNegativeEvent()
            EventTone.MYSTERY, EventTone.FORTUNE -> audio.playEventDiscover()
        }
        _uiState.update {
            it.copy(
                currentNodeId = node.id,
                dungeonNodes = markCleared(it.dungeonNodes, node.id),
                activeEvent = evt,
                eventOutcomeText = null,
                eventOutcomeIsNegative = false,
                screen = GameScreen.EVENT
            )
        }
    }

    private fun startCombat(
        node: DungeonNode?,
        elite: Boolean,
        boss: Boolean,
        customEnemy: CombatEnemy? = null,
        godTrial: Boolean = false,
        audioMode: String = "STANDARD"
    ) {
        val state = _uiState.value
        val enemy = customEnemy ?: CombatEngine.spawnEnemy(
            template = GameData.enemiesForStage(state.player.currentStageIndex, elite, boss),
            playerLevel = state.player.level,
            stageIndex = state.player.currentStageIndex,
            difficulty = state.player.difficulty
        )
        when (audioMode) {
            "GOD_TRIAL" -> audio.playGodTrialStart()
            "AMBUSH" -> audio.playAmbushAlarm()
            else -> audio.playEncounterStart(isBoss = boss || godTrial)
        }
        val updatedNodes = if (node != null) markCleared(state.dungeonNodes, node.id) else state.dungeonNodes
        val openingLine = if (enemy.template.introQuote.isNotBlank()) {
            "${enemy.template.introQuote}（${enemy.template.name} · ${enemy.ringYears}年）"
        } else {
            "遭遇【${enemy.template.name}】(${enemy.ringYears}年 · ${enemy.template.element.displayName})！"
        }
        _uiState.update {
            it.copy(
                currentNodeId = node?.id ?: it.currentNodeId,
                dungeonNodes = updatedNodes,
                combatEnemy = enemy,
                isPlayerTurn = true,
                shatterBuffTurns = 0,
                shatteredRingSlots = emptySet(),
                isGodTrialCombat = godTrial,
                activeEvent = null,
                eventOutcomeText = null,
                combatLogs = listOf(openingLine),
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
        val enemy = CombatEngine.spawnEnemy(
            template = template,
            playerLevel = max(95, p.level),
            stageIndex = GameData.dungeonStages.lastIndex,
            difficulty = p.difficulty
        )
        _uiState.update { it.copy(player = p) }
        startCombat(null, elite = true, boss = true, customEnemy = enemy, godTrial = true, audioMode = "GOD_TRIAL")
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

        val newMp = (player.mp + 14).coerceAtMost(stats.maxMp)
        var newHp = player.hp
        var newStatus = enemy.status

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

        val soulTitle = if (player.isEvolved) soul.evolvedName else soul.name
        appendLog("催动【$soulTitle】平A突袭，斩出 $dmg 伤害${if (isCrit) "（要害暴击！）" else ""}，回聚14点魂力。")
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
            appendLog("经脉魂力不足！释放【${skill.name}】需 $mpCost 魂力。")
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
        audio.playRingSkillCast(ring.tier, skill.element, anyCrit)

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

        // Apply optional secondary shield/heal attached to diverse catalog skills
        if (skill.effectType != SkillEffectType.SHIELD_SLAM && skill.effectType != SkillEffectType.HOLY_PURIFY_STRIKE && skill.shieldPct > 0f) {
            newShield += (stats.maxHp * skill.shieldPct).roundToInt()
        }
        if (skill.effectType != SkillEffectType.DRAIN_VAMP && skill.effectType != SkillEffectType.HOLY_PURIFY_STRIKE && skill.healPct > 0f) {
            newHp = (newHp + (stats.maxHp * skill.healPct).roundToInt()).coerceAtMost(stats.maxHp)
        }

        if (skill.element == ElementType.GRASS && SynergyId.ROOT_GUARD in stats.activeSynergies) {
            val rootShield = (stats.maxHp * 0.08f).roundToInt()
            newShield += rootShield
            extraLog += " [根深蒂固+${rootShield}盾]"
        }

        player.externalBone?.let { ext ->
            if (ext.vampPct > 0f) {
                newHp = (newHp + (totalDmg * ext.vampPct * 0.6f).roundToInt()).coerceAtMost(stats.maxHp)
            }
        }

        val updatedEnemy = enemy.copy(hp = (enemy.hp - totalDmg).coerceAtLeast(0), status = newEnemyStatus)
        val updatedPlayer = player.copy(hp = newHp, mp = newMp, shield = newShield)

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

        val affLabel = if (isSameElement) "（本源共鸣+25%）" else ""
        appendLog("第${ring.slotIndex + 1}魂环骤亮！释放【${skill.name}】$affLabel 轰出 $totalDmg 伤害！$extraLog")
        finalizePlayerAction(updatedPlayer, updatedEnemy)
    }

    fun playerShatterRing() {
        val state = _uiState.value
        if (!state.isPlayerTurn || state.combatEnemy == null) return
        val available = state.player.activeRings.filter { it.slotIndex !in state.shatteredRingSlots }
        val targetRing = available.maxByOrNull { it.years } ?: return

        val player = state.player
        val enemy = state.combatEnemy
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
        appendLog("【大须弥炸环】强行震碎第${targetRing.slotIndex + 1}环(${targetRing.tier.displayName})！狂暴魂力炸出 $blastDmg 毁灭伤，2回合攻势暴走！")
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
        val healMult = state.player.difficulty.healMult
        val healHp = (stats.maxHp * 0.45f * healMult).roundToInt().coerceAtLeast(20)
        val healMp = (stats.maxMp * 0.35f * healMult).roundToInt().coerceAtLeast(15)
        val p = state.player.copy(
            potions = state.player.potions - 1,
            hp = (state.player.hp + healHp).coerceAtMost(stats.maxHp),
            mp = (state.player.mp + healMp).coerceAtMost(stats.maxMp)
        )
        audio.playHeal()
        emitVfx(VfxKind.HEAL_BURST, ElementType.GRASS, toEnemy = false)
        emitPopup("+$healHp HP", isOnEnemy = false, colorHex = 0xFF47D967)
        appendLog("咬下一口奥斯卡特制恢复大香肠，温热魂力瞬间回复 $healHp 生命与 $healMp 魂力！")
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

        // 1. Start-of-turn DoT: Poison & Burn
        if (st.poisonStacks > 0) {
            val poisonDmg = (enemy.maxHp * 0.025f * st.poisonStacks).roundToInt().coerceAtLeast(4)
            enemy = enemy.copy(hp = (enemy.hp - poisonDmg).coerceAtLeast(0))
            audio.playStatusTick(ElementType.POISON)
            emitVfx(VfxKind.STATUS_TICK, ElementType.POISON, toEnemy = true, intensity = 0.6f)
            emitPopup("毒 -$poisonDmg", isOnEnemy = true, colorHex = 0xFFB566FF)
            appendLog("碧磷剧毒攻心，${enemy.template.name} 承受 $poisonDmg 无视护甲真伤！")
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
            appendLog("烈焰余烬灼烧，令敌方再受 $burnDmg 火伤！")
            if (enemy.hp <= 0) {
                handleCombatVictory(player, enemy)
                return
            }
        }

        // 2. Skip-turn control checks with dedicated crystalline lock-down sound!
        val skipped = when {
            st.frozenTurns > 0 -> {
                st = st.copy(frozenTurns = st.frozenTurns - 1)
                audio.playControlLocked()
                appendLog("极寒霜晶封锁全身！${enemy.template.name} 动弹不得，错失本回合！")
                true
            }
            st.stunnedTurns > 0 -> {
                st = st.copy(stunnedTurns = st.stunnedTurns - 1)
                audio.playControlLocked()
                appendLog("雷霆麻痹震荡经脉！${enemy.template.name} 陷入眩晕无法出手！")
                true
            }
            st.rootedTurns > 0 -> {
                st = st.copy(rootedTurns = st.rootedTurns - 1)
                audio.playControlLocked()
                appendLog("蓝银藤蔓死死锁住四肢！${enemy.template.name} 挣脱失败！")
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
                appendLog("鬼影迷踪步法展开，毫厘之差避开了 ${enemy.template.name} 的致命扑杀！")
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
                    if (newShield == 0 && SynergyId.MAGMA_CRUSH in stats.activeSynergies) {
                        val blast = (absorbed * 0.80f).roundToInt().coerceAtLeast(8)
                        enemy = enemy.copy(hp = (enemy.hp - blast).coerceAtLeast(0))
                        emitPopup("熔岩 -$blast", isOnEnemy = true, colorHex = 0xFFFF5729)
                        appendLog("【熔岩重压】护盾碎裂反震 $blast 烈焰反伤！")
                    }
                } else {
                    audio.playEnemyHit(isSpecial)
                }
                var newHp = (player.hp - remaining).coerceAtLeast(0)

                val soul = GameData.soulById(player.activeSoulId)
                if (newHp <= 0 && soul.id == "evil_phoenix" && !player.phoenixRebirthUsed) {
                    newHp = (stats.maxHp * 0.45f).roundToInt()
                    player = player.copy(hp = newHp, shield = newShield, phoenixRebirthUsed = true)
                    audio.playHeal()
                    emitVfx(VfxKind.HEAL_BURST, ElementType.FIRE, toEnemy = false)
                    emitPopup("浴火重生!", isOnEnemy = false, isCrit = true, colorHex = 0xFFFF5729)
                    appendLog("【邪火凤凰 · 浴火重生】凤鸣九霄！于绝境烈焰中涅槃回复45%生命！")
                } else {
                    player = player.copy(hp = newHp, shield = newShield)
                    emitPopup("-$rawDmg", isOnEnemy = false, colorHex = 0xFFFF3855)
                    val moveName = if (isSpecial) "杀招【${enemy.template.specialSkillName}】" else "凶悍猛扑"
                    appendLog("${enemy.template.name} 爆发 $moveName，重创你 $rawDmg 点生命！")
                }
            }
        }

        st = st.copy(
            curseTurns = (st.curseTurns - 1).coerceAtLeast(0),
            blindTurns = (st.blindTurns - 1).coerceAtLeast(0),
            armorShredTurns = (st.armorShredTurns - 1).coerceAtLeast(0)
        )
        val nextTurn = enemy.turnCounter + 1
        val nextIntent = if (nextTurn % 3 == 2) "高危杀招：${enemy.template.specialSkillName}" else "伺机扑杀"
        enemy = enemy.copy(status = st, turnCounter = nextTurn, intentText = nextIntent)

        if (enemy.hp <= 0) {
            handleCombatVictory(player, enemy)
            return
        }

        if (player.hp <= 0) {
            handleDefeat(player)
            return
        }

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
        var p = player0.copy(shield = 0)
        val state = _uiState.value
        val talents = state.talents
        val maxStageIdx = GameData.dungeonStages.lastIndex

        val goldGain = when {
            enemy.template.isBoss -> 155 + p.currentStageIndex * 58
            enemy.template.isElite -> 85 + p.currentStageIndex * 32
            else -> 44 + p.currentStageIndex * 18
        }
        val expGain = when {
            enemy.template.isBoss -> 155 + p.currentStageIndex * 82
            enemy.template.isElite -> 92 + p.currentStageIndex * 46
            else -> 54 + p.currentStageIndex * 28
        }
        val innateExpMult = 1f + (p.innatePower - 7).coerceAtLeast(0) * 0.14f
        val totalExp = (expGain * innateExpMult).roundToInt()

        p = p.copy(
            gold = p.gold + goldGain,
            elitesSlain = p.elitesSlain + if (enemy.template.isElite) 1 else 0,
            bossesSlain = p.bossesSlain + if (enemy.template.isBoss) 1 else 0
        )

        if ((enemy.template.isElite || enemy.template.isBoss) && p.externalBone != null) {
            val eb = p.externalBone!!
            p = p.copy(externalBone = eb.copy(years = (eb.years + 500).coerceAtMost(200_000)))
        }

        p = applyExpWithLevelLock(p, totalExp, talents)

        // God Trial Victory progression — play ONLY God Ascension on final victory (no clashing victory cue!)
        if (state.isGodTrialCombat) {
            val nextTrialStage = p.godTrialStage + 1
            p = p.copy(godTrialStage = nextTrialStage)
            if (nextTrialStage >= 9) {
                val rawDivinity = 12 + p.bossesSlain * 2 + p.activeRings.count { it.years >= 100_000 } * 3
                val earnedDivinity = (rawDivinity * p.difficulty.divinityMult).roundToInt()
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
                        lastBannerNotice = "九考功成！你在【${p.difficulty.displayName}】下击败旧神晋升【至高神王】，结算 $earnedDivinity 轮回神格点！"
                    )
                }
                return
            } else {
                audio.playVictory()
                val drop = CombatEngine.createRingDropFromEnemy(
                    enemy = enemy,
                    slotHint = p.activeRings.size.coerceAtMost(8),
                    ownedSkillBaseNames = p.ownedSkillBaseNames
                )
                scheduleDelayedRingCondenseSound(RingTier.fromYears(drop.years))
                storage.saveAll(p, talents)
                _uiState.update {
                    it.copy(
                        player = p,
                        combatEnemy = null,
                        pendingRingDrop = drop,
                        lastAbsorbMessage = null,
                        screen = GameScreen.RING_ABSORB,
                        lastBannerNotice = "斩破神考守卫！已通过${p.godTrialPath?.displayName}第${nextTrialStage}考！"
                    )
                }
                return
            }
        }

        audio.playVictory()

        var boneDrop: SpiritBone? = null
        if (enemy.template.isBoss || (enemy.template.isElite && Random.nextFloat() < 0.45f)) {
            boneDrop = GameData.generateSpiritBone(p.currentStageIndex, enemy.template.element)
            val existing = p.bones[boneDrop.slot]
            if (existing == null || boneDrop.years > existing.years) {
                p = p.copy(bones = p.bones + (boneDrop.slot to boneDrop))
            }
        }

        val shouldDropRing = enemy.template.isBoss || enemy.template.isElite || p.isLevelLocked || Random.nextFloat() < 0.38f

        var nextNodes = state.dungeonNodes
        var nextNodeId = state.currentNodeId
        var stageNotice = "斩杀【${enemy.template.name}】！收获 +$goldGain 金魂币、+$totalExp 经验" +
            if (boneDrop != null) "，并熔炼【${boneDrop.name}】！" else "。"

        if (enemy.template.isBoss) {
            if (p.currentStageIndex < maxStageIdx) {
                val nextStage = p.currentStageIndex + 1
                p = p.copy(currentStageIndex = nextStage)
                nextNodes = GameData.generateDungeonFloor(nextStage)
                nextNodeId = null
                stageNotice += " 前路豁然开朗——已解锁第${nextStage + 1}章【${GameData.dungeonStages[nextStage].name}】！"
            } else {
                stageNotice += " 终极海神岛魔鲸王已伏诛！神界大门洞开，即刻开启【四大神考】登顶神王！"
            }
        }

        storage.saveAll(p, talents)

        if (shouldDropRing) {
            val drop = CombatEngine.createRingDropFromEnemy(
                enemy = enemy,
                slotHint = p.activeRings.size.coerceAtMost(8),
                ownedSkillBaseNames = p.ownedSkillBaseNames
            )
            // Delay ring condensation chime by 550ms so Victory fanfare & Ring Condense flow seamlessly!
            scheduleDelayedRingCondenseSound(RingTier.fromYears(drop.years))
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

    private fun scheduleDelayedRingCondenseSound(tier: RingTier) {
        viewModelScope.launch {
            delay(560L)
            if (_uiState.value.screen == GameScreen.RING_ABSORB) {
                audio.playRingDropCondense(tier)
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

            if (p.level < 100 && !p.isLevelLocked && p.exp >= p.expToNextLevel) {
                p = applyExpWithLevelLock(p, 0, state.talents)
            } else if (p.level in 10..90 && p.level % 10 == 0 && !p.isLevelLocked) {
                p = applyExpWithLevelLock(p, p.expToNextLevel, state.talents)
            }

            val derived = CombatEngine.computeDerivedStats(p, state.talents)
            p = p.copy(hp = derived.maxHp, mp = derived.maxMp)
            storage.saveAll(p, state.talents)

            val msg = "盘膝炼化成功！获得【${newRing.tier.displayName} · ${newRing.years}年】魂技【${newRing.skill.name}】！" +
                if (heritageGain > 0) " 旧环20%年限(+${heritageGain}年)已化作永久底蕴！" else ""
            val maxStage = GameData.dungeonStages.lastIndex
            _uiState.update {
                it.copy(
                    player = p,
                    pendingRingDrop = null,
                    lastBannerNotice = msg,
                    screen = if (p.currentStageIndex >= maxStage && p.bossesSlain >= (maxStage + 1) && p.godTrialPath == null) {
                        GameScreen.GOD_TRIAL_SELECT
                    } else GameScreen.DUNGEON_HUB
                )
            }
        } else {
            audio.playRingAbsorbFail()
            val penaltyAdd = 0.10f * p.difficulty.backlashMult
            val newPenalty = (p.backlashPenaltyPct + penaltyAdd).coerceAtMost(0.42f)
            p = p.copy(backlashPenaltyPct = newPenalty)
            val derived = CombatEngine.computeDerivedStats(p, state.talents)
            p = p.copy(hp = p.hp.coerceAtMost(derived.maxHp))
            storage.saveAll(p, state.talents)

            val pctShow = (penaltyAdd * 100).roundToInt()
            _uiState.update {
                it.copy(
                    player = p,
                    pendingRingDrop = null,
                    lastBannerNotice = "越级吸收反噬！(掷点 $roll > 成功率 $rate%) 魂环轰然崩散，生命上限暂时折损 $pctShow%（营地疗伤可愈）。",
                    screen = GameScreen.DUNGEON_HUB
                )
            }
        }
    }

    fun discardPendingRing() {
        audio.playUiTap()
        val state = _uiState.value
        val drop = state.pendingRingDrop
        val heritageGain = ((drop?.years ?: 0) * 0.10f).roundToInt()
        val p = state.player.copy(heritageYears = state.player.heritageYears + heritageGain)
        storage.saveAll(p, state.talents)
        _uiState.update {
            it.copy(
                player = p,
                pendingRingDrop = null,
                lastBannerNotice = "审时度势放弃吸收，炼化残余魂息获得 +$heritageGain 年底蕴。",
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
        var isNegative = false
        var soundType = "LEVEL_UP" // LEVEL_UP, NEGATIVE, FAIL, HEAL, COIN, FORGE, AMBUSH

        fun damagePlayerPct(pct: Float): Int {
            val loss = (stats.maxHp * pct * p.difficulty.backlashMult).roundToInt().coerceAtLeast(10)
            p = p.copy(hp = (p.hp - loss).coerceAtLeast(1))
            return loss
        }

        fun drainMpPct(pct: Float): Int {
            val loss = (p.mp * pct).roundToInt().coerceAtLeast(8)
            p = p.copy(mp = (p.mp - loss).coerceAtLeast(0))
            return loss
        }

        when (optionId) {
            // ======================== CALAMITY & AMBUSH EVENTS ========================
            "miasma_endure" -> {
                val loss = damagePlayerPct(Random.nextFloat() * 0.08f + 0.14f)
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.04f)
                outcome = "你咬紧牙关顶着剧毒硬闯出谷，气血受损 -$loss HP，但体魄经毒瘴洗礼反而韧性大增（安全上限+4%）！"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "miasma_burn_mp" -> {
                val mpLoss = drainMpPct(0.40f)
                val hpLoss = damagePlayerPct(0.05f)
                outcome = "你散出大量魂力凝成护罩逼退瘴气，消耗 $mpLoss 点魂力与 $hpLoss 生命，有惊无险穿过毒谷。"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "miasma_pill" -> {
                if (p.potions > 0) {
                    p = p.copy(potions = p.potions - 1)
                    p = applyExpWithLevelLock(p, 55 + p.currentStageIndex * 30, state.talents)
                    outcome = "情急之下吞下1根恢复香肠，清香涤荡肺腑瞬间化解碧磷瘴气，毫发无伤且略有感悟！"
                    soundType = "HEAL"
                } else {
                    val loss = damagePlayerPct(0.22f)
                    outcome = "摸遍怀中竟已无香肠可服！剧毒直侵经脉，痛失 $loss 点生命！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "bandit_fight" -> {
                val banditEnemy = CombatEngine.spawnEnemy(
                    template = GameData.enemiesForStage(p.currentStageIndex, elite = true, boss = false),
                    playerLevel = p.level,
                    stageIndex = p.currentStageIndex,
                    difficulty = p.difficulty
                )
                p = p.copy(gold = p.gold + 70 + p.currentStageIndex * 28)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = banditEnemy, audioMode = "AMBUSH")
                return
            }
            "bandit_bribe" -> {
                val lostGold = max(40, (p.gold * 0.35f).roundToInt()).coerceAtMost(p.gold)
                if (lostGold > 0) {
                    p = p.copy(gold = p.gold - lostGold)
                    outcome = "“识时务者为俊杰！”盗贼首领接过 $lostGold 枚金魂币大笑退入阴影，你忍辱保住了性命。"
                } else {
                    val hpLoss = damagePlayerPct(0.18f)
                    outcome = "盗贼搜遍全身发现你身无分文，恼羞成怒劈来一刀，留下一道血痕（-$hpLoss HP）！"
                }
                isNegative = true
                soundType = "NEGATIVE"
            }
            "bandit_flee" -> {
                if (Random.nextFloat() < 0.55f) {
                    outcome = "你骤然提速施展鬼影步法遁入密林，几名盗贼被远远甩开，未损分毫！"
                    soundType = "HEAL"
                } else {
                    val loss = damagePlayerPct(0.25f)
                    outcome = "突围瞬间背后冷箭破风而至！你肩头中箭狂奔数里才脱险，损失 $loss 点生命！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "backlash_suppress" -> {
                val hpLoss = damagePlayerPct(0.18f)
                val mpLoss = drainMpPct(0.30f)
                outcome = "你当场盘膝吐纳半个时辰，强行压下躁动的魂环煞气，耗损 $hpLoss HP 与 $mpLoss 魂力，保住了根基。"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "backlash_channel" -> {
                if (Random.nextFloat() < 0.45f) {
                    p = p.copy(heritageYears = p.heritageYears + 3500)
                    outcome = "置之死地而后生！狂暴煞气竟被你强行炼化归元，魂环永久底蕴暴涨 +3500 年！"
                    soundType = "FORGE"
                } else {
                    val hpLoss = damagePlayerPct(0.24f)
                    val newPenalty = (p.backlashPenaltyPct + 0.08f * p.difficulty.backlashMult).coerceAtMost(0.42f)
                    p = p.copy(backlashPenaltyPct = newPenalty)
                    outcome = "经脉撕裂如刀割！强行导气失败，痛失 $hpLoss HP 并留下暗伤（生命上限暂时降低，需去营地疗伤）！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "curse_bleed" -> {
                val hpLoss = damagePlayerPct(0.20f)
                p = p.copy(baseAtk = p.baseAtk + 3)
                outcome = "你以指尖精血泼向古碑，血咒哀鸣消散。虽失血 $hpLoss HP，一缕修罗战意却融入筋骨（永久攻击+3）！"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "curse_shatter" -> {
                if (Random.nextFloat() < 0.50f) {
                    val gain = 140 + p.currentStageIndex * 45
                    p = p.copy(gold = p.gold + gain)
                    outcome = "轰然巨响中血碑崩碎，底座暗格竟滚出一袋闪耀的古金魂币（+$gain 金）！"
                    soundType = "COIN"
                } else {
                    val guardian = CombatEngine.spawnEnemy(
                        template = GameData.enemiesForStage(p.currentStageIndex, elite = true, boss = false),
                        playerLevel = p.level,
                        stageIndex = p.currentStageIndex,
                        difficulty = p.difficulty
                    )
                    startCombat(null, elite = true, boss = false, customEnemy = guardian, audioMode = "AMBUSH")
                    return
                }
            }
            "scam_accept" -> {
                val lostGold = (p.gold * 0.25f).roundToInt().coerceAtLeast(if (p.gold > 0) 20 else 0).coerceAtMost(p.gold)
                val mpLoss = drainMpPct(0.25f)
                p = p.copy(gold = p.gold - lostGold)
                p = applyExpWithLevelLock(p, 45 + p.currentStageIndex * 25, state.talents)
                outcome = "醒来时钱袋轻了一截（失窃 $lostGold 金魂币，魂力涣散 -$mpLoss MP）。吃一堑长一智，你冷着脸继续上路。"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "scam_chase" -> {
                if (Random.nextFloat() < 0.50f) {
                    val gain = 130 + p.currentStageIndex * 40
                    p = p.copy(gold = p.gold + gain)
                    outcome = "你在十里外的破庙截住了那名黑商，反手缴获其全部赃款 +$gain 金魂币！"
                    soundType = "COIN"
                } else {
                    val hpLoss = damagePlayerPct(0.22f)
                    val lostPot = if (p.potions > 0) 1 else 0
                    p = p.copy(potions = (p.potions - lostPot).coerceAtLeast(0))
                    outcome = "刚追入暗巷便踩中了对方布下的毒菱陷阱！负伤 -$hpLoss HP${if (lostPot > 0) "，还摔碎了1根恢复香肠" else ""}！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "thunder_dodge" -> {
                val hpLoss = damagePlayerPct(0.14f)
                val mpLoss = drainMpPct(0.18f)
                outcome = "紫雷擦着衣角劈碎巨岩！你翻滚躲过致命雷心，仍被余波焦灼（-$hpLoss HP，-$mpLoss MP）。"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "thunder_temper" -> {
                val hpLoss = damagePlayerPct(0.28f)
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.12f, maxHp = p.maxHp + 18)
                outcome = "万钧天雷贯顶而下！你浑身焦黑重创 -$hpLoss HP，但劫后余生肉身脱胎换骨：安全上限 +12%、生命上限 +18！"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "tide_battle" -> {
                val beast = CombatEngine.spawnEnemy(
                    template = GameData.enemiesForStage(p.currentStageIndex, elite = true, boss = false),
                    playerLevel = p.level,
                    stageIndex = p.currentStageIndex,
                    difficulty = p.difficulty
                )
                startCombat(null, elite = true, boss = false, customEnemy = beast, audioMode = "AMBUSH")
                return
            }
            "tide_decoy" -> {
                if (p.potions > 0 && p.gold >= 30) {
                    p = p.copy(potions = p.potions - 1, gold = p.gold - 30)
                    outcome = "你果断掷出香肠与响亮金魂币扰乱狂兽嗅觉，趁隙翻过断崖惊险脱险！"
                    soundType = "COIN"
                } else {
                    val hpLoss = damagePlayerPct(0.22f)
                    outcome = "身上诱饵不足，逃遁时被狂暴魂兽扫尾擦中后背，吐血损失 $hpLoss 点生命！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "remnant_resist" -> {
                val mpLoss = drainMpPct(0.50f)
                val hpLoss = damagePlayerPct(0.12f)
                val expGain = 120 + p.currentStageIndex * 65
                p = applyExpWithLevelLock(p, expGain, state.talents)
                outcome = "你紧守灵台爆喝震碎残魂！虽耗去 $mpLoss 魂力与 $hpLoss 生命，却吸收了残魂余念（+$expGain 经验）！"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "remnant_devour" -> {
                if (Random.nextFloat() < 0.40f) {
                    p = p.copy(baseAtk = p.baseAtk + 6, baseDef = p.baseDef + 4, baseCrit = (p.baseCrit + 0.04f).coerceAtMost(0.65f))
                    outcome = "惊天反杀！你以霸道意志反噬古神残魂记忆，攻击+6、防御+4、暴击+4%！"
                    soundType = "LEVEL_UP"
                } else {
                    val hpLoss = damagePlayerPct(0.25f)
                    val newPenalty = (p.backlashPenaltyPct + 0.10f * p.difficulty.backlashMult).coerceAtMost(0.42f)
                    p = p.copy(backlashPenaltyPct = newPenalty)
                    outcome = "识海险些崩塌！残魂自爆反噬令你剧痛 -$hpLoss HP 并叠加反噬虚弱（需营地疗伤）！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }

            // ======================== MYSTERY FATE GAMBLES ========================
            "gamble_open" -> {
                if (p.gold < 90) {
                    outcome = "囊中羞涩不足 90 金魂币，蒙面老者嗤笑一声收起了石匣。"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 90)
                    if (Random.nextFloat() < 0.55f) {
                        val bone = GameData.generateSpiritBone(p.currentStageIndex)
                        p = p.copy(bones = p.bones + (bone.slot to bone))
                        outcome = "石匣开启宝光冲天！你赌赢了一块稀世魂骨【${bone.name}】！"
                        soundType = "LEVEL_UP"
                    } else {
                        val hpLoss = damagePlayerPct(0.22f)
                        outcome = "泥封刚裂，一团黑紫毒蛊扑面炸开！90金打水漂，还惨遭蚀伤 -$hpLoss HP！"
                        isNegative = true
                        soundType = "NEGATIVE"
                    }
                }
            }
            "gamble_leave" -> {
                val mpGain = (stats.maxMp * 0.14f).roundToInt()
                p = p.copy(mp = (p.mp + mpGain).coerceAtMost(stats.maxMp))
                outcome = "你深知鬼市水深，冷然拂袖离去，心境稳健回复了 $mpGain 点魂力。"
                soundType = "HEAL"
            }
            "altar_infuse" -> {
                if (Random.nextFloat() < 0.58f) {
                    val upgraded = p.activeRings.map { r -> r.copy(years = (r.years * 1.22f).roundToInt()) }
                    p = if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = upgraded) else p.copy(rings = upgraded)
                    outcome = "漩涡化作金色洪流涌入环阵！你身上所有已装备魂环年限暴涨 +22%！"
                    soundType = "FORGE"
                } else {
                    val hpLoss = damagePlayerPct(0.26f)
                    outcome = "古祭坛能量骤然失控爆裂！气浪将你掀飞十丈，浑身浴血 -$hpLoss HP！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "altar_pray" -> {
                val expGain = 80 + p.currentStageIndex * 45
                p = applyExpWithLevelLock(p, expGain, state.talents)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(
                    hp = (p.hp + (d.maxHp * 0.20f).roundToInt()).coerceAtMost(d.maxHp),
                    mp = (p.mp + (d.maxMp * 0.20f).roundToInt()).coerceAtMost(d.maxMp)
                )
                outcome = "于祭坛外围静心打坐，平和吸收散逸魂息，获得 +$expGain 经验并回复20%状态。"
                soundType = "HEAL"
            }
            "dice_roll" -> {
                if (Random.nextFloat() < 0.50f) {
                    p = p.copy(baseAtk = p.baseAtk + 8, gold = p.gold + 220)
                    outcome = "骨骰定格于【生】面！虚影大笑散去，赐你永久攻击 +8 与 220 枚血铸金魂币！"
                    soundType = "LEVEL_UP"
                } else {
                    val hpLoss = damagePlayerPct(0.30f)
                    outcome = "骨骰翻出漆黑【死】面！三成鲜血化作红雾被契约抽走（-$hpLoss HP），竹篮打水一场空！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "dice_refuse" -> {
                p = p.copy(backlashPenaltyPct = (p.backlashPenaltyPct - 0.04f).coerceAtLeast(0f))
                outcome = "你一剑斩碎血色幻象，道心愈发通透，体内淤积的反噬虚弱消散了少许。"
                soundType = "HEAL"
            }
            "stele_deep" -> {
                if (Random.nextFloat() < 0.60f) {
                    val expGain = 135 + p.currentStageIndex * 70
                    p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.18f)
                    p = applyExpWithLevelLock(p, expGain, state.talents)
                    outcome = "豁然顿悟！残碑剑意贯通奇经八脉，安全吸收上限 +18% 并获得 +$expGain 经验！"
                    soundType = "LEVEL_UP"
                } else {
                    val hpLoss = damagePlayerPct(0.20f)
                    val mpLoss = drainMpPct(0.35f)
                    outcome = "碑文杀意反扑导致走火入魔！一口逆血喷出（-$hpLoss HP，-$mpLoss MP）！"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "stele_copy" -> {
                val expGain = 55 + p.currentStageIndex * 25
                p = p.copy(gold = p.gold + 75)
                p = applyExpWithLevelLock(p, expGain, state.talents)
                outcome = "你细心拓印下表层残文，顺手拾起碑下前人遗留的75金魂币，收获 +$expGain 经验。"
                soundType = "COIN"
            }
            "cave_loot" -> {
                if (Random.nextFloat() < 0.55f) {
                    val bone = GameData.generateSpiritBone(p.currentStageIndex)
                    p = p.copy(gold = p.gold + 160, bones = p.bones + (bone.slot to bone))
                    outcome = "险中求富贵！你疾掠夺得前辈遗骨【${bone.name}】与 160 金魂币，在巨石合拢前飞身跃出！"
                    soundType = "LEVEL_UP"
                } else {
                    damagePlayerPct(0.25f)
                    storage.saveAll(p, state.talents)
                    _uiState.update { it.copy(player = p) }
                    val guardian = CombatEngine.spawnEnemy(
                        template = GameData.enemiesForStage(p.currentStageIndex, elite = true, boss = false),
                        playerLevel = p.level,
                        stageIndex = p.currentStageIndex,
                        difficulty = p.difficulty
                    )
                    startCombat(null, elite = true, boss = false, customEnemy = guardian, audioMode = "AMBUSH")
                    return
                }
            }
            "cave_bow" -> {
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(
                    hp = (p.hp + (d.maxHp * 0.25f).roundToInt()).coerceAtMost(d.maxHp),
                    mp = (p.mp + (d.maxMp * 0.25f).roundToInt()).coerceAtMost(d.maxMp),
                    heritageYears = p.heritageYears + 2000
                )
                outcome = "洞中白骨似有灵性般化作一缕青光没入你眉心：恢复25%状态，魂环底蕴 +2000 年！"
                soundType = "HEAL"
            }
            "meteor_grab" -> {
                val hpLoss = damagePlayerPct(0.16f)
                p = p.copy(
                    heritageYears = p.heritageYears + 4500,
                    absorbLimitBonusPct = p.absorbLimitBonusPct + 0.10f
                )
                outcome = "双手被星焰灼伤（-$hpLoss HP），但成功掘出炽热星髓！底蕴 +4500 年、安全吸收上限 +10%！"
                soundType = "FORGE"
            }
            "meteor_cool" -> {
                p = p.copy(gold = p.gold + 95, potions = p.potions + 1)
                outcome = "以隔空魂力剥下几块稀有星铁换得95金魂币，并在坑边采获1根补充香肠。"
                soundType = "COIN"
            }

            // ======================== GRAND DOULUO FORTUNES ========================
            "limit_up" -> {
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.20f)
                outcome = "玉小刚倾囊相授十大核心理论！魂环安全吸收上限永久 +20%！"
                soundType = "LEVEL_UP"
            }
            "exp_up" -> {
                p = applyExpWithLevelLock(p, 145 + p.currentStageIndex * 85, state.talents)
                p = p.copy(mp = (p.mp + (stats.maxMp * 0.40f).roundToInt()).coerceAtMost(stats.maxMp))
                outcome = "经脉通明如镜，修为精进一大截，魂力充盈回复 40%！"
                soundType = "HEAL"
            }
            "caravan_escort" -> {
                p = p.copy(gold = p.gold + 160, potions = p.potions + 1)
                outcome = "七宝琉璃商队平安抵埠，管事拱手奉上 160 金魂币与 1 根特制恢复香肠！"
                soundType = "COIN"
            }
            "caravan_trade" -> {
                p = p.copy(maxHp = p.maxHp + 24, baseDef = p.baseDef + 4)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = (p.hp + (d.maxHp * 0.30f).roundToInt()).coerceAtMost(d.maxHp))
                outcome = "服下七宝宗门赐予的淬体灵露，生命上限永久 +24、防御 +4，气血焕然一新！"
                soundType = "HEAL"
            }
            "furnace_forge" -> {
                val upgraded = p.activeRings.map { r -> r.copy(years = (r.years * 1.15f).roundToInt()) }
                p = if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = upgraded) else p.copy(rings = upgraded)
                outcome = "地火幽焰流转环阵，神匠遗法令所有已装备魂环年限提升 +15%！"
                soundType = "FORGE"
            }
            "furnace_blade" -> {
                p = p.copy(baseAtk = p.baseAtk + 6, baseCrit = (p.baseCrit + 0.03f).coerceAtMost(0.65f))
                outcome = "武魂经百锻地火洗炼锋芒大盛，永久攻击 +6、暴击率 +3%！"
                soundType = "FORGE"
            }
            "take_ice_fire" -> {
                p = p.copy(iceFireHarmonized = true, absorbLimitBonusPct = p.absorbLimitBonusPct + 0.25f)
                outcome = "冰火炼金身大成！彻底化解【冰火排斥】，激活【冰火双极】真伤，安全上限 +25%！"
                soundType = "LEVEL_UP"
            }
            "take_vital" -> {
                p = p.copy(maxHp = (p.maxHp * 1.25f).roundToInt(), backlashPenaltyPct = 0f)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = d.maxHp, mp = d.maxMp)
                outcome = "服下仙品绮罗郁金香，生命上限暴涨 25%，暗伤尽去、状态重回巅峰！"
                soundType = "HEAL"
            }
            "evolve_now" -> {
                if (p.gold >= 80) {
                    p = p.copy(gold = p.gold - 80, isEvolved = true)
                    val soul = GameData.soulById(p.martialSoulId)
                    val d = CombatEngine.computeDerivedStats(p, state.talents)
                    p = p.copy(hp = d.maxHp, mp = d.maxMp)
                    outcome = "血脉枷锁轰然破碎！武魂蜕变为终极形态【${soul.evolvedName}】，全属性飙升 22%！"
                    soundType = "LEVEL_UP"
                } else {
                    outcome = "金魂币不足 80，上古血脉晶石黯淡沉寂，错失本次血脉进化。"
                    isNegative = true
                    soundType = "FAIL"
                }
            }
            "absorb_shard" -> {
                p = p.copy(gold = p.gold + 120, hp = (p.hp + (stats.maxHp * 0.4f).roundToInt()).coerceAtMost(stats.maxHp))
                outcome = "汲取祭坛外围星辉微光，收获 120 金魂币并恢复 40% 生命。"
                soundType = "COIN"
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
                    skill = GameData.generateSkillForElement(
                        element = secondSoul.element,
                        years = 1500,
                        slotIndex = 0,
                        excludeBaseNames = p.ownedSkillBaseNames
                    )
                )
                p = p.copy(twinSoulId = secondId, twinRings = listOf(bonusRing))
                outcome = "左手神光贯破苍穹！觉醒旷世双生武魂【${secondSoul.name}】，可在魂环殿自由切换！"
                soundType = "LEVEL_UP"
            }
            "refine_main" -> {
                p = p.copy(heritageYears = p.heritageYears + 8500, baseCrit = (p.baseCrit + 0.06f).coerceAtMost(0.65f))
                outcome = "散去第二虚影反哺主武魂，魂环底蕴 +8500 年，暴击率永久 +6%！"
                soundType = "FORGE"
            }
            "pick_spider" -> {
                p = p.copy(externalBone = GameData.externalBoneSpiderLances())
                outcome = "八根紫黑骨矛破背而出！成功融合可成长外附魂骨【八蛛矛】！"
                soundType = "LEVEL_UP"
            }
            "pick_wings" -> {
                p = p.copy(externalBone = GameData.externalBoneFireWings())
                outcome = "烈焰龙翼舒展背后！成功融合可成长外附魂骨【火龙翼】！"
                soundType = "LEVEL_UP"
            }
            "accept_sacrifice" -> {
                val soul = GameData.soulById(p.activeSoulId)
                val slotIdx = p.activeRings.size.coerceAtMost(8)
                val primary = GameData.generateSkillForElement(
                    element = soul.element,
                    years = 100_000,
                    slotIndex = slotIdx,
                    isBonus = false,
                    excludeBaseNames = p.ownedSkillBaseNames
                )
                val bonus = GameData.generateSkillForElement(
                    element = ElementType.LIGHT,
                    years = 100_000,
                    slotIndex = slotIdx,
                    isBonus = true,
                    excludeBaseNames = p.ownedSkillBaseNames + primary.baseName
                )
                val drop = PendingRingDrop(
                    years = 100_000,
                    element = soul.element,
                    secondaryElement = ElementType.LIGHT,
                    sourceBeast = "十万年柔骨灵兽(献祭)",
                    skill = primary,
                    bonusSkill = bonus,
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
                val bone = GameData.generateSpiritBone(GameData.dungeonStages.lastIndex, ElementType.LIGHT)
                p = p.copy(gold = p.gold + 280, bones = p.bones + (bone.slot to bone))
                outcome = "十万年灵兽回首轻鸣，赠予十万年魂骨【${bone.name}】与 280 金魂币后遁入月色！"
                soundType = "LEVEL_UP"
            }
        }

        // Context-accurate audio for the resolved event outcome!
        when (soundType) {
            "NEGATIVE" -> audio.playNegativeEvent()
            "FAIL" -> audio.playFail()
            "HEAL" -> audio.playHeal()
            "COIN" -> audio.playCoinBuy()
            "FORGE" -> audio.playRingForge()
            else -> audio.playLevelUp()
        }

        storage.saveAll(p, state.talents)
        _uiState.update {
            it.copy(
                player = p,
                eventOutcomeText = outcome,
                eventOutcomeIsNegative = isNegative
            )
        }
    }

    fun closeEventToHub() {
        audio.playUiTap()
        _uiState.update {
            it.copy(
                activeEvent = null,
                eventOutcomeText = null,
                eventOutcomeIsNegative = false,
                screen = GameScreen.DUNGEON_HUB
            )
        }
    }

    fun campfireAction(mode: String) {
        val state = _uiState.value
        var p = state.player
        val stats = CombatEngine.computeDerivedStats(p, state.talents)
        var notice = ""
        when (mode) {
            "HEAL" -> {
                audio.playHeal()
                val healRatio = p.difficulty.healMult.coerceAtMost(1f)
                val nextHp = if (healRatio >= 0.99f) stats.maxHp else (p.hp + (stats.maxHp * 0.72f * healRatio).roundToInt()).coerceAtMost(stats.maxHp)
                p = p.copy(hp = nextHp, mp = stats.maxMp, backlashPenaltyPct = 0f)
                notice = if (healRatio >= 0.99f) {
                    "篝火调息完毕！生命、魂力重回巅峰，越级吸收留下的反噬暗伤已彻底痊愈！"
                } else {
                    "篝火调息完毕！回复大量气血与满额魂力，并彻底清除了反噬暗伤！"
                }
            }
            "MEDITATE" -> {
                audio.playLevelUp()
                val gain = 120 + p.currentStageIndex * 72
                p = applyExpWithLevelLock(p, gain, state.talents)
                p = p.copy(mp = stats.maxMp)
                notice = "于星夜篝火旁盘膝冥想，修为精进 +$gain 经验，丹田魂力回满！"
            }
            "FORGE_RING" -> {
                audio.playRingForge()
                val upgraded = p.activeRings.map { r -> r.copy(years = (r.years * 1.18f).roundToInt()) }
                p = if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = upgraded) else p.copy(rings = upgraded)
                notice = "借营地灵火淬炼环阵！所有已装备锯齿魂环年限提升 18%！"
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
            _uiState.update { it.copy(lastBannerNotice = "金魂币不足！此宝标价 ${item.cost} 金魂币。") }
            return
        }

        p = p.copy(gold = p.gold - item.cost)
        var notice = "交易成交：【${item.name}】！"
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
                notice = "撬开魂骨秘匣，成功装备【${b.name}】！"
            }
            "RING_POLISH" -> {
                audio.playRingForge()
                val polished = p.activeRings.map { it.copy(years = (it.years * 1.25f).roundToInt()) }
                p = if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = polished) else p.copy(rings = polished)
                notice = "锯齿魂环锻造石生辉，全体魂环年限暴涨 25%！"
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
        _uiState.update { it.copy(player = toggled, lastBannerNotice = "双生武魂流转，已切换至【${GameData.soulById(toggled.activeSoulId).name}】！") }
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
        val baseEarned = (player.bossesSlain * 2 + player.level / 14).coerceAtLeast(1)
        val earned = (baseEarned * player.difficulty.divinityMult).roundToInt().coerceAtLeast(1)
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
                lastBannerNotice = "虽败犹荣！在【${player.difficulty.displayName}】下的浴血征途为你沉淀了 $earned 点轮回神格点。"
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
        val safeP = p?.copy(currentStageIndex = p.currentStageIndex.coerceIn(0, GameData.dungeonStages.lastIndex))
        _uiState.update {
            it.copy(
                talents = t,
                player = safeP ?: it.player,
                hasSavedRun = safeP != null,
                dungeonNodes = if (safeP != null) GameData.generateDungeonFloor(safeP.currentStageIndex) else it.dungeonNodes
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
