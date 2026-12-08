package com.example.viewmodel

import android.app.Application
import com.example.data.EndlessEventsCatalog
import com.example.data.GameEventsAndSkills
import com.example.data.LeaderboardRepository
import com.example.engine.EndlessAndGodhoodEngine
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioStyle
import com.example.audio.BgmMood
import com.example.audio.ChiptuneAudioEngine
import com.example.data.GameData
import com.example.data.SaveStorage
import com.example.engine.*
import com.example.model.*
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateUiState
import com.example.update.UpdateStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

data class UiState(
    val screen: GameScreen = GameScreen.TITLE,
    val hubTab: HubTab = HubTab.DUNGEON,
    val isMuted: Boolean = false,
    val isBgmEnabled: Boolean = true,
    val bgmVolume: Float = 0.75f,
    val sfxVolume: Float = 0.90f,
    val audioStyle: AudioStyle = AudioStyle.XIANXIA_HYBRID,
    val updateState: AppUpdateUiState = AppUpdateUiState(),
    val hasSavedRun: Boolean = false,
    val talents: ReincarnationTalents = ReincarnationTalents(),
    val player: PlayerState = PlayerState(),
    val dungeonNodes: List<DungeonNode> = emptyList(),
    val currentNodeId: String? = null,
    val combatEnemy: CombatEnemy? = null,
    val isPlayerTurn: Boolean = true,
    val shatterBuffTurns: Int = 0,
    val shatteredRingSlots: Set<Int> = emptySet(),
    val signatureArtCooldown: Int = 0,
    val luanPiFengStacks: Int = 0,
    val evasionBoostTurns: Int = 0,
    val ringSkillCooldowns: Map<Int, Int> = emptyMap(),
    val pendingCombatBonusGold: Int = 0,
    val huntingTargets: List<EnemyTemplate> = emptyList(),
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
    val isGodTrialCombat: Boolean = false,
    val endlessRun: EndlessRunState = EndlessRunState(),
    val hasEndlessRun: Boolean = false,
    val fastCombatSpeed: Boolean = false,
    val leaderboardBoard: EndlessModeType = EndlessModeType.ROGUELIKE_CLIMB,
    val leaderboardEntries: List<LeaderboardEntry> = emptyList(),
    val leaderboardOnline: Boolean = false,
    val leaderboardLoading: Boolean = false,
    val leaderboardStatusNote: String = "",
    val leaderboardNickname: String = "斗罗行者",
    val leaderboardLocalPlayerId: String = "",
    val leaderboardPendingCount: Int = 0,
    val leaderboardReturnScreen: GameScreen = GameScreen.TITLE
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storage = SaveStorage(appContext)
    private val leaderboardRepo = LeaderboardRepository(appContext)
    val audio = ChiptuneAudioEngine(appContext)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var vfxSeq = 1L
    private var enemyTurnJob: Job? = null
    private var updateJob: Job? = null

    init {
        val loadedTalents = storage.loadTalents()
        val hasRun = storage.hasActiveRun()
        val hasEndless = storage.hasActiveEndlessRun()
        val loadedPlayer = storage.loadPlayer()
        val storedAudio = storage.loadAudioSettings()
        val restoredStyle = runCatching { AudioStyle.valueOf(storedAudio.styleName) }
            .getOrDefault(AudioStyle.XIANXIA_HYBRID)
        val installedVersion = AppUpdateManager.getInstalledVersionName(appContext)
        val savedNick = leaderboardRepo.getSavedNickname()
        val localPid = leaderboardRepo.getOrCreatePlayerId()
        val cachedTop = leaderboardRepo.loadCachedTop50(EndlessModeType.ROGUELIKE_CLIMB)

        audio.bgmVolume = storedAudio.bgmVolume
        audio.sfxVolume = storedAudio.sfxVolume
        audio.audioStyle = restoredStyle
        audio.isBgmEnabled = storedAudio.isBgmEnabled
        audio.isMuted = storedAudio.isMuted

        _uiState.update {
            it.copy(
                isMuted = storedAudio.isMuted,
                isBgmEnabled = storedAudio.isBgmEnabled,
                bgmVolume = storedAudio.bgmVolume,
                sfxVolume = storedAudio.sfxVolume,
                audioStyle = restoredStyle,
                updateState = AppUpdateUiState(currentVersion = installedVersion),
                talents = loadedTalents,
                hasSavedRun = hasRun && loadedPlayer != null,
                hasEndlessRun = hasEndless,
                player = loadedPlayer ?: PlayerState(),
                leaderboardNickname = savedNick,
                leaderboardLocalPlayerId = localPid,
                leaderboardPendingCount = leaderboardRepo.pendingCount(),
                leaderboardEntries = cachedTop
            )
        }
        viewModelScope.launch {
            uiState.collect { st ->
                val mood = when (st.screen) {
                    GameScreen.TITLE, GameScreen.AWAKENING, GameScreen.REINCARNATION,
                    GameScreen.CAMPFIRE, GameScreen.SPIRIT_SPRING,
                    GameScreen.VICTORY_GOD_KING, GameScreen.DEFEAT,
                    GameScreen.LEADERBOARD -> BgmMood.TITLE_PEACE
                    GameScreen.COMBAT -> {
                        val isBoss = st.isGodTrialCombat || (st.combatEnemy?.template?.isBoss == true)
                        if (isBoss) BgmMood.BOSS_EPIC else BgmMood.COMBAT
                    }
                    GameScreen.GOD_TRIAL_SELECT, GameScreen.ENDLESS_BLESSING -> BgmMood.BOSS_EPIC
                    else -> BgmMood.EXPLORE
                }
                audio.setBgmMood(mood)
            }
        }
        audio.startBgm()
        // Silent background auto-update check on launch
        checkForAppUpdates(silent = true)
    }

    override fun onCleared() {
        super.onCleared()
        enemyTurnJob?.cancel()
        updateJob?.cancel()
        audio.release()
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        val curStatus = _uiState.value.updateState.status
        if (curStatus == UpdateStatus.CHECKING || curStatus == UpdateStatus.DOWNLOADING) {
            if (!silent) {
                _uiState.update { it.copy(updateState = it.updateState.copy(showDialog = true)) }
            }
            return
        }
        if (!silent) audio.playUiTap()
        val currentVer = _uiState.value.updateState.currentVersion
        _uiState.update {
            it.copy(
                updateState = it.updateState.copy(
                    status = UpdateStatus.CHECKING,
                    message = "正在检测 GitHub 最新版本...",
                    showDialog = !silent || it.updateState.showDialog
                )
            )
        }
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            val res = AppUpdateManager.fetchLatestRelease()
            res.onSuccess { info ->
                val hasNew = AppUpdateManager.isNewerVersion(info.versionName, currentVer)
                if (hasNew) {
                    if (!silent) audio.playEventDiscover()
                    _uiState.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                status = UpdateStatus.UPDATE_AVAILABLE,
                                releaseInfo = info,
                                message = "发现新版本 ${info.tagName}（当前 v$currentVer），固定签名可直接覆盖升级！",
                                showDialog = true
                            )
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                status = UpdateStatus.UP_TO_DATE,
                                releaseInfo = info,
                                message = "当前已是最新版本 v$currentVer",
                                showDialog = !silent
                            )
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            status = if (silent) UpdateStatus.IDLE else UpdateStatus.ERROR,
                            message = if (silent) null else "检测更新失败：${err.message ?: "请检查网络"}",
                            showDialog = !silent
                        )
                    )
                }
            }
        }
    }

    fun startUpdateDownload() {
        val release = _uiState.value.updateState.releaseInfo ?: return
        if (_uiState.value.updateState.status == UpdateStatus.DOWNLOADING) return
        audio.playUiTap()
        _uiState.update {
            it.copy(
                updateState = it.updateState.copy(
                    status = UpdateStatus.DOWNLOADING,
                    downloadProgress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = release.apkSizeBytes,
                    activeMirrorLabel = "连接镜像...",
                    message = "正在通过国内加速镜像下载 ${release.tagName}..."
                )
            )
        }
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            val res = AppUpdateManager.downloadApkWithMirrors(appContext, release) { mirror, progress, done, total ->
                _uiState.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            status = UpdateStatus.DOWNLOADING,
                            activeMirrorLabel = mirror,
                            downloadProgress = progress,
                            downloadedBytes = done,
                            totalBytes = total
                        )
                    )
                }
            }
            res.onSuccess { apkFile ->
                audio.playLevelUp()
                _uiState.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            status = UpdateStatus.READY_TO_INSTALL,
                            downloadProgress = 1f,
                            downloadedApkPath = apkFile.absolutePath,
                            message = "下载完成！正在调起系统安装器..."
                        )
                    )
                }
                installDownloadedUpdate()
            }.onFailure { err ->
                audio.playFail()
                _uiState.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            status = UpdateStatus.ERROR,
                            message = "下载失败：${err.message ?: "网络异常"}，可点击重试或浏览器下载。"
                        )
                    )
                }
            }
        }
    }

    fun installDownloadedUpdate() {
        val path = _uiState.value.updateState.downloadedApkPath ?: return
        val file = File(path)
        if (!file.exists()) {
            _uiState.update {
                it.copy(
                    updateState = it.updateState.copy(
                        status = UpdateStatus.UPDATE_AVAILABLE,
                        downloadedApkPath = null,
                        message = "安装包缓存已清理，请重新下载。"
                    )
                )
            }
            return
        }
        val launched = runCatching { AppUpdateManager.installDownloadedApk(appContext, file) }.getOrDefault(false)
        if (!launched) {
            _uiState.update {
                it.copy(
                    updateState = it.updateState.copy(
                        message = "请在系统设置中允许【安装未知应用】，授权后返回再点「立即安装」。"
                    )
                )
            }
        }
    }

    fun openUpdateInBrowser() {
        val release = _uiState.value.updateState.releaseInfo ?: return
        AppUpdateManager.openReleaseInBrowser(appContext, release)
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(updateState = it.updateState.copy(showDialog = false)) }
    }

    fun openUpdateDialog() {
        val st = _uiState.value.updateState
        if (st.status == UpdateStatus.IDLE || st.status == UpdateStatus.ERROR || st.status == UpdateStatus.UP_TO_DATE) {
            checkForAppUpdates(silent = false)
        } else {
            _uiState.update { it.copy(updateState = it.updateState.copy(showDialog = true)) }
        }
    }

    fun onAppBackground() {
        audio.onAppBackground()
    }

    fun onAppForeground() {
        audio.onAppForeground()
    }

    private fun cancelEnemyTurnJob() {
        enemyTurnJob?.cancel()
        enemyTurnJob = null
    }

    private fun persistAudioSettings(state: UiState) {
        storage.saveAudioSettings(
            isMuted = state.isMuted,
            isBgmEnabled = state.isBgmEnabled,
            bgmVolume = state.bgmVolume,
            sfxVolume = state.sfxVolume,
            styleName = state.audioStyle.name
        )
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audio.isMuted = next
        _uiState.update { it.copy(isMuted = next) }
        persistAudioSettings(_uiState.value)
        if (!next) audio.playUiTap()
    }

    fun toggleBgm() {
        val next = !_uiState.value.isBgmEnabled
        audio.isBgmEnabled = next
        _uiState.update { it.copy(isBgmEnabled = next) }
        persistAudioSettings(_uiState.value)
        audio.playUiTap()
    }

    fun setBgmVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        audio.bgmVolume = clamped
        _uiState.update { it.copy(bgmVolume = clamped) }
        persistAudioSettings(_uiState.value)
    }

    fun setSfxVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        audio.sfxVolume = clamped
        _uiState.update { it.copy(sfxVolume = clamped) }
        persistAudioSettings(_uiState.value)
    }

    fun setAudioStyle(style: AudioStyle) {
        audio.audioStyle = style
        _uiState.update { it.copy(audioStyle = style) }
        persistAudioSettings(_uiState.value)
        audio.playUiTap()
    }

    fun testAudioCue(cue: String) {
        when (cue) {
            "ATTACK" -> audio.playBasicAttack(ElementType.METAL, isCrit = false)
            "SHATTER" -> audio.playRingShatter(RingTier.HUNDRED_THOUSAND_YEAR)
            "MILLION" -> audio.playSpiritRingResonance(RingTier.MILLION_YEAR)
            else -> audio.playUiTap()
        }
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
        cancelEnemyTurnJob()
        audio.setCombatTension(false, false)
        audio.playUiTap()
        _uiState.update { it.copy(screen = screen, lastBannerNotice = null) }
    }

    fun selectHubTab(tab: HubTab) {
        audio.playTabSwitch()
        _uiState.update { it.copy(hubTab = tab) }
    }

    fun continueSavedRun() {
        cancelEnemyTurnJob()
        val saved = storage.loadPlayer() ?: return
        val clampedStage = saved.currentStageIndex.coerceIn(0, GameData.dungeonStages.lastIndex)
        val safePlayer = saved.copy(currentStageIndex = clampedStage)
        val derived = CombatEngine.computeDerivedStats(safePlayer, _uiState.value.talents)
        val clampedPlayer = safePlayer.copy(
            hp = safePlayer.hp.coerceIn(1, derived.maxHp),
            mp = safePlayer.mp.coerceIn(0, derived.maxMp)
        )
        val topTier = clampedPlayer.activeRings.maxByOrNull { it.years }?.tier ?: RingTier.HUNDRED_YEAR
        audio.setCombatTension(false, false)
        audio.playSpiritRingResonance(topTier)
        val floorNodes = GameData.generateDungeonFloor(clampedStage)
        _uiState.update {
            it.copy(
                player = clampedPlayer,
                dungeonNodes = floorNodes,
                currentNodeId = null,
                combatEnemy = null,
                isPlayerTurn = true,
                shatterBuffTurns = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                pendingCombatBonusGold = 0,
                huntingTargets = emptyList(),
                pendingRingDrop = null,
                activeEvent = null,
                eventOutcomeText = null,
                merchantItems = emptyList(),
                isGodTrialCombat = false,
                screen = GameScreen.DUNGEON_HUB,
                hubTab = HubTab.DUNGEON
            )
        }
    }

    /**
     * Strict Douluo Continent canon start:
     * 6-year-old awakening grants innate spirit power (6..10) and 0 spirit rings (魂士).
     * Reaching Lv.10 triggers the first 10-level breakthrough to hunt Ring #1!
     */
    fun startNewRun(soulId: String, difficulty: GameDifficulty = GameDifficulty.NORMAL) {
        cancelEnemyTurnJob()
        val soul = GameData.soulById(soulId)
        val talents = _uiState.value.talents
        val innate = (Random.nextInt(6, 11) + talents.innateBoostLv).coerceIn(6, 10)

        val basePlayer = PlayerState(
            martialSoulId = soul.id,
            difficulty = difficulty,
            innatePower = innate,
            level = innate,
            exp = 0,
            maxHp = soul.baseHp,
            hp = soul.baseHp,
            maxMp = soul.baseMp + innate * 5,
            mp = soul.baseMp + innate * 5,
            baseAtk = soul.baseAtk,
            baseDef = soul.baseDef,
            baseSpd = soul.baseSpd,
            baseCrit = soul.baseCrit,
            gold = 120 + talents.startingGoldLv * 120,
            potions = (if (difficulty == GameDifficulty.SHURA) 2 else 3) + talents.startingGoldLv / 2,
            rings = emptyList(),
            absorbLimitBonusPct = talents.safeLimitLv * 0.15f,
            currentStageIndex = 0
        )
        val derived = CombatEngine.computeDerivedStats(basePlayer, talents)
        val readyPlayer = basePlayer.copy(hp = derived.maxHp, mp = derived.maxMp)
        val floor = GameData.generateDungeonFloor(0)

        storage.saveAll(readyPlayer, talents)
        audio.setCombatTension(false, false)
        audio.playAwakeningFanfare()

        val startNotice = if (innate >= 10) {
            "【${difficulty.displayName}】武魂【${soul.name}】觉醒！先天满魂力 10 级（0环魂士）！快前往猎魂森林斩杀魂兽获取第 1 魂环破境晋升魂师！"
        } else {
            "【${difficulty.displayName}】武魂【${soul.name}】觉醒！先天魂力 ${innate} 级（0环魂士）。修炼至 10 级瓶颈即可猎取第 1 魂环！"
        }

        _uiState.update {
            it.copy(
                player = readyPlayer,
                hasSavedRun = true,
                dungeonNodes = floor,
                currentNodeId = null,
                combatEnemy = null,
                isPlayerTurn = true,
                shatterBuffTurns = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                pendingCombatBonusGold = 0,
                huntingTargets = emptyList(),
                combatLogs = emptyList(),
                floatingNumbers = emptyList(),
                pendingRingDrop = null,
                pendingBoneDrop = null,
                activeEvent = null,
                eventOutcomeText = null,
                merchantItems = emptyList(),
                isGodTrialCombat = false,
                screen = GameScreen.DUNGEON_HUB,
                hubTab = HubTab.DUNGEON,
                lastBannerNotice = startNotice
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
        if (state.screen != GameScreen.DUNGEON_HUB) return
        if (nodeId !in getReachableNodeIds()) return
        val node = state.dungeonNodes.firstOrNull { it.id == nodeId } ?: return
        val player = state.player

        if ((node.type == NodeType.NORMAL_BEAST || node.type == NodeType.ELITE_BEAST) &&
            node.row >= 2 &&
            !player.isLevelLocked &&
            !player.canUnlockNextRingSlot
        ) {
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

            NodeType.SPIRIT_SPRING -> {
                audio.playSpringHeal()
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        screen = GameScreen.SPIRIT_SPRING
                    )
                }
            }

            NodeType.HUNTING_GROUND -> {
                audio.playEventDiscover()
                val soul = GameData.soulById(player.activeSoulId)
                val targets = GameData.scoutHuntingGroundTargets(player.currentStageIndex, soul.element)
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        huntingTargets = targets,
                        screen = GameScreen.HUNTING_GROUND
                    )
                }
            }

            NodeType.MYSTERY_FOG -> {
                val roll = Random.nextFloat()
                when {
                    roll < 0.42f -> {
                        val evt = GameData.generateEventForStage(player.currentStageIndex, player, forceSudden = true)
                        openEventScreen(node, evt)
                    }
                    roll < 0.70f -> {
                        startCombat(node, elite = true, boss = false, audioMode = "AMBUSH")
                    }
                    roll < 0.86f -> {
                        val evt = GameData.generateEventForStage(player.currentStageIndex, player, forceSudden = false)
                        openEventScreen(node, evt)
                    }
                    roll < 0.93f -> {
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
                _uiState.update {
                    it.copy(
                        currentNodeId = node.id,
                        dungeonNodes = markCleared(it.dungeonNodes, node.id),
                        screen = GameScreen.GOD_TRIAL_SELECT
                    )
                }
            }
        }
    }

    fun spiritSpringAction(mode: String) {
        val state = _uiState.value
        if (state.screen != GameScreen.SPIRIT_SPRING) return
        var p = state.player
        val notice: String
        when (mode) {
            "CULTIVATE" -> {
                audio.playLevelUp()
                val gain = CombatEngine.spiritSpringCultivateExp(p.currentStageIndex, p.difficulty, state.talents)
                p = applyExpWithLevelLock(p, gain, state.talents)
                val derived = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = derived.maxMp)
                notice = if (p.isLevelLocked) {
                    "灵泉深度冥想 +$gain 经验！已达 ${p.level} 级瓶颈，快去猎杀魂兽获取第 ${p.rings.size + 1} 魂环破境！"
                } else {
                    "于灵泉中引天地魂力入体，修为精进 +$gain 经验（当前 Lv.${p.level}），魂力回满！"
                }
            }
            "TEMPER" -> {
                audio.playRingForge()
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.08f, backlashPenaltyPct = 0f)
                val derived = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = (p.hp + (derived.maxHp * 0.25f).roundToInt()).coerceAtMost(derived.maxHp), mp = derived.maxMp)
                notice = "以灵泉洗髓伐毛！魂环安全吸收上限永久 +8%，并清除反噬暗伤！"
            }
            "NURTURE" -> {
                if (p.activeRings.isEmpty()) {
                    audio.playLevelUp()
                    val gain = 180 + p.currentStageIndex * 110
                    p = p.copy(heritageYears = p.heritageYears + gain)
                    notice = "尚未凝聚魂环，已将灵泉精气凝练为 +$gain 年魂环底蕴！"
                } else {
                    audio.playRingForge()
                    p = upgradeActiveRingsYears(p, boostPct = 0.06f, maxGainPerRing = 1_500, lowestOnly = true)
                    notice = "引灵泉温养最低年限单环！该魂环年限提升 +6%（上限+1,500年）！"
                }
            }
            else -> return
        }
        storage.saveAll(p, state.talents)
        _uiState.update { it.copy(player = p, lastBannerNotice = notice, screen = GameScreen.DUNGEON_HUB) }
    }

    private fun upgradeActiveRingsYears(
        p: PlayerState,
        boostPct: Float = 0f,
        flatYears: Int = 0,
        maxGainPerRing: Int = Int.MAX_VALUE,
        lowestOnly: Boolean = false
    ): PlayerState {
        if (p.activeRings.isEmpty()) return p
        val usedNames = p.ownedSkillBaseNames.toMutableSet()
        val targetIndex = if (lowestOnly) {
            p.activeRings.indices.minByOrNull { p.activeRings[it].years } ?: 0
        } else -1
        val upgraded = p.activeRings.mapIndexed { idx, r ->
            if (lowestOnly && idx != targetIndex) return@mapIndexed r
            val rawGain = if (flatYears > 0) flatYears else (r.years * boostPct).roundToInt().coerceAtLeast(1)
            val clampedGain = rawGain.coerceAtMost(maxGainPerRing)
            val newYears = (r.years + clampedGain).coerceAtMost(1_500_000)
            val bonusSkill = if (newYears >= 100_000 && r.bonusSkill == null) {
                GameData.generateSkillForElement(
                    element = r.secondaryElement ?: r.element,
                    years = newYears,
                    slotIndex = r.slotIndex,
                    isBonus = true,
                    excludeBaseNames = usedNames,
                    avoidEffectType = r.skill.effectType
                ).also { usedNames += it.baseName }
            } else r.bonusSkill
            r.copy(years = newYears, bonusSkill = bonusSkill)
        }
        return if (p.usingTwinSoul && p.twinSoulId != null) p.copy(twinRings = upgraded) else p.copy(rings = upgraded)
    }

    fun chooseHuntingTarget(templateId: String) {
        val state = _uiState.value
        if (state.screen != GameScreen.HUNTING_GROUND) return
        val tpl = state.huntingTargets.firstOrNull { it.id == templateId } ?: return
        val enemy = CombatEngine.spawnEnemy(
            template = tpl,
            playerLevel = state.player.level,
            stageIndex = state.player.currentStageIndex,
            difficulty = state.player.difficulty
        )
        _uiState.update { it.copy(huntingTargets = emptyList()) }
        startCombat(null, elite = tpl.isElite, boss = tpl.isBoss, customEnemy = enemy)
    }

    fun leaveHuntingGround() {
        val state = _uiState.value
        if (state.screen != GameScreen.HUNTING_GROUND) return
        audio.playUiTap()
        _uiState.update {
            it.copy(
                huntingTargets = emptyList(),
                lastBannerNotice = "悄然退出了猎魂秘林。",
                screen = GameScreen.DUNGEON_HUB
            )
        }
    }

    /** Launch a 1v1 turn-based Spirit Master Bot Duel against an unlocked Canon Story Rival! */
    fun startStoryRivalDuel(rivalId: String) {
        val state = _uiState.value
        if (state.screen != GameScreen.DUNGEON_HUB) return
        val p = state.player
        val tpl = GameData.storyRivalById(rivalId)
        if (p.currentStageIndex < tpl.stageIndex) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "需推进至第${tpl.stageIndex + 1}章方可向【${tpl.name}】发起演武切磋！") }
            return
        }
        val enemy = CombatEngine.spawnEnemy(
            template = tpl,
            playerLevel = p.level,
            stageIndex = maxOf(p.currentStageIndex, tpl.stageIndex),
            difficulty = p.difficulty
        )
        startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "STANDARD")
    }

    private fun openEventScreen(node: DungeonNode, evt: DungeonEvent) {
        when (evt.tone) {
            EventTone.AMBUSH -> audio.playAmbushAlarm()
            EventTone.CALAMITY -> audio.playNegativeEvent()
            EventTone.MYSTERY, EventTone.FORTUNE -> audio.playEventDiscover()
        }
        _uiState.update {
            val updatedPlayer = it.player.copy(seenEventIds = it.player.seenEventIds + evt.id)
            it.copy(
                player = updatedPlayer,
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
        audioMode: String = "STANDARD",
        bonusGold: Int = 0
    ) {
        cancelEnemyTurnJob()
        val state = _uiState.value
        val enemy = customEnemy ?: CombatEngine.spawnEnemy(
            template = GameData.enemiesForStage(state.player.currentStageIndex, elite, boss),
            playerLevel = state.player.level,
            stageIndex = state.player.currentStageIndex,
            difficulty = state.player.difficulty
        )
        audio.setCombatTension(false, false)
        when (audioMode) {
            "GOD_TRIAL" -> audio.playGodTrialStart()
            "AMBUSH" -> audio.playAmbushAlarm()
            else -> audio.playEncounterStart(isBoss = boss || godTrial)
        }
        val soul = GameData.soulById(state.player.activeSoulId)
        val derived = CombatEngine.computeDerivedStats(state.player, state.talents)
        val angelPct = if (soul.id == "six_winged_angel") 0.12f else 0f
        val openingPct = angelPct + derived.openingShieldPct
        val startingShield = (derived.maxHp * openingPct * (1f + derived.shieldBoostPct)).roundToInt()
        val combatPlayer = state.player.copy(shield = startingShield)

        val updatedNodes = if (node != null) markCleared(state.dungeonNodes, node.id) else state.dungeonNodes
        val enemyYrStr = CraftsmanAndGearEngine.formatYearsChinese(enemy.ringYears)
        val openingLine = if (enemy.template.introQuote.isNotBlank()) {
            "${enemy.template.introQuote}（${enemy.template.name} · $enemyYrStr）"
        } else {
            "遭遇【${enemy.template.name}】($enemyYrStr · ${enemy.template.element.displayName})！"
        }
        val logs = buildList {
            add(openingLine)
            if (startingShield > 0) {
                val shieldTitle = if (angelPct > 0f) "天使神辉" else "金身罡气"
                add("【$shieldTitle】开战自动凝结 $startingShield 点护身护盾！")
            }
            if (enemy.shield > 0) add("【兽王护盾】${enemy.template.name} 周身浮现 ${enemy.shield} 点厚重护盾！")
        }
        _uiState.update {
            it.copy(
                player = combatPlayer,
                currentNodeId = node?.id ?: it.currentNodeId,
                dungeonNodes = updatedNodes,
                combatEnemy = enemy,
                isPlayerTurn = true,
                shatterBuffTurns = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                pendingCombatBonusGold = bonusGold,
                isGodTrialCombat = godTrial,
                activeEvent = null,
                eventOutcomeText = null,
                combatLogs = logs,
                floatingNumbers = emptyList(),
                screen = GameScreen.COMBAT
            )
        }
    }

    fun startGodTrialBattle(path: GodTrialPath) {
        val state = _uiState.value
        if (state.screen != GameScreen.GOD_TRIAL_SELECT) return
        if (state.player.ascendedGodKing || state.player.godTrialStage >= 9) return
        if (state.player.godTrialPath != null && state.player.godTrialPath != path) return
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

    private fun applyDamageToEnemy(
        enemy: CombatEnemy,
        rawDmg: Int,
        ringTier: RingTier? = null,
        extraShieldBreakMult: Float = 1f
    ): Pair<CombatEnemy, Int> {
        val state = _uiState.value
        val (outMult, _) = EndlessAndGodhoodEngine.planarSuppressionMultipliers(state.player, enemy)
        val endlessMult = if (state.endlessRun.active && state.endlessRun.asuraTempSwordFloors > 0) 1.10f else 1f
        val executeMult = if (state.player.godhood.unlocked &&
            state.player.godhood.activeDomainPosition == GodPosition.ASURA_GOD &&
            enemy.hp < enemy.maxHp * 0.40f
        ) 1.25f else 1f
        val suppressShield = state.player.godhood.unlocked &&
            state.player.godhood.activeDomainPosition == GodPosition.ASURA_GOD
        var remaining = (rawDmg * outMult * endlessMult * executeMult).roundToInt().coerceAtLeast(1)
        var newShield = enemy.shield
        var totalDealt = 0
        if (newShield > 0 && !suppressShield) {
            val shieldMult = (if (ringTier == RingTier.MILLION_YEAR) 1.50f else 1f) * extraShieldBreakMult
            val shieldHit = (remaining * shieldMult).roundToInt()
            val absorbed = minOf(newShield, shieldHit)
            newShield -= absorbed
            totalDealt += absorbed
            remaining = if (shieldHit > absorbed) ((shieldHit - absorbed) / shieldMult).roundToInt() else 0
        }
        val hpLoss = minOf(enemy.hp, remaining)
        totalDealt += hpLoss
        return enemy.copy(
            hp = (enemy.hp - hpLoss).coerceAtLeast(0),
            shield = newShield
        ) to totalDealt
    }

    private enum class ControlKind { FREEZE, STUN, ROOT }

    private fun tryApplyHardControl(
        enemy: CombatEnemy,
        status: StatusState,
        kind: ControlKind,
        chance: Float
    ): Pair<StatusState, String?> {
        if (Random.nextFloat() >= chance) return status to null
        if (enemy.ccImmunityTurns > 0) {
            audio.playStatusImmune()
            return status to " [免控抵御]"
        }
        return when (kind) {
            ControlKind.FREEZE -> status.copy(frozenTurns = 1) to " [冰冻]"
            ControlKind.STUN -> status.copy(stunnedTurns = 1) to " [眩晕]"
            ControlKind.ROOT -> status.copy(rootedTurns = 1) to " [缠绕]"
        }
    }

    fun playerBasicAttack() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val enemy = state.combatEnemy
        val player = state.player
        val soul = GameData.soulById(player.activeSoulId)
        val nextStacks = if (soul.id == "clear_sky_hammer") (state.luanPiFengStacks + 1).coerceAtMost(5) else state.luanPiFengStacks
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, nextStacks, state.evasionBoostTurns, endlessOrNull)

        val spdCritBonus = if (stats.spd > enemy.spd) 0.05f else 0f
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f
        val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
            atk = stats.atk,
            skillMultiplier = 1.0f,
            ringYears = 0,
            isSameElement = false,
            skillBonusPct = if (soul.id == "six_winged_angel" && (enemy.template.element == ElementType.DARK || enemy.template.element == ElementType.POISON)) 0.25f else 0f,
            enemyDef = enemy.def,
            armorPenPct = (if (soul.id == "clear_sky_hammer") 0.18f else if (soul.form == SoulForm.TOOL) 0.12f else 0f) + stats.extraArmorPen,
            enemyArmorShred = enemy.status.armorShredTurns > 0,
            critChance = stats.critChance + spdCritBonus + turn0Crit,
            critMult = stats.critMultiplier,
            affinityBonusPct = stats.elemAffinityBonus
        )

        audio.playBasicAttack(soul.element, isCrit)

        val mpRegen = CombatEngine.basicAttackMpRegen(stats.maxMp, state.talents)
        val newMp = (player.mp + mpRegen).coerceAtMost(stats.maxMp)
        var newHp = player.hp
        var newStatus = enemy.status

        if (soul.id == "jade_phosphor_serpent") {
            newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 1).coerceAtMost(9))
        }

        val ext = player.externalBone
        if (ext != null && ext.vampPct > 0f) {
            newHp = (newHp + (rawDmg * ext.vampPct).roundToInt()).coerceAtMost(stats.maxHp)
            if (ElementType.POISON in ext.elements) {
                newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 1).coerceAtMost(9))
            }
        }

        val (damagedEnemy, dealt) = applyDamageToEnemy(
            enemy.copy(status = newStatus),
            rawDmg,
            extraShieldBreakMult = 1f + stats.shieldBreakBonus
        )
        val updatedPlayer = player.copy(hp = newHp, mp = newMp)
        if (nextStacks != state.luanPiFengStacks) {
            _uiState.update { it.copy(luanPiFengStacks = nextStacks) }
        }

        emitVfx(VfxKind.ELEMENT_STRIKE, soul.element, toEnemy = true, intensity = if (isCrit) 1.2f else 0.85f)
        emitPopup(if (isCrit) "暴击 -$dealt!" else "-$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = if (isCrit) 0xFFFFE082 else 0xFFFFFFFF)

        val soulTitle = if (player.isEvolved) soul.evolvedName else soul.name
        val stackNote = if (soul.id == "clear_sky_hammer") " [乱披风×$nextStacks]" else ""
        appendLog("催动【$soulTitle】平A突袭，斩出 $dealt 伤害${if (isCrit) "（要害暴击！）" else ""}$stackNote，回聚 $mpRegen 点魂力。")
        finalizePlayerAction(updatedPlayer, damagedEnemy)
    }

    /** 0-ring innate martial soul skill for Lv.1-10 Spirit Scholars before acquiring Ring #1. */
    fun playerCastInnateSkill() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val player = state.player
        val enemy = state.combatEnemy
        val soul = GameData.soulById(player.activeSoulId)
        val nextStacks = if (soul.id == "clear_sky_hammer") (state.luanPiFengStacks + 1).coerceAtMost(5) else state.luanPiFengStacks
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, nextStacks, state.evasionBoostTurns, endlessOrNull)
        val mpCost = CombatEngine.innateSkillMpCost(stats.maxMp, stats.mpCostReduction)
        if (player.mp < mpCost) {
            audio.playFail()
            appendLog("经脉魂力不足！施展【${soul.innateSkillName}】需 $mpCost 魂力。")
            return
        }

        val hits = if (soul.id == "swift_swallow") 2 else 1
        val mult = if (hits == 2) 0.72f else 1.32f
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f
        var totalDmg = 0
        var anyCrit = false
        repeat(hits) {
            val (hitDmg, crit) = CombatEngine.calculateSkillHitDamage(
                atk = stats.atk,
                skillMultiplier = mult,
                ringYears = 0,
                isSameElement = true,
                skillBonusPct = stats.skillDmgBonus,
                enemyDef = enemy.def,
                armorPenPct = (if (soul.id == "clear_sky_hammer") 0.22f else 0.06f) + stats.extraArmorPen,
                enemyArmorShred = enemy.status.armorShredTurns > 0,
                critChance = stats.critChance + (if (soul.id == "spirit_eyes") 0.12f else 0f) + turn0Crit,
                critMult = stats.critMultiplier,
                affinityBonusPct = stats.elemAffinityBonus
            )
            totalDmg += hitDmg
            if (crit) anyCrit = true
        }
        audio.playBasicAttack(soul.element, anyCrit)

        var newHp = player.hp
        var newShield = player.shield
        val shieldCap = (stats.maxHp * 0.65f).roundToInt()
        var newStatus = enemy.status
        var extra = ""
        when (soul.id) {
            "blue_silver_grass" -> {
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.ROOT, 0.35f)
                newStatus = ctrlSt
                if (ctrlTag != null) extra = ctrlTag
            }
            "titan_ape" -> {
                val sh = (stats.maxHp * 0.12f).roundToInt()
                newShield = (newShield + sh).coerceAtMost(shieldCap)
                extra = " [+$sh 盾]"
            }
            "evil_phoenix" -> {
                newStatus = newStatus.copy(burnStacks = (newStatus.burnStacks + 1).coerceAtMost(6), burnAtkSnapshot = stats.atk)
                extra = " [灼烧]"
            }
            "ice_scorpion" -> {
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.FREEZE, 0.30f)
                newStatus = ctrlSt
                if (ctrlTag != null) extra = ctrlTag
            }
            "jade_phosphor_serpent" -> {
                newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 2).coerceAtMost(9))
                extra = " [剧毒×2]"
            }
            "six_winged_angel" -> {
                val h = (stats.maxHp * 0.08f).roundToInt()
                newHp = (newHp + h).coerceAtMost(stats.maxHp)
                extra = " [+$h 圣愈]"
            }
            "spirit_eyes" -> {
                newStatus = newStatus.copy(blindTurns = 1)
                extra = " [精神干扰]"
            }
            "clear_sky_hammer" -> { extra = " [乱披风×$nextStacks]" }
        }

        val (damagedEnemy, dealt) = applyDamageToEnemy(
            enemy.copy(status = newStatus),
            totalDmg,
            extraShieldBreakMult = 1f + stats.shieldBreakBonus
        )
        val updatedPlayer = player.copy(hp = newHp, mp = (player.mp - mpCost).coerceAtLeast(0), shield = newShield)
        if (nextStacks != state.luanPiFengStacks) {
            _uiState.update { it.copy(luanPiFengStacks = nextStacks) }
        }

        emitVfx(VfxKind.ELEMENT_STRIKE, soul.element, toEnemy = true, intensity = if (anyCrit) 1.3f else 1.0f)
        emitPopup(if (anyCrit) "暴击 -$dealt!" else "-$dealt", isOnEnemy = true, isCrit = anyCrit, colorHex = 0xFF80E5FF)
        appendLog("武魂本源觉醒！施展【${soul.innateSkillName}】打出 $dealt 伤害！$extra")
        finalizePlayerAction(updatedPlayer, damagedEnemy)
    }

    fun playerCastRingSkill(ring: SpiritRing, useBonusSkill: Boolean = false) {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        if (ring.slotIndex in state.shatteredRingSlots) return

        val chosenBonus = if (useBonusSkill) ring.bonusSkill else null
        val isBonus = chosenBonus != null
        val skill = chosenBonus ?: ring.skill
        val cdKey = if (isBonus) ring.slotIndex + 100 else ring.slotIndex
        val remainingCd = state.ringSkillCooldowns[cdKey] ?: 0
        if (remainingCd > 0) {
            audio.playSkillCooldownDenied()
            appendLog("第${ring.slotIndex + 1}魂环【${skill.name}】调息冷却中（还剩 $remainingCd 回合）！")
            return
        }

        val player = state.player
        val enemy = state.combatEnemy
        val soul = GameData.soulById(player.activeSoulId)
        val nextStacks = if (soul.id == "clear_sky_hammer") (state.luanPiFengStacks + 1).coerceAtMost(5) else state.luanPiFengStacks
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, nextStacks, state.evasionBoostTurns, endlessOrNull)

        val clashActive = SynergyId.ICE_FIRE_CLASH in stats.activeSynergies
        val rawMpCost = CombatEngine.effectiveMpCost(
            ring = ring,
            skill = skill,
            maxMp = stats.maxMp,
            iceFireClashActive = clashActive,
            isBonusSkill = isBonus,
            costReductionPct = stats.mpCostReduction
        )
        val drainPressureMult = if (state.endlessRun.active &&
            state.endlessRun.affixImmuneFloors == 0 &&
            AbyssAffix.MP_DRAIN_PRESSURE in state.endlessRun.activeAffixes
        ) 1.15f else 1f
        val seaDomainDiscount = if (player.godhood.unlocked &&
            player.godhood.activeDomainPosition == GodPosition.SEA_GOD
        ) 0.70f else 1f
        val mpCost = (rawMpCost * drainPressureMult * seaDomainDiscount).roundToInt().coerceAtLeast(1)
        if (player.mp < mpCost) {
            audio.playFail()
            appendLog("经脉魂力不足！释放【${skill.name}】需 $mpCost 魂力。")
            return
        }

        val isSameElement = skill.element == soul.element || ring.element == soul.element
        var soulTraitDmgBonus = 0f
        if (soul.id == "ice_scorpion" && (enemy.status.frozenTurns > 0 || enemy.status.armorShredTurns > 0)) {
            soulTraitDmgBonus += 0.30f
        }
        if (soul.id == "six_winged_angel" && (enemy.template.element == ElementType.DARK || enemy.template.element == ElementType.POISON)) {
            soulTraitDmgBonus += 0.25f
        }
        if (soul.id == "swift_swallow" && stats.spd > enemy.spd) {
            soulTraitDmgBonus += 0.15f
        }
        val extraArmorPen = (if (soul.id == "clear_sky_hammer") 0.18f else 0f) + stats.extraArmorPen
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f

        var totalDmg = 0
        var anyCrit = false
        val hits = skill.hitCount.coerceAtLeast(1)

        repeat(hits) {
            val (hitDmg, crit) = CombatEngine.calculateSkillHitDamage(
                atk = stats.atk,
                skillMultiplier = skill.multiplier,
                ringYears = ring.years,
                isSameElement = isSameElement,
                skillBonusPct = stats.skillDmgBonus + soulTraitDmgBonus,
                enemyDef = enemy.def,
                armorPenPct = skill.armorPenPct + extraArmorPen,
                enemyArmorShred = enemy.status.armorShredTurns > 0,
                critChance = stats.critChance +
                    (if (skill.effectType == SkillEffectType.STUN_THUNDER) 0.12f else 0f) +
                    (if (stats.spd > enemy.spd) 0.05f else 0f) + turn0Crit,
                critMult = stats.critMultiplier,
                affinityBonusPct = stats.elemAffinityBonus
            )
            totalDmg += hitDmg
            if (crit) anyCrit = true
        }
        if (nextStacks != state.luanPiFengStacks) {
            _uiState.update { it.copy(luanPiFengStacks = nextStacks) }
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
        val shieldCap = (stats.maxHp * 0.65f).roundToInt()
        var newEnemyStatus = enemy.status

        val controlBonus = (if (soul.form == SoulForm.PLANT) 0.12f else 0f) +
            (if (soul.id == "blue_silver_grass") 0.15f else 0f)
        when (skill.effectType) {
            SkillEffectType.DRAIN_VAMP -> {
                val vitalBoost = if (SynergyId.VITAL_SPRING in stats.activeSynergies) 1.30f else 1f
                val heal = (totalDmg * skill.healPct * vitalBoost).roundToInt()
                    .coerceIn(8, (stats.maxHp * 0.35f).roundToInt().coerceAtLeast(8))
                newHp = (newHp + heal).coerceAtMost(stats.maxHp)
                if (SynergyId.VITAL_SPRING in stats.activeSynergies) {
                    newMp = (newMp + max(8, (stats.maxMp * 0.06f).roundToInt())).coerceAtMost(stats.maxMp)
                    extraLog += " [生机滋养回蓝]"
                }
                val (ctrlSt, ctrlTag) = tryApplyHardControl(
                    enemy,
                    newEnemyStatus,
                    ControlKind.ROOT,
                    (skill.statusChance + controlBonus).coerceAtMost(0.75f)
                )
                newEnemyStatus = ctrlSt
                if (ctrlTag != null) extraLog += ctrlTag
                emitPopup("+$heal HP", isOnEnemy = false, colorHex = 0xFF47D967)
            }
            SkillEffectType.SHIELD_SLAM -> {
                val addShield = (stats.maxHp * skill.shieldPct * (1f + stats.shieldBoostPct)).roundToInt()
                newShield = (newShield + addShield).coerceAtMost(shieldCap)
                if (SynergyId.MAGMA_CRUSH in stats.activeSynergies) {
                    val magma = (addShield * 0.80f).roundToInt()
                    totalDmg += magma
                    extraLog += " [熔岩重压+$magma]"
                }
                val (ctrlSt, ctrlTag) = tryApplyHardControl(
                    enemy,
                    newEnemyStatus,
                    ControlKind.STUN,
                    (skill.statusChance + controlBonus * 0.5f).coerceAtMost(0.70f)
                )
                newEnemyStatus = ctrlSt
                if (ctrlTag != null) extraLog += ctrlTag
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
                    val detonate = (stats.atk * 0.55f * newEnemyStatus.burnStacks * (1f + stats.dotDmgBonus)).roundToInt()
                    totalDmg += detonate
                    extraLog += " [风助火势引爆+$detonate]"
                }
            }
            SkillEffectType.FREEZE_STRIKE -> {
                val (ctrlSt, ctrlTag) = tryApplyHardControl(
                    enemy,
                    newEnemyStatus,
                    ControlKind.FREEZE,
                    (skill.statusChance + controlBonus * 0.5f).coerceAtMost(0.70f)
                )
                newEnemyStatus = ctrlSt
                if (ctrlTag != null) extraLog += ctrlTag
            }
            SkillEffectType.STUN_THUNDER -> {
                val stunProb = if (SynergyId.NEURO_SHOCK in stats.activeSynergies && newEnemyStatus.poisonStacks > 0) {
                    (skill.statusChance * 1.6f).coerceAtMost(0.75f)
                } else {
                    (skill.statusChance + controlBonus * 0.5f).coerceAtMost(0.75f)
                }
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newEnemyStatus, ControlKind.STUN, stunProb)
                newEnemyStatus = ctrlSt
                if (ctrlTag != null) {
                    extraLog += if (ctrlTag == " [眩晕]") {
                        if (SynergyId.NEURO_SHOCK in stats.activeSynergies && newEnemyStatus.poisonStacks > 0) " [神经麻痹!]" else " [麻痹]"
                    } else ctrlTag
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
                val addShield = (stats.maxHp * skill.shieldPct * (1f + stats.shieldBoostPct)).roundToInt()
                val heal = (stats.maxHp * skill.healPct).roundToInt()
                newShield = (newShield + addShield).coerceAtMost(shieldCap)
                newHp = (newHp + heal).coerceAtMost(stats.maxHp)
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(blindTurns = 1)
                    extraLog += " [致盲]"
                }
            }
            SkillEffectType.CURSE_SIPHON -> {
                newMp = (newMp + max(10, (stats.maxMp * 0.05f).roundToInt())).coerceAtMost(stats.maxMp)
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(curseTurns = 2)
                    extraLog += " [诅咒降攻]"
                }
            }
            SkillEffectType.MULTI_HIT -> {
                when (skill.element) {
                    ElementType.FIRE -> if (Random.nextFloat() < skill.statusChance) {
                        newEnemyStatus = newEnemyStatus.copy(
                            burnStacks = (newEnemyStatus.burnStacks + 2).coerceAtMost(6),
                            burnAtkSnapshot = stats.atk
                        )
                        extraLog += " [连击灼烧×2]"
                    }
                    ElementType.POISON -> if (Random.nextFloat() < skill.statusChance) {
                        newEnemyStatus = newEnemyStatus.copy(poisonStacks = (newEnemyStatus.poisonStacks + 2).coerceAtMost(9))
                        extraLog += " [连击剧毒×2]"
                    }
                    ElementType.THUNDER -> {
                        val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newEnemyStatus, ControlKind.STUN, skill.statusChance.coerceAtMost(0.70f))
                        newEnemyStatus = ctrlSt
                        if (ctrlTag != null) extraLog += if (ctrlTag == " [眩晕]") " [雷霆麻痹]" else ctrlTag
                    }
                    ElementType.ICE -> {
                        val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newEnemyStatus, ControlKind.FREEZE, skill.statusChance.coerceAtMost(0.70f))
                        newEnemyStatus = ctrlSt
                        if (ctrlTag != null) extraLog += if (ctrlTag == " [冰冻]") " [寒冰冻结]" else ctrlTag
                    }
                    else -> if (skill.statusChance > 0f && Random.nextFloat() < skill.statusChance) {
                        newEnemyStatus = newEnemyStatus.copy(armorShredTurns = 2)
                        extraLog += " [连击破甲]"
                    }
                }
            }
            else -> {}
        }

        if (soul.id == "jade_phosphor_serpent") {
            newEnemyStatus = newEnemyStatus.copy(poisonStacks = (newEnemyStatus.poisonStacks + 1).coerceAtMost(9))
        }

        // Apply optional secondary shield/heal attached to diverse catalog skills
        if (skill.effectType != SkillEffectType.SHIELD_SLAM && skill.effectType != SkillEffectType.HOLY_PURIFY_STRIKE && skill.shieldPct > 0f) {
            newShield = (newShield + (stats.maxHp * skill.shieldPct * (1f + stats.shieldBoostPct)).roundToInt()).coerceAtMost(shieldCap)
        }
        if (skill.effectType != SkillEffectType.DRAIN_VAMP && skill.effectType != SkillEffectType.HOLY_PURIFY_STRIKE && skill.healPct > 0f) {
            newHp = (newHp + (stats.maxHp * skill.healPct).roundToInt()).coerceAtMost(stats.maxHp)
        }

        if (skill.element == ElementType.GRASS && SynergyId.ROOT_GUARD in stats.activeSynergies) {
            val rootShield = (stats.maxHp * 0.08f * (1f + stats.shieldBoostPct)).roundToInt()
            newShield = (newShield + rootShield).coerceAtMost(shieldCap)
            extraLog += " [根深蒂固+${rootShield}盾]"
        }

        player.externalBone?.let { ext ->
            if (ext.vampPct > 0f) {
                newHp = (newHp + (totalDmg * ext.vampPct * 0.6f).roundToInt()).coerceAtMost(stats.maxHp)
            }
        }

        val cdTurns = CombatEngine.ringSkillCooldown(ring.tier, isBonusSkill = isBonus)
        if (cdTurns > 0) {
            _uiState.update { it.copy(ringSkillCooldowns = it.ringSkillCooldowns + (cdKey to cdTurns)) }
        }

        val (updatedEnemy, dealt) = applyDamageToEnemy(
            enemy.copy(status = newEnemyStatus),
            totalDmg,
            ring.tier,
            extraShieldBreakMult = 1f + stats.shieldBreakBonus
        )
        val updatedPlayer = player.copy(hp = newHp, mp = newMp, shield = newShield)

        emitVfx(
            kind = VfxKind.RING_CAST_RISE,
            element = skill.element,
            ringSlotIndex = ring.slotIndex,
            ringTier = ring.tier,
            toEnemy = true,
            intensity = when {
                ring.tier == RingTier.MILLION_YEAR -> 1.85f
                ring.tier == RingTier.HUNDRED_THOUSAND_YEAR -> 1.55f
                anyCrit -> 1.35f
                else -> 1.05f
            },
            soulId = player.activeSoulId,
            skillLabel = skill.name
        )
        emitPopup(
            text = if (anyCrit) "CRIT -$dealt!" else "-$dealt",
            isOnEnemy = true,
            isCrit = anyCrit,
            colorHex = if (anyCrit) 0xFFFFE082 else 0xFF80E5FF
        )

        val affPct = ((0.25f + stats.elemAffinityBonus) * 100).roundToInt()
        val affLabel = if (isSameElement) "（本源共鸣+${affPct}%）" else ""
        val tierTag = if (ring.tier.ordinal >= RingTier.TEN_THOUSAND_YEAR.ordinal) "[${ring.tier.displayName}]" else ""
        val cdTag = if (cdTurns > 0) " [冷却${cdTurns}回合]" else ""
        appendLog("第${ring.slotIndex + 1}魂环$tierTag 骤亮！释放【${skill.name}】$affLabel 轰出 $dealt 伤害！$extraLog$cdTag")
        finalizePlayerAction(updatedPlayer, updatedEnemy, justSetRingCdKey = if (cdTurns > 0) cdKey else null)
    }

    /** Alias kept for compatibility; delegates to active martial soul's unique signature art. */
    fun playerShatterRing() = playerUseSignatureArt()

    /**
     * Unique Martial Soul Signature Art:
     * - ONLY Clear Sky Hammer (昊天锤) can perform 大须弥炸环 (Ring Shatter)!
     * - The other 9 martial souls each unleash their own canon-faithful active ultimate with cooldown.
     */
    fun playerUseSignatureArt() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val player = state.player
        val enemy = state.combatEnemy
        val soul = GameData.soulById(player.activeSoulId)

        if (soul.canShatterRings) {
            // EXCLUSIVE TO CLEAR SKY HAMMER (昊天锤): 大须弥炸环
            val available = player.activeRings.filter { it.slotIndex !in state.shatteredRingSlots }
            val targetRing = available.maxByOrNull { it.years }
            if (targetRing == null) {
                audio.playFail()
                appendLog("尚无可震碎的魂环！需至少拥有 1 枚未碎魂环方可施展【大须弥炸环】。")
                return
            }
            val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
            val preStats = CombatEngine.computeDerivedStats(
                player = player,
                talents = state.talents,
                shatterBuffTurns = 0,
                luanPiFengStacks = state.luanPiFengStacks,
                evasionBoostTurns = state.evasionBoostTurns,
                endless = endlessOrNull
            )
            audio.playRingShatter(targetRing.tier)
            val yearMult = CombatEngine.ringYearPowerMultiplier(targetRing.years)
            val blastRaw = (preStats.atk * (1.85f + yearMult * 0.55f)).roundToInt()
            val (updatedEnemy, dealt) = applyDamageToEnemy(
                enemy,
                blastRaw,
                targetRing.tier,
                extraShieldBreakMult = 1.6f + preStats.shieldBreakBonus
            )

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
                intensity = 1.85f,
                soulId = soul.id,
                skillLabel = "大须弥炸环"
            )
            emitPopup("大须弥炸环 -$dealt!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFF4D6A)
            appendLog("【昊天锤 · 大须弥炸环】强行震碎第${targetRing.slotIndex + 1}环(${targetRing.tier.displayName})！轰出 $dealt 毁灭伤，2回合攻击×1.85！")
            finalizePlayerAction(player, updatedEnemy)
            return
        }

        // All other 9 Martial Souls use cooldown & MP gated canon signature arts
        if (state.signatureArtCooldown > 0) {
            audio.playSkillCooldownDenied()
            appendLog("【${soul.signatureArtName}】尚在冷却中（剩余 ${state.signatureArtCooldown} 回合）。")
            return
        }

        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, state.luanPiFengStacks, state.evasionBoostTurns, endlessOrNull)
        val sigMpCost = CombatEngine.signatureArtMpCost(soul, stats.maxMp, stats.mpCostReduction)
        if (player.mp < sigMpCost) {
            audio.playFail()
            appendLog("经脉魂力不足！施展【${soul.signatureArtName}】需 $sigMpCost 魂力。")
            return
        }

        val topYears = player.activeRings.maxOfOrNull { it.years } ?: 0
        var newHp = player.hp
        var newMp = (player.mp - sigMpCost).coerceAtLeast(0)
        var newShield = player.shield
        val shieldCap = (stats.maxHp * 0.65f).roundToInt()
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f
        var newStatus = enemy.status
        var updatedEnemy = enemy
        var extraEvasionTurns = state.evasionBoostTurns

        audio.playSignatureArt(soul.id, RingTier.fromYears(topYears))
        when (soul.id) {
            "blue_silver_grass" -> {
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.55f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.10f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus
                )
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.ROOT, 1.0f)
                newStatus = ctrlSt
                val heal = (stats.maxHp * 0.14f).roundToInt()
                val mpGain = (stats.maxMp * 0.14f).roundToInt()
                newHp = (newHp + heal).coerceAtMost(stats.maxHp)
                newMp = (newMp + mpGain).coerceAtMost(stats.maxMp)
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.GRASS, toEnemy = true, intensity = 1.5f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("蓝银领域 -$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = 0xFF47D967)
                val ccNote = if (ctrlTag == " [免控抵御]") "（目标免控）" else "并定身敌人"
                appendLog("【蓝银领域 · 寄生缚杀】展开！消耗 $sigMpCost 魂力造成 $dealt 伤害$ccNote，回复 $heal 生命与 $mpGain 魂力！")
            }
            "titan_ape" -> {
                val addShield = (stats.maxHp * 0.32f).roundToInt()
                newShield = (newShield + addShield).coerceAtMost(shieldCap)
                newStatus = newStatus.copy(armorShredTurns = 2)
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.85f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.25f + stats.extraArmorPen, true,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus
                )
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1.4f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.EARTH, toEnemy = true, intensity = 1.6f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("苍穹破 -$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = 0xFFFFB74D)
                appendLog("【泰坦苍穹破】凝结 $addShield 点厚盾并重力砸出 $dealt 伤害，附加 2 回合破甲！")
            }
            "evil_phoenix" -> {
                val stacks = enemy.status.burnStacks
                val detonateTrueDmg = if (stacks > 0) (stats.atk * 0.85f * stacks * 1.25f * (1f + stats.dotDmgBonus)).roundToInt() else 0
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.75f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.15f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus
                )
                newStatus = newStatus.copy(burnStacks = 2, burnAtkSnapshot = stats.atk)
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg + detonateTrueDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.FIRE, toEnemy = true, intensity = 1.7f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("凤凰啸天 -$dealt!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFF5729)
                appendLog("【凤凰啸天击】引爆 $stacks 层灼烧（+$detonateTrueDmg 真伤）并轰出总计 $dealt 伤害，重燃 2 层邪火！")
            }
            "ice_scorpion" -> {
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.FREEZE, 0.85f)
                newStatus = ctrlSt.copy(armorShredTurns = 2)
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.95f, topYears, true, stats.skillDmgBonus + 0.30f, enemy.def,
                    0.30f + stats.extraArmorPen, true,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus
                )
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.ICE, toEnemy = true, intensity = 1.6f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("永冻之域 -$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = 0xFF64E8FF)
                val ccNote = when (ctrlTag) {
                    " [冰冻]" -> "，敌方彻底冻结！"
                    " [免控抵御]" -> "，敌方免控抵御冻结并承受 2 回合破甲！"
                    else -> "，施加 2 回合破甲！"
                }
                appendLog("【永冻之域 · 冰帝之螯】穿透护甲斩出 $dealt 极寒伤$ccNote")
            }
            "blue_lightning_dragon" -> {
                var sum = 0
                var critAny = false
                repeat(3) {
                    val (hit, c) = CombatEngine.calculateSkillHitDamage(
                        stats.atk, 0.82f, topYears, true, stats.skillDmgBonus, enemy.def,
                        0.25f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                        stats.critChance + 0.15f + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus
                    )
                    sum += hit
                    if (c) critAny = true
                }
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.STUN, 0.70f)
                newStatus = ctrlSt
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), sum, extraShieldBreakMult = 1.75f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.THUNDER, toEnemy = true, intensity = 1.7f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("真龙怒雷 -$dealt!", isOnEnemy = true, isCrit = critAny, colorHex = 0xFFB388FF)
                val ccNote = when (ctrlTag) {
                    " [眩晕]" -> "，敌方陷入麻痹！"
                    " [免控抵御]" -> "（目标免控抵御）！"
                    else -> "！"
                }
                appendLog("【雷霆万钧 · 真龙怒雷】3 段紫雷轰出 $dealt 破盾雷伤$ccNote")
            }
            "swift_swallow" -> {
                var sum = 0
                var critAny = false
                repeat(3) {
                    val (hit, c) = CombatEngine.calculateSkillHitDamage(
                        stats.atk, 0.72f, topYears, true, stats.skillDmgBonus + 0.15f, enemy.def,
                        0.15f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                        stats.critChance + 0.12f + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus
                    )
                    sum += hit
                    if (c) critAny = true
                }
                extraEvasionTurns = 1
                val (e2, dealt) = applyDamageToEnemy(enemy, sum, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.WIND, toEnemy = true, intensity = 1.55f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("疾风残影 -$dealt", isOnEnemy = true, isCrit = critAny, colorHex = 0xFF45E6C8)
                appendLog("【疾风残影 · 瞬影连斩】消耗 $sigMpCost 魂力极速 3 连斩出 $dealt 伤害，本回合闪避+45%！")
            }
            "jade_phosphor_serpent" -> {
                val stacks = (enemy.status.poisonStacks + 3).coerceAtMost(9)
                newStatus = newStatus.copy(poisonStacks = stacks)
                val poisonBurst = (enemy.maxHp * 0.035f * stacks * 1.30f * (1f + stats.dotDmgBonus)).roundToInt().coerceAtLeast(stats.atk)
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), poisonBurst, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.POISON, toEnemy = true, intensity = 1.6f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("万毒蚀骨 -$dealt", isOnEnemy = true, isCrit = true, colorHex = 0xFFB566FF)
                appendLog("【碧磷毒阵 · 万毒蚀骨】剧毒飙升至 $stacks 层并立刻引爆 $dealt 无视护甲真伤！")
            }
            "six_winged_angel" -> {
                val heal = (stats.maxHp * 0.22f).roundToInt()
                newHp = (newHp + heal).coerceAtMost(stats.maxHp)
                newStatus = newStatus.copy(blindTurns = 2)
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.80f, topYears, true, stats.skillDmgBonus + 0.25f, enemy.def,
                    0.20f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus
                )
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.LIGHT, toEnemy = true, intensity = 1.65f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("天使裁决 -$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = 0xFFFFF59D)
                appendLog("【天使领域 · 圣裁净化】圣辉回复 $heal 生命，降下 $dealt 神圣裁决并令敌方致盲 2 回合！")
            }
            else -> { // spirit_eyes
                val (rawDmg, _) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.95f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.70f + stats.extraArmorPen, true, 1.0f, stats.critMultiplier, stats.elemAffinityBonus
                )
                newStatus = newStatus.copy(blindTurns = 2, curseTurns = 2)
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.DARK, toEnemy = true, intensity = 1.65f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("灵魂冲击 -$dealt!", isOnEnemy = true, isCrit = true, colorHex = 0xFFDFB8FF)
                appendLog("【灵魂冲击 · 命运洞穿】穿透护甲精神必暴 $dealt 伤害，令敌方致盲并诅咒 2 回合！")
            }
        }

        _uiState.update {
            it.copy(
                signatureArtCooldown = soul.signatureCooldown,
                evasionBoostTurns = extraEvasionTurns
            )
        }
        val updatedPlayer = player.copy(hp = newHp, mp = newMp, shield = newShield)
        finalizePlayerAction(updatedPlayer, updatedEnemy)
    }

    fun playerUsePotion() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        if (state.player.potions <= 0) {
            audio.playFail()
            return
        }
        val stats = CombatEngine.computeDerivedStats(state.player, state.talents, state.shatterBuffTurns, state.luanPiFengStacks, state.evasionBoostTurns)
        val healMult = state.player.difficulty.healMult
        val healHp = (stats.maxHp * 0.40f * healMult).roundToInt().coerceAtLeast(24)
        val healMp = (stats.maxMp * 0.38f * healMult).roundToInt().coerceAtLeast(24)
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

    private fun finalizePlayerAction(
        updatedPlayer: PlayerState,
        updatedEnemy: CombatEnemy,
        justSetRingCdKey: Int? = null,
        allowArtifactFollowup: Boolean = true
    ) {
        val preState = _uiState.value
        val usedPotion = updatedPlayer.potions < preState.player.potions
        val prevTotal = preState.combatEnemy?.let { it.hp + it.shield } ?: 0
        val dealtToEnemy = (prevTotal - (updatedEnemy.hp + updatedEnemy.shield)).coerceAtLeast(0)
        val isActiveSkill = !usedPotion && (justSetRingCdKey != null || updatedPlayer.mp < preState.player.mp)

        var pNext = updatedPlayer
        var eNext = updatedEnemy
        val endlessActive = preState.endlessRun.active
        val affixes = if (endlessActive && preState.endlessRun.affixImmuneFloors == 0) {
            preState.endlessRun.activeAffixes
        } else emptyList()

        if (AbyssAffix.THORNS_CARAPACE in affixes &&
            dealtToEnemy > 0 &&
            pNext.godhood.activeDomainPosition != GodPosition.LIFE_GOD
        ) {
            val thorns = (dealtToEnemy * 0.06f).roundToInt().coerceAtLeast(1)
            pNext = pNext.copy(hp = (pNext.hp - thorns).coerceAtLeast(1))
            emitPopup("反甲 -$thorns", isOnEnemy = false, colorHex = 0xFFFF6E80)
        }

        if (pNext.godhood.unlocked && !usedPotion && (dealtToEnemy > 0 || isActiveSkill)) {
            val blessGain = if (endlessActive) preState.endlessRun.blessings.sumOf { it.divineGainBonus } else 0
            val baseGain = if (isActiveSkill) 18 else 12
            var g = pNext.godhood.copy(
                divinePower = EndlessAndGodhoodEngine.gainDivinePower(pNext.godhood.divinePower, baseGain, blessGain)
            )
            val artifact = g.superArtifact
            if (allowArtifactFollowup && isActiveSkill && artifact != null && eNext.hp > 0) {
                val nextCounter = g.artifactSkillCounter + 1
                if (nextCounter >= 2) {
                    g = g.copy(artifactSkillCounter = 0)
                    val curStats = CombatEngine.computeDerivedStats(
                        pNext,
                        preState.talents,
                        preState.shatterBuffTurns,
                        preState.luanPiFengStacks,
                        preState.evasionBoostTurns,
                        if (endlessActive) preState.endlessRun else null
                    )
                    val fuRaw = EndlessAndGodhoodEngine.calculateSuperArtifactFollowupDamage(curStats.atk, artifact, eNext.def)
                    val (eAfterFu, fuDealt) = applyDamageToEnemy(eNext, fuRaw)
                    eNext = eAfterFu
                    val shieldCap = (curStats.maxHp * 0.65f).roundToInt()
                    when (artifact) {
                        SuperArtifact.SEA_GOD_TRIDENT -> eNext = eNext.copy(status = eNext.status.copy(armorShredTurns = 2))
                        SuperArtifact.ASURA_DEMON_SWORD -> eNext = eNext.copy(status = eNext.status.copy(curseTurns = 2))
                        SuperArtifact.ANGEL_HOLY_SWORD -> pNext = pNext.copy(shield = (pNext.shield + (curStats.maxHp * 0.10f).roundToInt()).coerceAtMost(shieldCap))
                        SuperArtifact.RAKSHASA_SCYTHE -> {
                            val vamp = (fuDealt * 0.25f).roundToInt().coerceAtLeast(12)
                            pNext = pNext.copy(hp = (pNext.hp + vamp).coerceAtMost(curStats.maxHp))
                            eNext = eNext.copy(status = eNext.status.copy(poisonStacks = (eNext.status.poisonStacks + 1).coerceAtMost(10)))
                        }
                    }
                    emitVfx(VfxKind.SUPER_ARTIFACT_FOLLOWUP, artifact.element, toEnemy = true, intensity = 1.25f, skillLabel = artifact.displayName)
                    emitPopup("${artifact.displayName} -$fuDealt", isOnEnemy = true, isCrit = true, colorHex = 0xFFFFD859)
                    appendLog("【超神器连携 · ${artifact.displayName}】器灵自主追击，爆斩 $fuDealt 神伤！")
                } else {
                    g = g.copy(artifactSkillCounter = nextCounter)
                }
            }
            pNext = pNext.copy(godhood = g)
        }

        if (eNext.hp <= 0) {
            cancelEnemyTurnJob()
            handleCombatVictory(pNext, eNext)
            return
        }

        _uiState.update {
            it.copy(
                player = pNext,
                combatEnemy = eNext,
                isPlayerTurn = false
            )
        }

        cancelEnemyTurnJob()
        enemyTurnJob = viewModelScope.launch {
            delay(if (_uiState.value.fastCombatSpeed) 250L else 620L)
            executeEnemyTurn(justSetRingCdKey)
        }
    }

    private fun executeEnemyTurn(justSetRingCdKey: Int? = null) {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || state.isPlayerTurn) return
        val enemy0 = state.combatEnemy ?: return
        var player = state.player
        val soul = GameData.soulById(player.activeSoulId)
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, state.luanPiFengStacks, state.evasionBoostTurns, endlessOrNull)
        val affixes = if (state.endlessRun.active && state.endlessRun.affixImmuneFloors == 0) {
            state.endlessRun.activeAffixes
        } else emptyList()
        var enemy = enemy0
        var st = enemy.status

        // 1. Start-of-turn DoT: Poison & Burn (scaled by elemAffinityLv dotDmgBonus + God Domains)
        if (st.poisonStacks > 0) {
            val poisonDomainMult = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.RAKSHASA_GOD) 1.50f else 1f
            val poisonMult = (if (soul.id == "jade_phosphor_serpent") 1.30f else 1f) * (1f + stats.dotDmgBonus) * poisonDomainMult
            val poisonDmg = (enemy.maxHp * 0.025f * st.poisonStacks * poisonMult).roundToInt().coerceAtLeast(4)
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
            val angelBurnMult = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.ANGEL_GOD) 2.0f else 1f
            val phoenixBurnMult = (if (soul.id == "evil_phoenix") 1.25f else 1f) * (1f + stats.dotDmgBonus) * angelBurnMult
            val burnBase = (max(stats.atk, st.burnAtkSnapshot) * 0.24f * st.burnStacks * phoenixBurnMult).roundToInt().coerceAtLeast(4)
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

        // Boss Enrage trigger at < 40% HP!
        if (enemy.template.isBoss && !enemy.isEnraged && enemy.hp < (enemy.maxHp * 0.40f)) {
            val rageShield = (enemy.maxHp * 0.22f).roundToInt()
            enemy = enemy.copy(
                isEnraged = true,
                shield = enemy.shield + rageShield,
                maxShield = max(enemy.maxShield, enemy.shield + rageShield)
            )
            audio.playBossEnrage()
            emitPopup("兽皇狂怒!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFF4D6A)
            appendLog("【兽皇狂怒】${enemy.template.name} 陷入狂暴！攻击永久+25%，并凝聚 $rageShield 点护体兽盾！")
        }

        // Endless 15-Turn Boss的神威狂暴 (+15% atk/pen per turn from turn 15+)
        if (enemy.isEndlessFloor && enemy.template.isBoss && enemy.turnCounter >= 15) {
            val nextEnrage = enemy.endlessBossEnrageStacks + 1
            enemy = enemy.copy(
                endlessBossEnrageStacks = nextEnrage,
                atk = (enemy.atk * 1.15f).roundToInt(),
                isEnraged = true
            )
            audio.playBossEnrage()
            emitPopup("神威狂暴×$nextEnrage", isOnEnemy = true, isCrit = true, colorHex = 0xFFFF4D6A)
            appendLog("【深渊Boss · 神威狂暴×$nextEnrage】第${enemy.turnCounter + 1}回合触发深渊神威暴走，敌方攻击再暴增 15%！")
        }

        // Endless Turn-Shield Affix
        if (AbyssAffix.ENEMY_TURN_SHIELD in affixes &&
            player.godhood.activeDomainPosition != GodPosition.ASURA_GOD
        ) {
            val affShield = (enemy.maxHp * 0.05f).roundToInt().coerceAtLeast(10)
            enemy = enemy.copy(
                shield = enemy.shield + affShield,
                maxShield = max(enemy.maxShield, enemy.shield + affShield)
            )
        }

        // 2. Skip-turn control checks (also interrupts Boss charging!)
        val skipped = when {
            st.frozenTurns > 0 -> {
                st = st.copy(frozenTurns = st.frozenTurns - 1)
                audio.playControlLocked()
                appendLog(if (enemy.isChargingSpecial) "极寒冻结成功打断了 ${enemy.template.name} 的毁灭蓄力！" else "极寒霜晶封锁全身！${enemy.template.name} 动弹不得！")
                true
            }
            st.stunnedTurns > 0 -> {
                st = st.copy(stunnedTurns = st.stunnedTurns - 1)
                audio.playControlLocked()
                appendLog(if (enemy.isChargingSpecial) "雷霆麻痹瞬间打断了 ${enemy.template.name} 的毁灭蓄力！" else "雷霆麻痹震荡经脉！${enemy.template.name} 陷入眩晕！")
                true
            }
            st.rootedTurns > 0 -> {
                st = st.copy(rootedTurns = st.rootedTurns - 1)
                audio.playControlLocked()
                appendLog(if (enemy.isChargingSpecial) "蓝银藤蔓死死缠住，打断了 ${enemy.template.name} 的毁灭蓄力！" else "蓝银藤蔓锁住四肢！${enemy.template.name} 挣脱失败！")
                true
            }
            else -> false
        }
        if (skipped) {
            if (enemy.isChargingSpecial) {
                enemy = enemy.copy(isChargingSpecial = false)
            }
            val immunityTurns = if (enemy.template.isBoss) 2 else 1
            enemy = enemy.copy(ccImmunityTurns = immunityTurns)
            appendLog("${enemy.template.name} 震散控场后获得 $immunityTurns 回合【免控护体】！")
        } else {
            if (enemy.ccImmunityTurns > 0) {
                enemy = enemy.copy(ccImmunityTurns = (enemy.ccImmunityTurns - 1).coerceAtLeast(0))
            }

            // Periodic Elite/Boss shield refresh (only for non-SpiritMaster beasts; Spirit Masters use their own shield rings!)
            if (!enemy.isSpiritMaster && ((enemy.template.isBoss && enemy.turnCounter % 3 == 1) || (enemy.template.isElite && !enemy.template.isBoss && enemy.turnCounter % 4 == 2))) {
                val addSh = (enemy.maxHp * if (enemy.template.isBoss) 0.18f else 0.14f).roundToInt()
                enemy = enemy.copy(shield = enemy.shield + addSh, maxShield = max(enemy.maxShield, enemy.shield + addSh))
                appendLog("${enemy.template.name} 运转妖力凝聚了 $addSh 点护盾！")
            }

            val spdDodgeBonus = ((stats.spd - enemy.spd).coerceAtLeast(0) * 0.004f).coerceAtMost(0.08f)
            val isBlindMiss = st.blindTurns > 0 && Random.nextFloat() < 0.55f
            val asuraNoDodge = player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.ASURA_GOD
            val isDodge = Random.nextFloat() < (stats.dodgeChance + spdDodgeBonus).coerceAtMost(0.80f)
            val (_, planarTakenMult) = EndlessAndGodhoodEngine.planarSuppressionMultipliers(player, enemy)
            val frenzyMult = if (AbyssAffix.BLOOD_FRENZY in affixes && enemy.hp < enemy.maxHp * 0.40f) 1.15f else 1f
            val bossEnrageMult = if (enemy.endlessBossEnrageStacks > 0) 1f + enemy.endlessBossEnrageStacks * 0.10f else 1f
            val domainRuleTakenMult = if (state.endlessRun.active) state.endlessRun.godRuleTakenDmgMult else 1f
            val takenScale = planarTakenMult * frenzyMult * bossEnrageMult * domainRuleTakenMult
            val shieldDecayMult = if (AbyssAffix.SHIELD_DECAY in affixes) 1.12f else 1f

            if (EndlessAndGodhoodEngine.tryDivineSenseInterrupt(player, enemy)) {
                audio.playControlLocked()
                enemy = enemy.copy(isChargingSpecial = false)
                emitPopup("神识压制!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFFD859)
                appendLog("【神识压制】你神王神念洞穿虚空，强行打断并震退了 ${enemy.template.name} 本回合的攻势！")
            } else if (enemy.isSpiritMaster) {
                // ======================== SPIRIT MASTER AI BOT TURN ========================
                val decision = SpiritMasterBotAi.decideAction(enemy, player.shield)
                when (decision) {
                    is BotDecision.CastRingSkill -> {
                        val bRing = decision.ring
                        val bSkill = decision.skill
                        val nextCds = enemy.ringCooldowns
                            .mapValues { (_, v) -> v - 1 }
                            .filterValues { it > 0 }
                            .toMutableMap()
                        nextCds[bRing.slotIndex] = decision.cooldownTurns
                        enemy = enemy.copy(
                            mp = (enemy.mp - decision.mpCost).coerceAtLeast(0),
                            ringCooldowns = nextCds,
                            lastCastRingIndex = bRing.slotIndex
                        )
                        val is100k = bRing.years >= 100_000
                        emitVfx(
                            kind = VfxKind.RING_CAST_RISE,
                            element = bSkill.element,
                            ringSlotIndex = bRing.slotIndex,
                            ringTier = bRing.tier,
                            toEnemy = false,
                            intensity = if (is100k) 1.65f else 1.25f,
                            soulId = enemy.martialSoulId.orEmpty(),
                            skillLabel = "${enemy.template.name} · 第${bRing.slotIndex + 1}魂技【${bSkill.name}】"
                        )
                        var supportNote = ""
                        if (bSkill.shieldPct > 0f && !asuraNoDodge) {
                            val addSh = (enemy.maxHp * (bSkill.shieldPct * 0.50f).coerceAtMost(0.16f)).roundToInt().coerceAtLeast(18)
                            enemy = enemy.copy(shield = enemy.shield + addSh, maxShield = max(enemy.maxShield, enemy.shield + addSh))
                            emitVfx(VfxKind.SHIELD_UP, bSkill.element, toEnemy = true, intensity = 0.85f)
                            supportNote += " 凝盾+$addSh"
                        }
                        if (bSkill.healPct > 0f) {
                            val healAmt = (enemy.maxHp * (bSkill.healPct * 0.35f).coerceAtMost(0.10f)).roundToInt().coerceAtLeast(15)
                            enemy = enemy.copy(hp = (enemy.hp + healAmt).coerceAtMost(enemy.maxHp))
                            emitVfx(VfxKind.HEAL_BURST, ElementType.GRASS, toEnemy = true, intensity = 0.8f)
                            emitPopup("+$healAmt", isOnEnemy = true, colorHex = 0xFF55E88A)
                            supportNote += " 回血+$healAmt"
                        }

                        if (isBlindMiss || isDodge) {
                            audio.playDodge()
                            emitPopup("闪避!", isOnEnemy = false, colorHex = 0xFF45E6C8)
                            appendLog("${enemy.template.name} 亮起第${bRing.slotIndex + 1}魂环施放【${bSkill.name}】，被你鬼影迷踪灵巧闪避！$supportNote")
                        } else {
                            var rawDmg = CombatEngine.calculateBotSkillDamage(
                                enemyAtk = enemy.atk,
                                ring = bRing,
                                skill = bSkill,
                                playerDef = stats.def,
                                enemyCursed = st.curseTurns > 0,
                                isEnraged = enemy.isEnraged
                            )
                            if (soul.id == "titan_ape") {
                                rawDmg = (rawDmg * 0.88f).roundToInt().coerceAtLeast(1)
                            }
                            rawDmg = (rawDmg * takenScale).roundToInt().coerceAtLeast(1)
                            emitVfx(VfxKind.ENEMY_ATTACK, bSkill.element, toEnemy = false, intensity = if (is100k) 1.45f else 1.15f)
                            var remaining = rawDmg
                            var newShield = player.shield
                            if (newShield > 0) {
                                val effHit = (remaining * shieldDecayMult).roundToInt().coerceAtLeast(1)
                                val absorbed = minOf(newShield, effHit)
                                newShield -= absorbed
                                remaining = if (effHit > absorbed) ((effHit - absorbed) / shieldDecayMult).roundToInt() else 0
                                audio.playShieldBlock()
                                if (newShield == 0 && SynergyId.MAGMA_CRUSH in stats.activeSynergies) {
                                    val blast = (absorbed * 0.80f).roundToInt().coerceAtLeast(8)
                                    val (e2, _) = applyDamageToEnemy(enemy, blast)
                                    enemy = e2
                                    emitPopup("熔岩 -$blast", isOnEnemy = true, colorHex = 0xFFFF5729)
                                    appendLog("【熔岩重压】护盾碎裂反震 $blast 烈焰反伤！")
                                }
                            } else {
                                audio.playEnemyHit(is100k || bRing.years >= 10_000)
                            }
                            if (soul.id == "titan_ape") {
                                val reflect = (stats.def * 0.22f).roundToInt().coerceAtLeast(5)
                                enemy = enemy.copy(hp = (enemy.hp - reflect).coerceAtLeast(0))
                                emitPopup("反震 -$reflect", isOnEnemy = true, colorHex = 0xFFFFB74D)
                            }
                            var newHp = (player.hp - remaining).coerceAtLeast(0)
                            if (newHp <= 0 && soul.id == "evil_phoenix" && !player.phoenixRebirthUsed) {
                                newHp = (stats.maxHp * 0.50f).roundToInt()
                                player = player.copy(hp = newHp, shield = newShield, phoenixRebirthUsed = true)
                                audio.playHeal()
                                emitVfx(VfxKind.HEAL_BURST, ElementType.FIRE, toEnemy = false)
                                emitPopup("浴火重生!", isOnEnemy = false, isCrit = true, colorHex = 0xFFFF5729)
                                appendLog("【邪火凤凰 · 浴火重生】抵御了 ${enemy.template.name} 的【${bSkill.name}】并涅槃回复 50% 生命！")
                            } else {
                                player = player.copy(hp = newHp, shield = newShield)
                                emitPopup("-$rawDmg", isOnEnemy = false, isCrit = is100k, colorHex = 0xFFFF3855)
                                appendLog("${enemy.template.name} 第${bRing.slotIndex + 1}魂环闪耀！施放【${bSkill.name}】造成 $rawDmg 伤害！$supportNote")
                            }
                        }
                    }
                    is BotDecision.BasicAttack -> {
                        val nextCds = enemy.ringCooldowns
                            .mapValues { (_, v) -> v - 1 }
                            .filterValues { it > 0 }
                        enemy = enemy.copy(
                            mp = (enemy.mp + decision.mpRegen).coerceAtMost(enemy.maxMp),
                            ringCooldowns = nextCds,
                            lastCastRingIndex = -1
                        )
                        if (isBlindMiss || isDodge) {
                            audio.playDodge()
                            emitPopup("闪避!", isOnEnemy = false, colorHex = 0xFF45E6C8)
                            appendLog("${enemy.template.name} 施展武魂普攻并调息回蓝 +${decision.mpRegen} MP，被你灵巧闪避！")
                        } else {
                            var rawDmg = CombatEngine.calculateEnemyDamage(
                                enemyAtk = enemy.atk,
                                isSpecial = false,
                                playerDef = stats.def,
                                enemyCursed = st.curseTurns > 0,
                                isEnraged = enemy.isEnraged
                            )
                            if (soul.id == "titan_ape") rawDmg = (rawDmg * 0.88f).roundToInt().coerceAtLeast(1)
                            rawDmg = (rawDmg * takenScale).roundToInt().coerceAtLeast(1)
                            emitVfx(VfxKind.ENEMY_ATTACK, enemy.template.element, toEnemy = false, intensity = 0.85f)
                            var remaining = rawDmg
                            var newShield = player.shield
                            if (newShield > 0) {
                                val effHit = (remaining * shieldDecayMult).roundToInt().coerceAtLeast(1)
                                val absorbed = minOf(newShield, effHit)
                                newShield -= absorbed
                                remaining = if (effHit > absorbed) ((effHit - absorbed) / shieldDecayMult).roundToInt() else 0
                                audio.playShieldBlock()
                            } else {
                                audio.playEnemyHit(false)
                            }
                            if (soul.id == "titan_ape") {
                                val reflect = (stats.def * 0.22f).roundToInt().coerceAtLeast(5)
                                enemy = enemy.copy(hp = (enemy.hp - reflect).coerceAtLeast(0))
                                emitPopup("反震 -$reflect", isOnEnemy = true, colorHex = 0xFFFFB74D)
                            }
                            val newHp = (player.hp - remaining).coerceAtLeast(0)
                            player = player.copy(hp = newHp, shield = newShield)
                            emitPopup("-$rawDmg", isOnEnemy = false, colorHex = 0xFFFF3855)
                            appendLog("${enemy.template.name} 武魂平击造成 $rawDmg 伤害，同时凝聚魂力 +${decision.mpRegen} MP！")
                        }
                    }
                }
            } else if (isBlindMiss || isDodge) {
                audio.playDodge()
                emitPopup("闪避!", isOnEnemy = false, colorHex = 0xFF45E6C8)
                appendLog("鬼影迷踪步法展开，毫厘之差避开了 ${enemy.template.name} 的致命扑杀！")
                enemy = enemy.copy(isChargingSpecial = false)
            } else {
                val isSpecial = enemy.isChargingSpecial || (!enemy.template.isBoss && enemy.turnCounter % 3 == 2)
                var rawDmg = CombatEngine.calculateEnemyDamage(
                    enemyAtk = enemy.atk,
                    isSpecial = isSpecial,
                    playerDef = stats.def,
                    enemyCursed = st.curseTurns > 0,
                    isEnraged = enemy.isEnraged,
                    enemyLevel = enemy.level,
                    enemyRingYears = enemy.ringYears,
                    isBoss = enemy.template.isBoss
                )
                if (soul.id == "titan_ape") {
                    rawDmg = (rawDmg * 0.88f).roundToInt().coerceAtLeast(1)
                }
                rawDmg = (rawDmg * takenScale).roundToInt().coerceAtLeast(1)
                emitVfx(VfxKind.ENEMY_ATTACK, enemy.template.element, toEnemy = false, intensity = if (isSpecial) 1.35f else 0.9f)

                var remaining = rawDmg
                var newShield = player.shield
                if (newShield > 0) {
                    val effHit = (remaining * shieldDecayMult).roundToInt().coerceAtLeast(1)
                    val absorbed = minOf(newShield, effHit)
                    newShield -= absorbed
                    remaining = if (effHit > absorbed) ((effHit - absorbed) / shieldDecayMult).roundToInt() else 0
                    audio.playShieldBlock()
                    if (newShield == 0 && SynergyId.MAGMA_CRUSH in stats.activeSynergies) {
                        val blast = (absorbed * 0.80f).roundToInt().coerceAtLeast(8)
                        val (e2, _) = applyDamageToEnemy(enemy, blast)
                        enemy = e2
                        emitPopup("熔岩 -$blast", isOnEnemy = true, colorHex = 0xFFFF5729)
                        appendLog("【熔岩重压】护盾碎裂反震 $blast 烈焰反伤！")
                    }
                } else {
                    audio.playEnemyHit(isSpecial)
                }

                // Titan Ape passive: reflect 22% DEF true damage on hit
                if (soul.id == "titan_ape") {
                    val reflect = (stats.def * 0.22f).roundToInt().coerceAtLeast(5)
                    enemy = enemy.copy(hp = (enemy.hp - reflect).coerceAtLeast(0))
                    emitPopup("反震 -$reflect", isOnEnemy = true, colorHex = 0xFFFFB74D)
                }

                var newHp = (player.hp - remaining).coerceAtLeast(0)
                if (newHp <= 0 && soul.id == "evil_phoenix" && !player.phoenixRebirthUsed) {
                    newHp = (stats.maxHp * 0.50f).roundToInt()
                    player = player.copy(hp = newHp, shield = newShield, phoenixRebirthUsed = true)
                    audio.playHeal()
                    emitVfx(VfxKind.HEAL_BURST, ElementType.FIRE, toEnemy = false)
                    emitPopup("浴火重生!", isOnEnemy = false, isCrit = true, colorHex = 0xFFFF5729)
                    appendLog("【邪火凤凰 · 浴火重生】凤鸣九霄！于绝境烈焰中涅槃回复 50% 生命！")
                } else {
                    player = player.copy(hp = newHp, shield = newShield)
                    emitPopup("-$rawDmg", isOnEnemy = false, colorHex = 0xFFFF3855)
                    val moveName = if (isSpecial) "【${enemy.template.specialSkillName}】" else "猛扑"
                    val dmgRatio = rawDmg.toFloat() / stats.maxHp.coerceAtLeast(1).toFloat()
                    val logMsg = when {
                        dmgRatio < 0.02f -> "${enemy.template.name} 以 $moveName 试探轻擦，仅对你造成 $rawDmg 点伤害。"
                        dmgRatio <= 0.15f -> "${enemy.template.name} 发动 $moveName 击中你，造成 $rawDmg 点伤害！"
                        dmgRatio <= 0.20f -> "${enemy.template.name} 倾力挥出 $moveName 猛击你，造成 $rawDmg 点伤害！"
                        else -> "${enemy.template.name} 爆发 $moveName，重创你 $rawDmg 点生命！"
                    }
                    appendLog(logMsg)
                }
                enemy = enemy.copy(isChargingSpecial = false)
            }
        }

        // Endless Xiangsi DuanChangHong lethal revive protection
        var consumedReviveTalisman = false
        if (player.hp <= 0 && state.endlessRun.active && state.endlessRun.reviveTalismanActive) {
            consumedReviveTalisman = true
            player = player.copy(
                hp = (stats.maxHp * 0.65f).roundToInt().coerceAtLeast(1),
                mp = (player.mp + (stats.maxMp * 0.50f).roundToInt()).coerceAtMost(stats.maxMp)
            )
            audio.playHeal()
            emitVfx(VfxKind.HEAL_BURST, ElementType.GRASS, toEnemy = false)
            emitPopup("相思断肠红护命!", isOnEnemy = false, isCrit = true, colorHex = 0xFFFF7590)
            appendLog("【仙品护主 · 相思断肠红】花魂破碎替死！令你回春至 65% 气血！")
        }

        // Mutual-KO safety: check enemy death first (including reflect/shield-blast kills) before predicting next intent
        if (enemy.hp <= 0) {
            handleCombatVictory(player.copy(hp = player.hp.coerceAtLeast(1)), enemy)
            return
        }

        if (player.hp <= 0) {
            handleDefeat(player)
            return
        }

        // Endless Ally Support: Xiaobai sea-beast assist strike
        if (state.endlessRun.active && state.endlessRun.xiaobaiAssistFloors > 0) {
            val assistRaw = (stats.atk * 0.45f).roundToInt().coerceAtLeast(20)
            val (eAssist, assistDealt) = applyDamageToEnemy(enemy, assistRaw)
            enemy = eAssist
            emitPopup("小白助战 -$assistDealt", isOnEnemy = true, colorHex = 0xFF6BE8FF)
            appendLog("【深渊协战 · 魔魂大白鲨】小白浪涛助阵冲撞，轰出 $assistDealt 水属性伤害！")
            if (enemy.hp <= 0) {
                handleCombatVictory(player, enemy)
                return
            }
        }

        st = st.copy(
            curseTurns = (st.curseTurns - 1).coerceAtLeast(0),
            blindTurns = (st.blindTurns - 1).coerceAtLeast(0),
            armorShredTurns = (st.armorShredTurns - 1).coerceAtLeast(0)
        )
        val nextTurn = enemy.turnCounter + 1
        val nextBotMp = if (enemy.isSpiritMaster) {
            (enemy.mp + (enemy.maxMp * 0.04f).roundToInt().coerceAtLeast(4)).coerceAtMost(enemy.maxMp)
        } else enemy.mp
        val willCharge = !enemy.isSpiritMaster && enemy.template.isBoss && (nextTurn % 3 == 2)
        val updatedForIntent = enemy.copy(status = st, turnCounter = nextTurn, mp = nextBotMp, isChargingSpecial = willCharge)
        val nextIntent = if (enemy.isSpiritMaster) {
            SpiritMasterBotAi.predictNextIntent(updatedForIntent, player.shield)
        } else {
            when {
                willCharge -> "⚠ 蓄力预警：下回合释放【${enemy.template.specialSkillName}】（控场可打断！）"
                !enemy.template.isBoss && nextTurn % 3 == 2 -> "高危杀招：${enemy.template.specialSkillName}"
                else -> "伺机扑杀"
            }
        }
        enemy = updatedForIntent.copy(intentText = nextIntent)

        // End-of-turn natural MP regen (1.5% maxMp + Soul Guide flat MP regen) + Blue Silver Grass passive + Endless Biji & Divine Domain passives
        val baseMpRegen = CombatEngine.naturalTurnMpRegen(stats.maxMp, stats.turnMpRegenBonus)
        val grassHpRegen = if (soul.id == "blue_silver_grass") (stats.maxHp * 0.035f).roundToInt() else 0
        val grassMpRegen = if (soul.id == "blue_silver_grass") (stats.maxMp * 0.025f).roundToInt() else 0
        val bijiHeal = if (state.endlessRun.active && state.endlessRun.bijiRegenFloors > 0) (stats.maxHp * 0.08f).roundToInt() else 0
        val domainHpHeal = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.LIFE_GOD) {
            (stats.maxHp * 0.10f).roundToInt()
        } else 0
        val domainMpHeal = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.SEA_GOD) {
            (stats.maxMp * 0.10f).roundToInt()
        } else 0
        val domainShieldGain = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.ANGEL_GOD) {
            (stats.maxHp * 0.10f).roundToInt()
        } else 0

        val shieldCap = (stats.maxHp * 0.65f).roundToInt()
        val nextHp = (player.hp + grassHpRegen + bijiHeal + domainHpHeal).coerceAtMost(stats.maxHp)
        val nextMp = (player.mp + baseMpRegen + grassMpRegen + domainMpHeal).coerceAtMost(stats.maxMp)
        val nextShield = if (domainShieldGain > 0) (player.shield + domainShieldGain).coerceAtMost(shieldCap) else player.shield

        val curGod = player.godhood
        val nextGodhood = if (curGod.unlocked) {
            val nextDomainTurns = (curGod.domainTurnsLeft - 1).coerceAtLeast(0)
            curGod.copy(
                divinePower = EndlessAndGodhoodEngine.gainDivinePower(curGod.divinePower, 8),
                positionSwapCooldown = (curGod.positionSwapCooldown - 1).coerceAtLeast(0),
                divineSkillCooldown = (curGod.divineSkillCooldown - 1).coerceAtLeast(0),
                domainTurnsLeft = nextDomainTurns,
                activeDomainPosition = if (nextDomainTurns > 0) curGod.activeDomainPosition else null
            )
        } else curGod

        val nextShatter = (_uiState.value.shatterBuffTurns - 1).coerceAtLeast(0)
        val nextSigCd = (_uiState.value.signatureArtCooldown - 1).coerceAtLeast(0)
        val nextEva = (_uiState.value.evasionBoostTurns - 1).coerceAtLeast(0)
        val nextRingCds = _uiState.value.ringSkillCooldowns
            .mapValues { (k, v) -> if (k == justSetRingCdKey) v else v - 1 }
            .filterValues { it > 0 }
        audio.setCombatTension(enraged = enemy.isEnraged, lowHp = nextHp < (stats.maxHp * 0.30f))
        _uiState.update {
            it.copy(
                player = player.copy(hp = nextHp, mp = nextMp, shield = nextShield, godhood = nextGodhood),
                combatEnemy = enemy,
                endlessRun = if (consumedReviveTalisman) it.endlessRun.copy(reviveTalismanActive = false) else it.endlessRun,
                shatterBuffTurns = nextShatter,
                signatureArtCooldown = nextSigCd,
                ringSkillCooldowns = nextRingCds,
                evasionBoostTurns = nextEva,
                isPlayerTurn = true
            )
        }
    }

    private fun handleCombatVictory(player0: PlayerState, enemy: CombatEnemy) {
        cancelEnemyTurnJob()
        audio.setCombatTension(false, false)
        if (enemy.isEndlessFloor && _uiState.value.endlessRun.active) {
            handleEndlessCombatVictory(player0, enemy)
            return
        }
        var p = player0.copy(shield = 0)
        val state = _uiState.value
        val talents = state.talents
        val maxStageIdx = GameData.dungeonStages.lastIndex
        val fortuneMult = 1f + talents.fortuneHunterLv * 0.08f
        val yearsBonusMult = 1f + talents.fortuneHunterLv * 0.06f
        val bonusGold = state.pendingCombatBonusGold

        // Calibrated gold economy matching Craftsman forging & +1..+15 enhancement curves
        val stageIdx = p.currentStageIndex
        val baseGoldGain = when {
            state.isGodTrialCombat -> 680 + p.godTrialStage * 115
            enemy.template.isBoss -> 230 + stageIdx * 145
            enemy.template.isElite -> 125 + stageIdx * 82
            else -> 68 + stageIdx * 46
        }
        val goldGain = (baseGoldGain * p.difficulty.goldMult).roundToInt()
        val totalGoldAwarded = goldGain + bonusGold

        val expGain = when {
            enemy.template.isBoss -> 380 + p.currentStageIndex * 540
            enemy.template.isElite -> 250 + p.currentStageIndex * 380
            else -> 155 + p.currentStageIndex * 255
        }
        val innateExpMult = 1f + (p.innatePower - 7).coerceAtLeast(0) * 0.14f
        var totalExp = (expGain * innateExpMult * p.difficulty.expMult * fortuneMult).roundToInt()

        p = p.copy(
            gold = p.gold + totalGoldAwarded,
            elitesSlain = p.elitesSlain + if (enemy.template.isElite) 1 else 0,
            bossesSlain = p.bossesSlain + if (enemy.template.isBoss) 1 else 0
        )

        if (enemy.template.isElite || enemy.template.isBoss) {
            p.externalBone?.let { eb ->
                p = p.copy(externalBone = eb.copy(years = (eb.years + 500).coerceAtMost(200_000)))
            }
        }

        // Apply base EXP first so hitting a 10-level bottleneck during this kill immediately unlocks ring drop!
        p = applyExpWithLevelLock(p, totalExp, talents)

        // God Trial Victory progression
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
                p = EndlessAndGodhoodEngine.activateGodhoodForPlayer(
                    p.copy(level = 100, ascendedGodKing = true),
                    newTalents
                )
                audio.playGodAscension()
                storage.clearActiveRun()
                storage.saveAll(null, newTalents)
                _uiState.update {
                    it.copy(
                        player = p,
                        talents = newTalents,
                        hasSavedRun = false,
                        combatEnemy = null,
                        ringSkillCooldowns = emptyMap(),
                        pendingCombatBonusGold = 0,
                        screen = GameScreen.VICTORY_GOD_KING,
                        lastBannerNotice = "九考功成！你在【${p.difficulty.displayName}】下击败旧神晋升【至高神王】，结算 $earnedDivinity 轮回神格点！"
                    )
                }
                return
            } else {
                audio.playVictory()
                if (p.canUnlockNextRingSlot) {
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
                            ringSkillCooldowns = emptyMap(),
                            pendingCombatBonusGold = 0,
                            pendingRingDrop = drop,
                            lastAbsorbMessage = null,
                            screen = GameScreen.RING_ABSORB,
                            lastBannerNotice = "斩破神考守卫！已通过${p.godTrialPath?.displayName}第${nextTrialStage}考！"
                        )
                    }
                } else {
                    val bonusHeritage = (enemy.ringYears * 0.10f * fortuneMult).roundToInt()
                    p = upgradeActiveRingsYears(p, flatYears = 2_500)
                        .copy(heritageYears = p.heritageYears + bonusHeritage)
                    storage.saveAll(p, talents)
                    _uiState.update {
                        it.copy(
                            player = p,
                            combatEnemy = null,
                            ringSkillCooldowns = emptyMap(),
                            pendingCombatBonusGold = 0,
                            screen = GameScreen.GOD_TRIAL_SELECT,
                            lastBannerNotice = "通过${p.godTrialPath?.displayName}第${nextTrialStage}考！神赐威压令全魂环 +2,500 年并获 +$bonusHeritage 底蕴！"
                        )
                    }
                }
                return
            }
        }

        audio.playVictory()

        val storyRivalId = enemy.template.storyRivalId
        val isFirstStoryClear = storyRivalId != null && storyRivalId !in p.defeatedStoryRivals
        val isRepeatStorySpar = storyRivalId != null && !isFirstStoryClear

        var boneDrop: SpiritBone? = null
        val eliteBoneChance = (0.45f + talents.fortuneHunterLv * 0.05f).coerceAtMost(0.85f)
        if (!isRepeatStorySpar && (enemy.template.isBoss || (enemy.template.isElite && Random.nextFloat() < eliteBoneChance))) {
            boneDrop = GameData.generateSpiritBone(
                stageIndex = p.currentStageIndex,
                preferredElement = enemy.template.element,
                yearsBonusMult = yearsBonusMult
            )
            val existing = p.bones[boneDrop.slot]
            if (existing == null || CraftsmanAndGearEngine.bonePowerScore(boneDrop) > CraftsmanAndGearEngine.bonePowerScore(existing)) {
                p = p.copy(bones = p.bones + (boneDrop.slot to boneDrop))
            } else {
                p = p.copy(heritageYears = p.heritageYears + (boneDrop.years * 0.07f * fortuneMult).roundToInt())
                boneDrop = null
            }
        }

        // Soul Guide (魂导器) loot drop from Bosses, Elites, and occasional Normal beasts
        var guideDropNote = ""
        val guideDropChance = when {
            enemy.template.isBoss -> 0.85f
            enemy.template.isElite -> (0.42f + talents.fortuneHunterLv * 0.04f).coerceAtMost(0.75f)
            else -> 0.14f
        }
        if (Random.nextFloat() < guideDropChance) {
            val missingSlots = SoulGuideSlot.entries.filter { it !in p.soulGuides }
            val preferredSlot = if (missingSlots.isNotEmpty() && Random.nextFloat() < 0.72f) missingSlots.random() else null
            val droppedGuide = CraftsmanAndGearEngine.generateSoulGuide(
                stageIndex = p.currentStageIndex,
                slotOverride = preferredSlot
            )
            val existingGuide = p.soulGuides[droppedGuide.slot]
            if (existingGuide == null || CraftsmanAndGearEngine.soulGuidePowerScore(droppedGuide) > CraftsmanAndGearEngine.soulGuidePowerScore(existingGuide)) {
                p = p.copy(soulGuides = p.soulGuides + (droppedGuide.slot to droppedGuide))
                guideDropNote = " 缴获【${droppedGuide.quality.displayName}·${droppedGuide.name}】并自动穿戴！"
            } else {
                val salvageGold = (45 + droppedGuide.grade * 24)
                p = p.copy(gold = p.gold + salvageGold)
                guideDropNote = " 拆解多余魂导器【${droppedGuide.name}】得 +$salvageGold 金魂币！"
            }
        }

        // Strict Douluo Canon: ONLY spirit beasts drop absorbable spirit rings when the active martial soul has an empty 10-level slot!
        val shouldDropRing = p.canUnlockNextRingSlot && !enemy.isSpiritMaster
        var extraRefineNote = ""
        if (storyRivalId != null && storyRivalId !in p.defeatedStoryRivals) {
            val rivalBonusGold = 160 + p.currentStageIndex * 55
            val rivalHeritage = 480 + p.currentStageIndex * 240
            p = p.copy(
                gold = p.gold + rivalBonusGold,
                heritageYears = p.heritageYears + rivalHeritage,
                defeatedStoryRivals = p.defeatedStoryRivals + storyRivalId
            )
            extraRefineNote = " 【剧情首胜】额外获赠 +$rivalBonusGold 金魂币与 +${rivalHeritage}年魂环底蕴！"
        } else if (isRepeatStorySpar) {
            // Prevent infinite gold/heritage farming from repeat Hub Arena sparring while rewarding practice
            p = p.copy(gold = (p.gold - totalGoldAwarded).coerceAtLeast(0))
            extraRefineNote = " （演武复战切磋：精进实战心得，不再重复发放首胜赏金）"
        } else if (!shouldDropRing) {
            val bonusExp = (totalExp * 0.25f).roundToInt().coerceAtLeast(15)
            val heritageGain = (enemy.ringYears * 0.08f * fortuneMult).roundToInt().coerceAtLeast(20)
            totalExp += bonusExp
            p = applyExpWithLevelLock(p.copy(heritageYears = p.heritageYears + heritageGain), bonusExp, talents)
            extraRefineNote = if (enemy.isSpiritMaster) {
                " 与强敌交锋印证武魂，悟得 +$bonusExp 经验与 +${CraftsmanAndGearEngine.formatYearsChinese(heritageGain)}底蕴！"
            } else {
                " 魂环精魄已炼化为 +$bonusExp 修炼经验与 +${CraftsmanAndGearEngine.formatYearsChinese(heritageGain)}魂环底蕴！"
            }
        }

        var nextNodes = state.dungeonNodes
        var nextNodeId = state.currentNodeId
        val verb = if (enemy.isSpiritMaster) "击败魂师" else "斩杀"
        var stageNotice = "${verb}【${enemy.template.name}】！" +
            (if (!isRepeatStorySpar) "收获 +$totalGoldAwarded 金魂币" + (if (bonusGold > 0) "（含悬赏+$bonusGold）" else "") + "、" else "演武胜利！") +
            "+$totalExp 经验" +
            (if (boneDrop != null) "，并熔炼【${boneDrop.name}】！" else "。") +
            guideDropNote +
            extraRefineNote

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

        if (shouldDropRing || (p.canUnlockNextRingSlot && !enemy.isSpiritMaster)) {
            val drop = CombatEngine.createRingDropFromEnemy(
                enemy = enemy,
                slotHint = p.activeRings.size.coerceAtMost(8),
                ownedSkillBaseNames = p.ownedSkillBaseNames
            )
            scheduleDelayedRingCondenseSound(RingTier.fromYears(drop.years))
            _uiState.update {
                it.copy(
                    player = p,
                    dungeonNodes = nextNodes,
                    currentNodeId = nextNodeId,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    pendingCombatBonusGold = 0,
                    pendingRingDrop = drop,
                    pendingBoneDrop = boneDrop,
                    lastAbsorbMessage = null,
                    lastBannerNotice = stageNotice,
                    screen = GameScreen.RING_ABSORB
                )
            }
        } else {
            val nextScreen = if (p.currentStageIndex >= maxStageIdx && p.bossesSlain >= (maxStageIdx + 1) && p.godTrialPath == null) {
                GameScreen.GOD_TRIAL_SELECT
            } else GameScreen.DUNGEON_HUB
            _uiState.update {
                it.copy(
                    player = p,
                    dungeonNodes = nextNodes,
                    currentNodeId = nextNodeId,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    pendingCombatBonusGold = 0,
                    pendingBoneDrop = boneDrop,
                    lastBannerNotice = stageNotice,
                    screen = nextScreen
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
                maxHp = p.maxHp + 20 + p.level / 2,
                maxMp = p.maxMp + 5 + (p.level / 20) * 2,
                baseAtk = p.baseAtk + 3 + p.level / 10,
                baseDef = p.baseDef + 2 + p.level / 16,
                baseSpd = p.baseSpd + if (p.level % 4 == 0) 1 else 0
            )
            val derived = CombatEngine.computeDerivedStats(p, talents)
            p = p.copy(
                hp = (p.hp + (derived.maxHp * 0.35f).roundToInt()).coerceAtMost(derived.maxHp),
                mp = (p.mp + (derived.maxMp * 0.35f).roundToInt()).coerceAtMost(derived.maxMp)
            )
        }
        return p
    }

    /**
     * Strict Douluo Canon ring absorption (Option A: permanent binding, no overwriting old rings):
     * - Strictly requires [PlayerState.canUnlockNextRingSlot] (1 new slot every 10 levels).
     * - Awards realm breakthrough MP capacity bonus and releases pooled bottleneck EXP.
     */
    fun absorbPendingRing(targetSlotIndex: Int = -1) {
        val state = _uiState.value
        if (state.screen != GameScreen.RING_ABSORB) return
        val drop = state.pendingRingDrop ?: return
        var p = state.player
        if (!p.canUnlockNextRingSlot) {
            discardPendingRing()
            return
        }
        val wasLevelLocked = p.isLevelLocked
        val currentList = p.activeRings.toMutableList()
        val slotIdx = currentList.size.coerceIn(0, 8)
        if (slotIdx >= p.maxUnlockedRingSlots) {
            discardPendingRing()
            return
        }

        val rate = CombatEngine.calculateAbsorptionSuccessRate(p, drop.years, slotIdx, drop.isSacrifice)
        val roll = Random.nextInt(1, 101)
        val succeeded = roll <= rate

        if (succeeded) {
            val absorbedTier = RingTier.fromYears(drop.years)
            audio.playRingAbsorbSuccess(absorbedTier)
            val newRing = SpiritRing(
                id = "ring_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
                slotIndex = slotIdx,
                years = drop.years,
                element = drop.element,
                secondaryElement = drop.secondaryElement,
                sourceBeast = drop.sourceBeast,
                skill = drop.skill,
                bonusSkill = drop.bonusSkill
            )
            currentList.add(newRing)

            // Calibrated realm breakthrough MP pool leap
            val breakthroughMpBonus = when (slotIdx) {
                0 -> 20
                1 -> 30
                2 -> 45
                3 -> 60
                4 -> 80
                5 -> 105
                6 -> 135
                7 -> 170
                else -> 220
            }
            p = if (p.usingTwinSoul && p.twinSoulId != null) {
                p.copy(twinRings = currentList, maxMp = p.maxMp + breakthroughMpBonus)
            } else {
                p.copy(rings = currentList, maxMp = p.maxMp + breakthroughMpBonus)
            }

            if (wasLevelLocked && !p.isLevelLocked) {
                if (p.exp >= p.expToNextLevel) {
                    p = applyExpWithLevelLock(p, 0, state.talents)
                } else {
                    p = applyExpWithLevelLock(p, p.expToNextLevel, state.talents)
                }
            }

            val derived = CombatEngine.computeDerivedStats(p, state.talents)
            p = p.copy(hp = derived.maxHp, mp = derived.maxMp)
            storage.saveAll(p, state.talents)

            val realmNote = if (wasLevelLocked && !p.isLevelLocked) " 破境晋升【${p.realmTitle} Lv.${p.level}】！" else ""
            val msg = "第${slotIdx + 1}魂环炼化成功！【${newRing.tier.displayName} · ${CraftsmanAndGearEngine.formatYearsChinese(newRing.years)}】魂技【${newRing.skill.name}】觉醒，魂力上限+$breakthroughMpBonus！$realmNote"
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
                    lastBannerNotice = "越级吸收反噬！(掷点 $roll > 成功率 $rate%) 魂环轰然崩散，生命上限暂时折损 $pctShow%（营地/灵泉疗伤可愈）。",
                    screen = GameScreen.DUNGEON_HUB
                )
            }
        }
    }

    fun discardPendingRing() {
        val state = _uiState.value
        val drop = state.pendingRingDrop ?: return
        audio.playUiTap()
        val heritageGain = (drop.years * 0.08f).roundToInt().coerceAtLeast(20)
        val p = state.player.copy(heritageYears = state.player.heritageYears + heritageGain)
        storage.saveAll(p, state.talents)
        _uiState.update {
            it.copy(
                player = p,
                pendingRingDrop = null,
                lastBannerNotice = "审时度势放弃吸收，炼化残余魂息获得 +${CraftsmanAndGearEngine.formatYearsChinese(heritageGain)}底蕴（可在魂环殿温养魂环）。",
                screen = GameScreen.DUNGEON_HUB
            )
        }
    }

    /** Spend accumulated heritageYears in Ring Hall to nurture an equipped ring's age! */
    fun nurtureRingWithHeritage(ringIndex: Int) {
        val state = _uiState.value
        val p0 = state.player
        val list = p0.activeRings.toMutableList()
        if (ringIndex !in list.indices) return
        val target = list[ringIndex]
        val cost = (target.years * 0.25f).roundToInt().coerceIn(200, 15_000)
        if (p0.heritageYears < cost) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "魂环底蕴不足！温养第${ringIndex + 1}环需 ${CraftsmanAndGearEngine.formatYearsChinese(cost)}底蕴（当前 ${CraftsmanAndGearEngine.formatYearsChinese(p0.heritageYears)}）。") }
            return
        }
        val gain = (cost * 0.55f).roundToInt().coerceIn(80, 4_500)
        val newYears = (target.years + gain).coerceAtMost(1_500_000)
        val newBonusSkill = if (newYears >= 100_000 && target.bonusSkill == null) {
            GameData.generateSkillForElement(
                element = target.secondaryElement ?: target.element,
                years = newYears,
                slotIndex = target.slotIndex,
                isBonus = true,
                excludeBaseNames = p0.ownedSkillBaseNames,
                avoidEffectType = target.skill.effectType
            )
        } else target.bonusSkill
        list[ringIndex] = target.copy(years = newYears, bonusSkill = newBonusSkill)
        val updated = (if (p0.usingTwinSoul && p0.twinSoulId != null) p0.copy(twinRings = list) else p0.copy(rings = list))
            .copy(heritageYears = p0.heritageYears - cost)
        audio.playRingForge()
        storage.saveAll(updated, state.talents)
        val bonusNote = if (target.bonusSkill == null && newBonusSkill != null) " 突破十万年门槛，觉醒双魂技【${newBonusSkill.name}】！" else ""
        _uiState.update {
            it.copy(
                player = updated,
                lastBannerNotice = "消耗 ${CraftsmanAndGearEngine.formatYearsChinese(cost)}底蕴温养第${ringIndex + 1}环，年限提升至 ${CraftsmanAndGearEngine.formatYearsChinese(newYears)}（${RingTier.fromYears(newYears).displayName}）！$bonusNote"
            )
        }
    }

    /** Craftsman: Enhance an equipped Spirit Bone (+0 -> +15) using Gold with Blessing pity (no destruction/downgrade). */
    fun enhanceSpiritBone(slot: BoneSlot) {
        val state = _uiState.value
        val p0 = state.player
        val bone = p0.bones[slot] ?: return
        if (bone.enhanceLevel >= CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "【${bone.name}】已强化至满级 +${CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL}！") }
            return
        }
        val cost = CraftsmanAndGearEngine.boneEnhanceCost(bone)
        if (p0.gold < cost) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "金魂币不足！强化【${bone.name}】需要 $cost 金魂币（当前 ${p0.gold}）。") }
            return
        }
        val outcome = CraftsmanAndGearEngine.attemptEnhance(bone.enhanceLevel, bone.blessing, cost)
        val updatedBone = bone.copy(enhanceLevel = outcome.newLevel, blessing = outcome.newBlessing)
        val oldDerived = CombatEngine.computeDerivedStats(p0, state.talents)
        val rawPlayer = p0.copy(
            gold = p0.gold - cost,
            bones = p0.bones + (slot to updatedBone)
        )
        val newDerived = CombatEngine.computeDerivedStats(rawPlayer, state.talents)
        val hpGain = (newDerived.maxHp - oldDerived.maxHp).coerceAtLeast(0)
        val nextPlayer = rawPlayer.copy(hp = (rawPlayer.hp + hpGain).coerceAtMost(newDerived.maxHp))
        if (outcome.succeeded) {
            audio.playRingForge()
        } else {
            audio.playFail()
        }
        storage.saveAll(nextPlayer, state.talents)
        val notice = if (outcome.succeeded) {
            val pityTag = if (outcome.guaranteedByPity) "（祝福保底触发！）" else ""
            "✦ 锻造成功$pityTag【${updatedBone.name}】强化至 +${updatedBone.enhanceLevel}（消耗 $cost 金魂币）！"
        } else {
            "锻造未成，魂骨无损未降级！【${updatedBone.name}】工匠祝福值提升至 ${updatedBone.blessing}%（满100%必成）。"
        }
        _uiState.update { it.copy(player = nextPlayer, lastBannerNotice = notice) }
    }

    /** Craftsman: Enhance an equipped Soul Guide (+0 -> +15) using Gold with Blessing pity (no destruction/downgrade). */
    fun enhanceSoulGuide(slot: SoulGuideSlot) {
        val state = _uiState.value
        val p0 = state.player
        val guide = p0.soulGuides[slot] ?: return
        if (guide.enhanceLevel >= CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "【${guide.name}】已强化至满级 +${CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL}！") }
            return
        }
        val cost = CraftsmanAndGearEngine.soulGuideEnhanceCost(guide)
        if (p0.gold < cost) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "金魂币不足！强化【${guide.name}】需要 $cost 金魂币（当前 ${p0.gold}）。") }
            return
        }
        val outcome = CraftsmanAndGearEngine.attemptEnhance(guide.enhanceLevel, guide.blessing, cost)
        val updatedGuide = guide.copy(enhanceLevel = outcome.newLevel, blessing = outcome.newBlessing)
        val oldDerived = CombatEngine.computeDerivedStats(p0, state.talents)
        val rawPlayer = p0.copy(
            gold = p0.gold - cost,
            soulGuides = p0.soulGuides + (slot to updatedGuide)
        )
        val newDerived = CombatEngine.computeDerivedStats(rawPlayer, state.talents)
        val hpGain = (newDerived.maxHp - oldDerived.maxHp).coerceAtLeast(0)
        val nextPlayer = rawPlayer.copy(hp = (rawPlayer.hp + hpGain).coerceAtMost(newDerived.maxHp))
        if (outcome.succeeded) {
            audio.playRingForge()
        } else {
            audio.playFail()
        }
        storage.saveAll(nextPlayer, state.talents)
        val notice = if (outcome.succeeded) {
            val pityTag = if (outcome.guaranteedByPity) "（祝福保底触发！）" else ""
            "✦ 淬炼成功$pityTag【${updatedGuide.name}】强化至 +${updatedGuide.enhanceLevel}（消耗 $cost 金魂币）！"
        } else {
            "淬炼未成，魂导器无损未降级！【${updatedGuide.name}】工匠祝福值提升至 ${updatedGuide.blessing}%（满100%必成）。"
        }
        _uiState.update { it.copy(player = nextPlayer, lastBannerNotice = notice) }
    }

    /** Craftsman: Forge a new Soul Guide with public probabilities and Epic (5) / Legendary (10) pity guarantees. */
    fun forgeSoulGuide(slotOverride: SoulGuideSlot? = null) {
        val state = _uiState.value
        val p0 = state.player
        val cost = CraftsmanAndGearEngine.forgeGoldCost(p0.currentStageIndex)
        if (p0.gold < cost) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "金魂币不足！锻造魂导器需要 $cost 金魂币（当前 ${p0.gold}）。") }
            return
        }
        val (quality, nextPities) = CraftsmanAndGearEngine.rollForgeQuality(p0.craftForgePity, p0.craftLegendaryPity)
        val forged = CraftsmanAndGearEngine.generateSoulGuide(
            stageIndex = p0.currentStageIndex,
            slotOverride = slotOverride,
            qualityOverride = quality
        )
        val existing = p0.soulGuides[forged.slot]
        val equippedNew = existing == null || CraftsmanAndGearEngine.soulGuidePowerScore(forged) >= CraftsmanAndGearEngine.soulGuidePowerScore(existing)
        val refundGold = if (equippedNew) 0 else (cost * 0.45f).roundToInt()
        val oldDerived = CombatEngine.computeDerivedStats(p0, state.talents)
        val rawPlayer = p0.copy(
            gold = p0.gold - cost + refundGold,
            soulGuides = if (equippedNew) p0.soulGuides + (forged.slot to forged) else p0.soulGuides,
            craftForgePity = nextPities.first,
            craftLegendaryPity = nextPities.second
        )
        val newDerived = CombatEngine.computeDerivedStats(rawPlayer, state.talents)
        val hpGain = (newDerived.maxHp - oldDerived.maxHp).coerceAtLeast(0)
        val nextPlayer = rawPlayer.copy(hp = (rawPlayer.hp + hpGain).coerceAtMost(newDerived.maxHp))
        if (quality == SoulGuideQuality.LEGENDARY || quality == SoulGuideQuality.EPIC) {
            audio.playLevelUp()
        } else {
            audio.playRingForge()
        }
        storage.saveAll(nextPlayer, state.talents)
        val notice = if (equippedNew) {
            "✦ 打造出【${forged.quality.displayName}·${forged.name}】(${forged.slot.displayName})，已自动穿戴！"
        } else {
            "打造出【${forged.quality.displayName}·${forged.name}】，因战力低于当前装备已拆解返还 +$refundGold 金魂币。"
        }
        _uiState.update { it.copy(player = nextPlayer, lastBannerNotice = notice) }
    }

    /** Instant local quick-save with explicit confirmation feedback (distinct from JSON save code dialog). */
    fun quickSave() {
        val s = _uiState.value
        val playerToSave = if (s.hasSavedRun || s.screen != GameScreen.TITLE) s.player else null
        storage.saveAll(playerToSave, s.talents)
        audio.playCoinBuy()
        val msg = if (playerToSave != null) {
            "✓ 快速存档成功！已保存【Lv.${playerToSave.level} ${playerToSave.realmTitle} · ${playerToSave.gold}金】至本地。"
        } else {
            "✓ 快速存档成功！已保存当前轮回神格天赋至本地。"
        }
        _uiState.update { it.copy(hasSavedRun = playerToSave != null || it.hasSavedRun, lastBannerNotice = msg) }
    }

    fun chooseEventOption(optionId: String) {
        val state = _uiState.value
        if (state.screen != GameScreen.EVENT || state.eventOutcomeText != null) return
        val evt = state.activeEvent ?: return
        var p = state.player
        if (optionId.startsWith("endless_") && state.endlessRun.active) {
            val res = EndlessEventsCatalog.resolveEndlessOption(optionId, p, state.endlessRun, state.talents) ?: return
            when (res.soundType) {
                "NEGATIVE" -> audio.playNegativeEvent()
                "FAIL" -> audio.playFail()
                "HEAL" -> audio.playHeal()
                "COIN" -> audio.playCoinBuy()
                "FORGE" -> audio.playRingForge()
                else -> audio.playLevelUp()
            }
            if (res.triggerCombatEnemy != null) {
                storage.saveEndlessRun(res.player, res.endless)
                launchEndlessCombat(res.player, res.endless, res.triggerCombatEnemy, bonusGold = res.triggerBonusGold)
                return
            }
            if (res.openBlessingPicker) {
                val picks = EndlessAndGodhoodEngine.rollBlessingChoices(res.endless.blessings)
                val updatedE = res.endless.copy(pendingBlessingChoices = picks)
                storage.saveEndlessRun(res.player, updatedE)
                _uiState.update {
                    it.copy(
                        player = res.player,
                        endlessRun = updatedE,
                        activeEvent = null,
                        eventOutcomeText = null,
                        screen = GameScreen.ENDLESS_BLESSING
                    )
                }
                return
            }
            storage.saveEndlessRun(res.player, res.endless)
            _uiState.update {
                it.copy(
                    player = res.player,
                    endlessRun = res.endless,
                    eventOutcomeText = res.outcomeText,
                    eventOutcomeIsNegative = res.isNegative
                )
            }
            return
        }
        val stats = CombatEngine.computeDerivedStats(p, state.talents, endless = if (state.endlessRun.active) state.endlessRun else null)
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

        fun equipBoneIfStronger(bone: SpiritBone): String {
            val existing = p.bones[bone.slot]
            return if (existing == null || CraftsmanAndGearEngine.bonePowerScore(bone) > CraftsmanAndGearEngine.bonePowerScore(existing)) {
                p = p.copy(bones = p.bones + (bone.slot to bone))
                "成功融合【${bone.name}】(${CraftsmanAndGearEngine.formatYearsChinese(bone.years)})"
            } else {
                val hGain = (bone.years * 0.08f).roundToInt().coerceAtLeast(80)
                p = p.copy(heritageYears = p.heritageYears + hGain)
                "已有更强同部位魂骨，已将其炼化为 +${CraftsmanAndGearEngine.formatYearsChinese(hGain)}底蕴"
            }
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
                    template = GameData.eventEnemyBanditRogue(p.currentStageIndex, "林道截杀 · 魂师劫匪"),
                    playerLevel = p.level,
                    stageIndex = p.currentStageIndex,
                    difficulty = p.difficulty
                )
                val bounty = 70 + p.currentStageIndex * 28
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = banditEnemy, audioMode = "AMBUSH", bonusGold = bounty)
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
                        val yearsBonusMult = 1f + state.talents.fortuneHunterLv * 0.06f
                        val bone = GameData.generateSpiritBone(p.currentStageIndex, yearsBonusMult = yearsBonusMult)
                        val equipMsg = equipBoneIfStronger(bone)
                        outcome = "石匣开启宝光冲天！$equipMsg！"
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
                val hpLoss = damagePlayerPct(0.12f)
                if (p.activeRings.isEmpty()) {
                    val hGain = 220 + p.currentStageIndex * 110
                    p = p.copy(heritageYears = p.heritageYears + hGain)
                    outcome = "探手引流承受反冲（-$hpLoss HP）！尚无魂环，转为积蓄 +$hGain 年魂环底蕴！"
                } else {
                    p = upgradeActiveRingsYears(p, boostPct = 0.05f, maxGainPerRing = 1_500, lowestOnly = true)
                    outcome = "探手引流承受反冲（-$hpLoss HP）！最低年限单环获得精纯温养 +5%（上限+1,500年）！"
                }
                soundType = "FORGE"
            }
            "altar_pray" -> {
                p = p.copy(baseAtk = p.baseAtk + 8, baseDef = p.baseDef + 5)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(
                    hp = (p.hp + (d.maxHp * 0.20f).roundToInt()).coerceAtMost(d.maxHp),
                    mp = (p.mp + (d.maxMp * 0.20f).roundToInt()).coerceAtMost(d.maxMp)
                )
                outcome = "汲取祭坛外围古战意精魄！永久攻击+8、防御+5，并回复 20% 生命与魂力。"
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
                    val yearsBonusMult = 1f + state.talents.fortuneHunterLv * 0.06f
                    val bone = GameData.generateSpiritBone(p.currentStageIndex, yearsBonusMult = yearsBonusMult)
                    p = p.copy(gold = p.gold + 160)
                    val equipMsg = equipBoneIfStronger(bone)
                    outcome = "险中求富贵！你疾掠夺得前辈遗骨（$equipMsg）与 160 金魂币，在巨石合拢前飞身跃出！"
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
                    heritageYears = p.heritageYears + 1_800,
                    absorbLimitBonusPct = p.absorbLimitBonusPct + 0.10f
                )
                outcome = "双手被星焰灼伤（-$hpLoss HP），但成功掘出炽热星髓！底蕴 +1,800 年、安全吸收上限 +10%！"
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
                p = p.copy(maxHp = (p.maxHp * 1.10f).roundToInt(), baseDef = p.baseDef + 8)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = (p.hp + (d.maxHp * 0.25f).roundToInt()).coerceAtMost(d.maxHp))
                outcome = "借神匠地火幽焰淬炼体魄！生命上限永久+10%、防御+8，并回复 25% 生命！"
                soundType = "FORGE"
            }
            "furnace_blade" -> {
                p = p.copy(baseAtk = p.baseAtk + 10, baseCrit = (p.baseCrit + 0.02f).coerceAtMost(0.65f))
                outcome = "武魂经百锻地火洗炼锋芒大盛，永久攻击 +10、暴击率 +2%！"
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
                p = p.copy(heritageYears = p.heritageYears + 2_600, baseCrit = (p.baseCrit + 0.06f).coerceAtMost(0.65f))
                outcome = "散去第二虚影反哺主武魂，魂环底蕴 +2,600 年，暴击率永久 +6%！"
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
                if (!p.canUnlockNextRingSlot) {
                    p = p.copy(heritageYears = p.heritageYears + 9_000)
                    outcome = "当前尚未解锁新的十级魂环槽位，十万年灵兽的浩瀚献祭之力化作 +9,000 年永久魂环底蕴！"
                    soundType = "FORGE"
                } else {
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
            }
            "save_beast" -> {
                drainMpPct(0.50f)
                val bone = GameData.generateSpiritBone(GameData.dungeonStages.lastIndex, ElementType.LIGHT)
                val boneMsg = equipBoneIfStronger(bone)
                p = p.copy(gold = p.gold + 280)
                outcome = "散尽半数魂力护其生机！十万年灵兽回首轻鸣，赠予 280 金魂币，且$boneMsg！"
                soundType = "LEVEL_UP"
            }

            // ======================== 14 NEW DOULUO LORE & BOTTLENECK EVENTS ========================
            "bottleneck_hunt_wounded" -> {
                val tpl = GameData.enemiesForStage(p.currentStageIndex, elite = true, boss = false)
                val fullEnemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                val wounded = fullEnemy.copy(hp = (fullEnemy.maxHp * 0.55f).roundToInt().coerceAtLeast(30), shield = 0)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = wounded, audioMode = "STANDARD")
                return
            }
            "bottleneck_spare_wounded" -> {
                val hGain = 450 + p.currentStageIndex * 600
                p = p.copy(heritageYears = p.heritageYears + hGain, gold = p.gold + 55)
                outcome = "你以仁心包扎重伤魂兽，它低鸣一声遗留 +${hGain} 年底蕴与 55 金魂币后遁入密林。"
                soundType = "HEAL"
            }
            "bottleneck_hire_squad" -> {
                if (p.gold < 65) {
                    outcome = "金魂币不足 65，佣兵队摇头离去。"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 65)
                    val soul = GameData.soulById(p.activeSoulId)
                    val targets = GameData.scoutHuntingGroundTargets(p.currentStageIndex, soul.element)
                    val sameElemTpl = targets.firstOrNull { it.element == soul.element || it.secondaryElement == soul.element } ?: targets.first()
                    val enemy = CombatEngine.spawnEnemy(sameElemTpl, p.level, p.currentStageIndex, p.difficulty)
                    storage.saveAll(p, state.talents)
                    _uiState.update { it.copy(player = p) }
                    startCombat(null, elite = sameElemTpl.isElite, boss = false, customEnemy = enemy)
                    return
                }
            }
            "bottleneck_decline_squad" -> {
                val exp = 70 + p.currentStageIndex * 35
                p = applyExpWithLevelLock(p, exp, state.talents)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = (p.mp + (d.maxMp * 0.20f).roundToInt()).coerceAtMost(d.maxMp))
                outcome = "婉拒同行，独自吐纳回复 20% 魂力并精进 +$exp 经验。"
                soundType = "HEAL"
            }
            "cert_register" -> {
                val reward = 70 + p.level * 5
                val exp = 65 + p.currentStageIndex * 30
                p = applyExpWithLevelLock(p.copy(gold = p.gold + reward), exp, state.talents)
                outcome = "武魂分殿执事登记了你的魂师徽章！领取大陆补贴 +$reward 金魂币与 +$exp 修炼经验！"
                soundType = "COIN"
            }
            "cert_refuse" -> {
                val hGain = 300 + p.currentStageIndex * 400
                p = p.copy(heritageYears = p.heritageYears + hGain)
                outcome = "你婉拒了武魂殿登记，锋芒内敛，沉淀下 +${hGain} 年魂环底蕴。"
                soundType = "LEVEL_UP"
            }
            "shrek_fight" -> {
                val tpl = GameData.eventEnemyZaoWouki(p.currentStageIndex)
                val enemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.06f)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "STANDARD")
                return
            }
            "shrek_outsmart" -> {
                drainMpPct(0.20f)
                val exp = 150 + p.currentStageIndex * 65
                p = applyExpWithLevelLock(p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.06f), exp, state.talents)
                outcome = "你以巧破力撑过不动明王一炷香考核！修为暴涨 +$exp 经验，安全吸收上限 +6%！"
                soundType = "LEVEL_UP"
            }
            "flender_buy" -> {
                if (p.gold < 95) {
                    outcome = "弗兰德推了推眼镜：“小家伙，95 金魂币都拿不出可别耽误我做生意！”"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 95)
                    val roll = Random.nextFloat()
                    when {
                        roll < 0.35f -> {
                            val bone = GameData.generateSpiritBone(p.currentStageIndex + 1)
                            val msg = equipBoneIfStronger(bone)
                            outcome = "大赚！古木匣里竟藏着魂骨——$msg！"
                            soundType = "FORGE"
                        }
                        roll < 0.60f -> {
                            p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.20f)
                            outcome = "赚翻！匣中竟是一块上古鲸胶，安全吸收上限永久 +20%！"
                            soundType = "LEVEL_UP"
                        }
                        else -> {
                            p = p.copy(potions = p.potions + 2)
                            outcome = "拆开古匣一看……里面只躺着两根奥斯卡大香肠（回复香肠 +2）。弗兰德早已溜之大吉！"
                            soundType = "COIN"
                        }
                    }
                }
            }
            "flender_haggle" -> {
                val exp = 85 + p.currentStageIndex * 40
                p = applyExpWithLevelLock(p, exp, state.talents)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = (p.mp + (d.maxMp * 0.25f).roundToInt()).coerceAtMost(d.maxMp))
                outcome = "你几句话套出猫鹰魂圣的实战秘诀！收获 +$exp 经验并回复 25% 魂力。"
                soundType = "LEVEL_UP"
            }
            "soto_bet_fight" -> {
                if (p.gold < 80) {
                    outcome = "身上不足 80 金魂币，无缘登台押注。"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 80)
                    val tpl = GameData.eventEnemyArenaChampion(p.currentStageIndex)
                    val enemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                    storage.saveAll(p, state.talents)
                    _uiState.update { it.copy(player = p) }
                    startCombat(null, elite = true, boss = false, customEnemy = enemy, bonusGold = 220)
                    return
                }
            }
            "soto_spectate" -> {
                val exp = 135 + p.currentStageIndex * 55
                p = applyExpWithLevelLock(p.copy(baseCrit = (p.baseCrit + 0.02f).coerceAtMost(0.65f)), exp, state.talents)
                outcome = "观战台复盘数场巅峰对决，永久暴击率 +2%，修为精进 +$exp 经验！"
                soundType = "LEVEL_UP"
            }
            "herb_tulip" -> {
                p = p.copy(baseAtk = p.baseAtk + 14, baseDef = p.baseDef + 8, maxMp = p.maxMp + 90)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = d.maxMp)
                outcome = "服下绝世仙品【绮罗郁金香】！武魂品质蜕变，永久攻击+14、防御+8、魂力上限+90！"
                soundType = "FORGE"
            }
            "herb_water" -> {
                val exp = 190 + p.currentStageIndex * 80
                p = applyExpWithLevelLock(
                    p.copy(baseCrit = (p.baseCrit + 0.06f).coerceAtMost(0.75f), baseSpd = p.baseSpd + 6),
                    exp,
                    state.talents
                )
                outcome = "服下【望穿秋水露】！双眸洞察万物破绽，永久暴击+6%、速度+6、经验+$exp！"
                soundType = "LEVEL_UP"
            }
            "herb_icefire" -> {
                p = p.copy(iceFireHarmonized = true, absorbLimitBonusPct = p.absorbLimitBonusPct + 0.22f, backlashPenaltyPct = 0f)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = d.maxHp, mp = d.maxMp)
                outcome = "八角玄冰与烈火杏娇交融入体！冰火调和解锁，安全吸收上限+22%且状态重回巅峰！"
                soundType = "HEAL"
            }
            "gengxin_forge" -> {
                if (p.gold < 110) {
                    outcome = "金魂币不足 110，铁匠大师遗憾收手。"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 110, baseAtk = p.baseAtk + 12, baseDef = p.baseDef + 12, potions = p.potions + 2)
                    outcome = "神匠弟子为你锻造出秘银护甲与机括暗器！永久攻击+12、防御+12、恢复香肠+2！"
                    soundType = "FORGE"
                }
            }
            "gengxin_assist" -> {
                drainMpPct(0.30f)
                val exp = 170 + p.currentStageIndex * 75
                p = applyExpWithLevelLock(p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.12f), exp, state.talents)
                outcome = "以自身魂力协助锻炉淬火，获赠精纯鲸胶（安全上限+12%）与 +$exp 经验！"
                soundType = "LEVEL_UP"
            }
            "patrol_bribe" -> {
                val cost = minOf(p.gold, 90)
                p = p.copy(gold = p.gold - cost)
                outcome = "递上 $cost 金魂币打点骑士队，总算平安放行。"
                soundType = "COIN"
            }
            "patrol_stealth" -> {
                val hpLoss = damagePlayerPct(0.10f)
                drainMpPct(0.25f)
                val hGain = 1200 + p.currentStageIndex * 900
                p = p.copy(heritageYears = p.heritageYears + hGain)
                outcome = "屏息翻越悬崖险道（折损 $hpLoss 血与 25% 魂力），竟在绝壁缝隙中拾得 +${hGain} 年灵髓底蕴！"
                soundType = "LEVEL_UP"
            }
            "patrol_fight" -> {
                val tpl = GameData.eventEnemySpiritKnight(p.currentStageIndex)
                val enemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "AMBUSH")
                return
            }
            "mary_drink" -> {
                val newPen = (p.backlashPenaltyPct + 0.12f).coerceAtMost(0.42f)
                p = p.copy(baseAtk = p.baseAtk + 22, baseCrit = (p.baseCrit + 0.04f).coerceAtMost(0.75f), backlashPenaltyPct = newPen)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = p.hp.coerceAtMost(d.maxHp))
                outcome = "饮下血腥玛丽！狂暴杀气令攻击永久+22、暴击+4%，但经脉承受 12% 反噬！"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "mary_refuse" -> {
                p = p.copy(backlashPenaltyPct = 0f)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = d.maxHp, mp = d.maxMp)
                outcome = "你当众倾倒黄泉露坚守本心！清明魂意彻底净化反噬，生命与魂力重回巅峰！"
                soundType = "HEAL"
            }
            "hell_enter" -> {
                val tpl = GameData.eventEnemySlaughterContra(p.currentStageIndex)
                val enemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "AMBUSH", bonusGold = 260)
                return
            }
            "hell_scavenge" -> {
                p = p.copy(gold = p.gold + 110, potions = p.potions + 1)
                outcome = "趁乱在场外搜集陨落魂师遗物，收获 +110 金魂币与 1 根恢复香肠。"
                soundType = "COIN"
            }
            "ditian_endure" -> {
                val loss = damagePlayerPct(0.25f)
                p = p.copy(absorbLimitBonusPct = p.absorbLimitBonusPct + 0.16f, heritageYears = p.heritageYears + 3_200)
                outcome = "你在兽神帝天八十万年龙威下硬撑未倒（损耗 $loss 血）！体魄蜕变，安全吸收上限+16%、底蕴+3,200年！"
                soundType = "FORGE"
            }
            "ditian_bow" -> {
                val exp = 260 + p.currentStageIndex * 90
                p = applyExpWithLevelLock(p, exp, state.talents)
                outcome = "收敛锋芒静观龙影掠过天际，感悟森罗法则精进 +$exp 经验。"
                soundType = "LEVEL_UP"
            }
            "bosaixi_climb" -> {
                val loss = damagePlayerPct(0.20f)
                val exp = 280 + p.currentStageIndex * 95
                p = applyExpWithLevelLock(p, exp, state.talents)
                outcome = if (p.activeRings.isEmpty()) {
                    p = p.copy(heritageYears = p.heritageYears + 900)
                    "顶着海神之光登临高阶（耗血 $loss）！尚无魂环，沉淀 +900 底蕴并获 +$exp 经验！"
                } else {
                    p = upgradeActiveRingsYears(p, boostPct = 0.05f, maxGainPerRing = 3_000)
                    "顶着海神之光登临高阶（耗血 $loss）！全魂环年限稳步+5%（单环上限+3,000年），修为再增 +$exp 经验！"
                }
                soundType = "FORGE"
            }
            "bosaixi_bless" -> {
                p = p.copy(backlashPenaltyPct = 0f)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = d.maxHp, mp = d.maxMp)
                outcome = "沐浴波赛西赐下的海神圣光，反噬尽消、生命与魂力尽数恢复！"
                soundType = "HEAL"
            }
            "tangchen_accept" -> {
                val loss = damagePlayerPct(0.18f)
                p = p.copy(baseAtk = p.baseAtk + 28, baseCrit = (p.baseCrit + 0.05f).coerceAtMost(0.80f))
                outcome = "引唐晨修罗剑意入体（损耗 $loss 血）！永久攻击+28、暴击率+5%！"
                soundType = "FORGE"
            }
            "tangchen_meditate" -> {
                val exp = 320 + p.currentStageIndex * 100
                p = applyExpWithLevelLock(p.copy(maxMp = p.maxMp + 180), exp, state.talents)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = d.maxMp)
                outcome = "残碑前静悟神级魂力运转！永久魂力上限+180、经验+$exp！"
                soundType = "LEVEL_UP"
            }

            // ======================== 8 NEW ZERO-INFLATION DOULUO CANON EVENTS ========================
            "tang_buy_weapon" -> {
                if (p.gold < 90) {
                    outcome = "金魂币不足 90，唐门匠师合上了奇巧匣。"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 90, baseAtk = p.baseAtk + 9, baseCrit = (p.baseCrit + 0.03f).coerceAtMost(0.75f))
                    outcome = "入手唐门无声袖箭与机括暗器！永久攻击+9、暴击率+3%！"
                    soundType = "COIN"
                }
            }
            "tang_study_mech" -> {
                drainMpPct(0.25f)
                val exp = 125 + p.currentStageIndex * 55
                p = applyExpWithLevelLock(p.copy(baseSpd = p.baseSpd + 4), exp, state.talents)
                outcome = "以魂力拆解诸葛神弩机括，身法更趋灵动！永久速度+4，修为精进 +$exp 经验！"
                soundType = "LEVEL_UP"
            }
            "qibao_buff" -> {
                p = p.copy(maxHp = p.maxHp + 32, baseDef = p.baseDef + 6)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(hp = (p.hp + (d.maxHp * 0.25f).roundToInt()).coerceAtMost(d.maxHp))
                outcome = "七宝琉璃塔圣光洒落！生命上限永久+32、防御+6，并回复 25% 生命！"
                soundType = "HEAL"
            }
            "qibao_defend" -> {
                val tpl = GameData.eventEnemyBanditRogue(p.currentStageIndex, "劫镖魂师悍匪")
                val enemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "AMBUSH", bonusGold = 185)
                return
            }
            "cliff_climb" -> {
                val loss = damagePlayerPct(0.16f)
                p = p.copy(baseAtk = p.baseAtk + 11, baseDef = p.baseDef + 7)
                outcome = "负重登临昊天铁索崖（耗血 $loss）！筋骨脱胎换骨，永久攻击+11、防御+7！"
                soundType = "FORGE"
            }
            "cliff_wind" -> {
                p = p.copy(baseSpd = p.baseSpd + 5)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = (p.mp + (d.maxMp * 0.35f).roundToInt()).coerceAtMost(d.maxMp))
                outcome = "借绝壁罡风轻身飞渡，永久速度+5并回复 35% 魂力！"
                soundType = "HEAL"
            }
            "blizzard_push" -> {
                val hpLoss = damagePlayerPct(0.18f)
                val mpLoss = drainMpPct(0.25f)
                p = p.copy(baseDef = p.baseDef + 10, maxHp = p.maxHp + 28)
                outcome = "顶着极北暴雪硬扛突围（-$hpLoss HP，-$mpLoss MP）！寒气淬骨令防御+10、生命上限+28！"
                isNegative = true
                soundType = "NEGATIVE"
            }
            "blizzard_sausage" -> {
                if (p.potions > 0) {
                    val d = CombatEngine.computeDerivedStats(p, state.talents)
                    p = p.copy(
                        potions = p.potions - 1,
                        hp = (p.hp + (d.maxHp * 0.25f).roundToInt()).coerceAtMost(d.maxHp),
                        mp = d.maxMp
                    )
                    outcome = "在冰窟避风处吃下 1 根恢复香肠御寒，安然熬过暴雪，魂力回满并回复 25% 生命！"
                    soundType = "HEAL"
                } else {
                    val hpLoss = damagePlayerPct(0.14f)
                    outcome = "行囊中已无恢复香肠，只得蜷缩避雪，寒气入体折损 $hpLoss 点生命。"
                    isNegative = true
                    soundType = "NEGATIVE"
                }
            }
            "black_market_bid" -> {
                if (p.gold < 160) {
                    outcome = "金魂币不足 160，暗市拍卖师冷笑落槌，魂骨落入他人之手。"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 160)
                    val yearsBonusMult = 1f + state.talents.fortuneHunterLv * 0.06f
                    val bone = GameData.generateSpiritBone((p.currentStageIndex + 1).coerceAtMost(GameData.dungeonStages.lastIndex), yearsBonusMult = yearsBonusMult)
                    val msg = equipBoneIfStronger(bone)
                    outcome = "以 160 金魂币力压全场拍下暗市魂骨！$msg！"
                    soundType = "COIN"
                }
            }
            "black_market_ambush" -> {
                val tpl = GameData.eventEnemyBanditRogue(p.currentStageIndex, "暗市夺宝 · 蒙面劫匪")
                val enemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "AMBUSH", bonusGold = 140)
                return
            }
            "duel_strike" -> {
                val tpl = GameData.enemiesForStage(p.currentStageIndex, elite = true, boss = false)
                val fullEnemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                val wounded = fullEnemy.copy(hp = (fullEnemy.maxHp * 0.55f).roundToInt().coerceAtLeast(35), shield = 0)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = wounded, audioMode = "STANDARD", bonusGold = 120)
                return
            }
            "duel_gather" -> {
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(
                    hp = (p.hp + (d.maxHp * 0.35f).roundToInt()).coerceAtMost(d.maxHp),
                    mp = (p.mp + (d.maxMp * 0.30f).roundToInt()).coerceAtMost(d.maxMp),
                    potions = p.potions + 1
                )
                outcome = "趁两兽戒备之际悄然采走灵草离去，回复 35% 生命、30% 魂力，并获 1 根恢复香肠！"
                soundType = "HEAL"
            }
            "angel_pray" -> {
                if (p.gold < 120) {
                    outcome = "金魂币不足 120，天使圣像仅洒下一缕微光便归于沉寂。"
                    isNegative = true
                    soundType = "FAIL"
                } else {
                    p = p.copy(gold = p.gold - 120, backlashPenaltyPct = 0f, maxHp = p.maxHp + 45)
                    val d = CombatEngine.computeDerivedStats(p, state.talents)
                    p = p.copy(hp = d.maxHp)
                    outcome = "供奉圣殿获六翼天使洗礼！反噬尽消、生命上限永久+45并回满生命！"
                    soundType = "HEAL"
                }
            }
            "angel_gaze" -> {
                val loss = damagePlayerPct(0.18f)
                p = p.copy(
                    baseCrit = (p.baseCrit + 0.04f).coerceAtMost(0.80f),
                    absorbLimitBonusPct = p.absorbLimitBonusPct + 0.14f
                )
                outcome = "直视天使神像承受神威灼伤（耗血 $loss）！神识蜕变，永久暴击+4%、安全吸收上限+14%！"
                soundType = "FORGE"
            }
            "tide_break" -> {
                val mpLoss = drainMpPct(0.35f)
                p = p.copy(baseSpd = p.baseSpd + 6, baseDef = p.baseDef + 6)
                outcome = "燃烧魂力强行破浪突围（-$mpLoss MP）！怒海淬炼令永久速度+6、防御+6！"
                soundType = "LEVEL_UP"
            }
            "tide_fight" -> {
                val tpl = GameData.eventEnemyAbyssBeast(p.currentStageIndex)
                val enemy = CombatEngine.spawnEnemy(tpl, p.level, p.currentStageIndex, p.difficulty)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "AMBUSH", bonusGold = 240)
                return
            }

            // ======================== 6 CANON STORY RIVAL DUEL HANDLERS ========================
            "duel_rival_dai_mubai",
            "duel_rival_tang_san",
            "duel_rival_hu_liena",
            "duel_rival_dugu_bo",
            "duel_rival_qian_renxue",
            "duel_rival_bibi_dong" -> {
                val rivalId = optionId.removePrefix("duel_rival_")
                val tpl = GameData.storyRivalById(rivalId)
                val enemy = CombatEngine.spawnEnemy(tpl, p.level, maxOf(p.currentStageIndex, tpl.stageIndex), p.difficulty)
                storage.saveAll(p, state.talents)
                _uiState.update { it.copy(player = p) }
                startCombat(null, elite = true, boss = false, customEnemy = enemy, audioMode = "STANDARD")
                return
            }
            "duel_rival_salute" -> {
                val exp = 110 + p.currentStageIndex * 50
                p = applyExpWithLevelLock(p, exp, state.talents)
                val d = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = (p.mp + (d.maxMp * 0.25f).roundToInt()).coerceAtMost(d.maxMp))
                outcome = "拱手致意畅谈魂师之道，修为精进 +$exp 经验并回复 25% 魂力。"
                soundType = "LEVEL_UP"
            }
            else -> return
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

        if (state.endlessRun.active) {
            storage.saveEndlessRun(p, state.endlessRun)
        } else {
            storage.saveAll(p, state.talents)
        }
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
                screen = if (it.endlessRun.active) GameScreen.ENDLESS_HUB else GameScreen.DUNGEON_HUB
            )
        }
    }

    fun campfireAction(mode: String) {
        val state = _uiState.value
        if (state.screen != GameScreen.CAMPFIRE) return
        var p = state.player
        var notice = ""
        when (mode) {
            "HEAL" -> {
                audio.playHeal()
                p = p.copy(backlashPenaltyPct = 0f)
                val curedStats = CombatEngine.computeDerivedStats(p, state.talents)
                val healRatio = p.difficulty.healMult.coerceAtMost(1f)
                val nextHp = if (healRatio >= 0.99f) curedStats.maxHp else (p.hp + (curedStats.maxHp * 0.72f * healRatio).roundToInt()).coerceAtMost(curedStats.maxHp)
                p = p.copy(hp = nextHp, mp = curedStats.maxMp)
                notice = if (healRatio >= 0.99f) {
                    "篝火调息完毕！生命、魂力重回巅峰，越级吸收留下的反噬暗伤已彻底痊愈！"
                } else {
                    "篝火调息完毕！回复大量气血与满额魂力，并彻底清除了反噬暗伤！"
                }
            }
            "MEDITATE" -> {
                audio.playLevelUp()
                val gain = 140 + p.currentStageIndex * 78
                p = applyExpWithLevelLock(p, gain, state.talents)
                val postStats = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = postStats.maxMp)
                notice = "于星夜篝火旁盘膝冥想，修为精进 +$gain 经验，丹田魂力回满！"
            }
            "FORGE_RING" -> {
                if (p.activeRings.isEmpty()) {
                    audio.playLevelUp()
                    val hGain = 160 + p.currentStageIndex * 110
                    p = p.copy(heritageYears = p.heritageYears + hGain)
                    notice = "当前尚未凝聚魂环，已将营地灵火沉淀为 +${hGain} 年魂环底蕴！"
                } else {
                    audio.playRingForge()
                    p = upgradeActiveRingsYears(p, boostPct = 0.06f, maxGainPerRing = 1_200, lowestOnly = true)
                    notice = "借营地灵火温养最低年限单环！该魂环年限提升 +6%（单次上限+1,200年）！"
                }
            }
            else -> return
        }
        storage.saveAll(p, state.talents)
        _uiState.update { it.copy(player = p, lastBannerNotice = notice, screen = GameScreen.DUNGEON_HUB) }
    }

    fun buyMerchantItem(itemId: String) {
        val state = _uiState.value
        if (state.screen != GameScreen.MERCHANT) return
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
                val yearsBonusMult = 1f + state.talents.fortuneHunterLv * 0.06f
                val b = GameData.generateSpiritBone(p.currentStageIndex, yearsBonusMult = yearsBonusMult)
                val existing = p.bones[b.slot]
                if (existing == null || b.years > existing.years) {
                    p = p.copy(bones = p.bones + (b.slot to b))
                    notice = "撬开魂骨秘匣，成功装备【${b.name}】！"
                } else {
                    val hGain = (b.years * 0.08f).roundToInt().coerceAtLeast(100)
                    p = p.copy(heritageYears = p.heritageYears + hGain)
                    notice = "开出【${b.name}】，因已有更高年份同部位魂骨，已自动炼化为 +${hGain} 年底蕴！"
                }
            }
            "RING_POLISH" -> {
                audio.playRingForge()
                if (p.activeRings.isEmpty()) {
                    val hGain = 220 + p.currentStageIndex * 140
                    p = p.copy(heritageYears = p.heritageYears + hGain)
                    notice = "尚未拥有魂环，锻造石已转化为 +${hGain} 年魂环底蕴！"
                } else {
                    p = upgradeActiveRingsYears(p, boostPct = 0.08f, maxGainPerRing = 1_800, lowestOnly = true)
                    notice = "锻造石温养最低年限单环！该魂环年限提升 +8%（单次上限+1,800年）！"
                }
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
        val rawToggled = p.copy(usingTwinSoul = !p.usingTwinSoul)
        val derived = CombatEngine.computeDerivedStats(rawToggled, state.talents)
        val toggled = rawToggled.copy(
            hp = rawToggled.hp.coerceAtMost(derived.maxHp),
            mp = rawToggled.mp.coerceAtMost(derived.maxMp)
        )
        storage.saveAll(toggled, state.talents)
        _uiState.update { it.copy(player = toggled, lastBannerNotice = "双生武魂流转，已切换至【${GameData.soulById(toggled.activeSoulId).name}】！") }
    }

    fun upgradeReincarnationTalent(talentKey: String) {
        val state = _uiState.value
        val t = state.talents
        val currentLv = when (talentKey) {
            "innate" -> t.innateBoostLv
            "limit" -> t.safeLimitLv
            "gold" -> t.startingGoldLv
            "gear" -> t.gearResonanceLv
            "crit" -> t.critMasteryLv
            "elem" -> t.elemAffinityLv
            "armor" -> t.armorBreakLv
            "soul_pool" -> t.soulPoolLv
            "cost_ctrl" -> t.spiritCostCtrlLv
            "iron_body" -> t.ironBodyLv
            "agility" -> t.agilityStepLv
            "fortune" -> t.fortuneHunterLv
            else -> return
        }
        val maxLv = when (talentKey) {
            "innate" -> 3
            "cost_ctrl" -> 4
            else -> 5
        }
        if (currentLv >= maxLv) {
            audio.playFail()
            return
        }
        val cost = ReincarnationTalents.upgradeCost(currentLv)
        if (t.divinityPoints < cost) {
            audio.playFail()
            return
        }
        val next = when (talentKey) {
            "innate" -> t.copy(divinityPoints = t.divinityPoints - cost, innateBoostLv = currentLv + 1)
            "limit" -> t.copy(divinityPoints = t.divinityPoints - cost, safeLimitLv = currentLv + 1)
            "gold" -> t.copy(divinityPoints = t.divinityPoints - cost, startingGoldLv = currentLv + 1)
            "gear" -> t.copy(divinityPoints = t.divinityPoints - cost, gearResonanceLv = currentLv + 1)
            "crit" -> t.copy(divinityPoints = t.divinityPoints - cost, critMasteryLv = currentLv + 1)
            "elem" -> t.copy(divinityPoints = t.divinityPoints - cost, elemAffinityLv = currentLv + 1)
            "armor" -> t.copy(divinityPoints = t.divinityPoints - cost, armorBreakLv = currentLv + 1)
            "soul_pool" -> t.copy(divinityPoints = t.divinityPoints - cost, soulPoolLv = currentLv + 1)
            "cost_ctrl" -> t.copy(divinityPoints = t.divinityPoints - cost, spiritCostCtrlLv = currentLv + 1)
            "iron_body" -> t.copy(divinityPoints = t.divinityPoints - cost, ironBodyLv = currentLv + 1)
            "agility" -> t.copy(divinityPoints = t.divinityPoints - cost, agilityStepLv = currentLv + 1)
            "fortune" -> t.copy(divinityPoints = t.divinityPoints - cost, fortuneHunterLv = currentLv + 1)
            else -> t
        }
        audio.playLevelUp()
        storage.saveAll(if (state.hasSavedRun) state.player else null, next)
        _uiState.update { it.copy(talents = next) }
    }

    private fun handleDefeat(player: PlayerState) {
        cancelEnemyTurnJob()
        audio.setCombatTension(false, false)
        audio.playDefeat()
        val stNow = _uiState.value
        if (stNow.endlessRun.active) {
            val clearedFloor = (stNow.endlessRun.currentFloor - 1)
                .coerceAtLeast(stNow.endlessRun.bestFloorThisRun)
                .coerceAtLeast(1)
            val bestUpdatedPlayer = when (stNow.endlessRun.modeType) {
                EndlessModeType.ROGUELIKE_CLIMB ->
                    player.copy(endlessBestClimb = maxOf(player.endlessBestClimb, clearedFloor))
                EndlessModeType.GOD_KING_APEX ->
                    player.copy(endlessBestApex = maxOf(player.endlessBestApex, clearedFloor))
            }
            submitEndlessEntryAsync(bestUpdatedPlayer, stNow.endlessRun.copy(bestFloorThisRun = clearedFloor), clearedFloor)
            val earned = ((clearedFloor / 5) + 1).coerceAtLeast(1)
            val newTalents = stNow.talents.copy(divinityPoints = stNow.talents.divinityPoints + earned)
            storage.clearEndlessRun()
            val mainlinePlayer = if (stNow.hasSavedRun) storage.loadPlayer() else null
            storage.saveAll(mainlinePlayer, newTalents)
            _uiState.update {
                it.copy(
                    player = mainlinePlayer ?: bestUpdatedPlayer,
                    talents = newTalents,
                    endlessRun = EndlessRunState(),
                    hasEndlessRun = false,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    pendingCombatBonusGold = 0,
                    screen = GameScreen.DEFEAT,
                    lastBannerNotice = "无尽深渊止步第 ${stNow.endlessRun.currentFloor} 层（最高破关第 $clearedFloor 层），已记录至【${stNow.endlessRun.modeType.displayName}】并沉淀 +$earned 点轮回神格点！"
                )
            }
            return
        }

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
                ringSkillCooldowns = emptyMap(),
                pendingCombatBonusGold = 0,
                screen = GameScreen.DEFEAT,
                lastBannerNotice = "虽败犹荣！在【${player.difficulty.displayName}】下的浴血征途为你沉淀了 $earned 点轮回神格点。"
            )
        }
    }

    // ==================== V10.0 COMBAT SPEED & GODHOOD SYSTEMS ====================

    fun toggleCombatSpeed() {
        audio.playUiTap()
        _uiState.update { it.copy(fastCombatSpeed = !it.fastCombatSpeed) }
    }

    fun playerCastDivineSkill() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val player = state.player
        val enemy = state.combatEnemy
        val g = player.godhood
        if (!g.unlocked) return
        val pos = g.primaryPosition
        if (g.divineSkillCooldown > 0) {
            audio.playSkillCooldownDenied()
            appendLog("神技【${pos.divineSkillName}】尚在冷却（${g.divineSkillCooldown} 回合）。")
            return
        }
        if (g.divinePower < pos.divineCost) {
            audio.playFail()
            appendLog("神力不足！施放【${pos.divineSkillName}】需 ${pos.divineCost} 神力。")
            return
        }

        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, state.luanPiFengStacks, state.evasionBoostTurns, endlessOrNull)
        val (rawDmg, isCrit) = EndlessAndGodhoodEngine.calculateDivineSkillDamage(
            atk = stats.atk,
            position = pos,
            enemyDef = enemy.def,
            critChance = stats.critChance,
            critMult = stats.critMultiplier
        )
        audio.playRingSkillCast(RingTier.MILLION_YEAR, pos.element, true)

        var newHp = player.hp
        var newShield = player.shield
        val shieldCap = (stats.maxHp * 0.65f).roundToInt()
        var newStatus = enemy.status

        when (pos) {
            GodPosition.SEA_GOD -> {
                val (cs, _) = tryApplyHardControl(enemy, newStatus, ControlKind.FREEZE, 0.90f)
                newStatus = cs
            }
            GodPosition.ASURA_GOD -> {
                newStatus = newStatus.copy(armorShredTurns = 3, curseTurns = 2)
            }
            GodPosition.ANGEL_GOD -> {
                newStatus = newStatus.copy(burnStacks = (newStatus.burnStacks + 3).coerceAtMost(8), burnAtkSnapshot = stats.atk)
                newShield = (newShield + (stats.maxHp * 0.22f).roundToInt()).coerceAtMost(shieldCap)
            }
            GodPosition.RAKSHASA_GOD -> {
                newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 3).coerceAtMost(10), armorShredTurns = 2)
                newHp = (newHp + (rawDmg * 0.25f).roundToInt().coerceAtLeast(30)).coerceAtMost(stats.maxHp)
            }
            GodPosition.LIFE_GOD -> {
                newHp = (newHp + (stats.maxHp * 0.30f).roundToInt()).coerceAtMost(stats.maxHp)
                val (cs, _) = tryApplyHardControl(enemy, newStatus, ControlKind.ROOT, 0.90f)
                newStatus = cs
            }
            GodPosition.DESTRUCTION_GOD -> {
                newStatus = newStatus.copy(armorShredTurns = 2)
                val (cs, _) = tryApplyHardControl(enemy, newStatus, ControlKind.STUN, 0.85f)
                newStatus = cs
            }
        }

        val (damagedEnemy, dealt) = applyDamageToEnemy(
            enemy.copy(status = newStatus),
            rawDmg,
            ringTier = RingTier.MILLION_YEAR,
            extraShieldBreakMult = 1.5f + stats.shieldBreakBonus
        )
        val updatedGod = g.copy(
            divinePower = (g.divinePower - pos.divineCost).coerceAtLeast(0),
            divineSkillCooldown = 2,
            positionExp = g.positionExp + 20
        )
        val updatedPlayer = player.copy(hp = newHp, shield = newShield, godhood = updatedGod)

        emitVfx(VfxKind.DIVINE_SKILL, pos.element, toEnemy = true, intensity = 1.6f, skillLabel = pos.divineSkillName)
        emitPopup(if (isCrit) "神技暴击 -$dealt!" else "神技 -$dealt", isOnEnemy = true, isCrit = true, colorHex = 0xFFFFE57F)
        appendLog("【${pos.displayName} · ${pos.divineSkillName}】降临神罚，爆斩 $dealt 毁灭神伤！")
        finalizePlayerAction(updatedPlayer, damagedEnemy, allowArtifactFollowup = false)
    }

    fun playerExpandDivineDomain() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val g = state.player.godhood
        val expanded = EndlessAndGodhoodEngine.expandDivineDomain(g)
        if (expanded == null) {
            audio.playFail()
            appendLog("展开神域需要 60 点神力！")
            return
        }
        val pos = expanded.primaryPosition
        audio.playGodAscension()
        emitVfx(VfxKind.DOMAIN_EXPAND, pos.element, toEnemy = false, intensity = 1.4f, skillLabel = pos.domainName)
        emitPopup("展开 ${pos.domainName}!", isOnEnemy = false, isCrit = true, colorHex = pos.accentHex)
        appendLog("神威扩散——【${pos.domainName}】已展开（持续 4 回合）：${pos.domainDesc}")
        val updatedPlayer = state.player.copy(godhood = expanded)
        if (state.endlessRun.active) storage.saveEndlessRun(updatedPlayer, state.endlessRun)
        _uiState.update { it.copy(player = updatedPlayer) }
    }

    fun playerSwapGodPosition() {
        val state = _uiState.value
        val g = state.player.godhood
        val swapped = EndlessAndGodhoodEngine.swapGodPosition(g)
        if (swapped == null) {
            audio.playSkillCooldownDenied()
            appendLog(if (g.positionSwapCooldown > 0) "神位切换冷却中（剩 ${g.positionSwapCooldown} 回合）！" else "尚未开启双神位切换！")
            return
        }
        audio.playUiTap()
        val updatedPlayer = state.player.copy(godhood = swapped)
        val msg = "切换主神位为【${swapped.primaryPosition.displayName}】· 超神器【${swapped.superArtifact?.displayName ?: "神兵"}】随之共鸣！"
        if (state.screen == GameScreen.COMBAT) {
            appendLog(msg)
        }
        if (state.endlessRun.active) {
            storage.saveEndlessRun(updatedPlayer, state.endlessRun)
        } else if (state.hasSavedRun) {
            storage.saveAll(updatedPlayer, state.talents)
        }
        _uiState.update { it.copy(player = updatedPlayer, lastBannerNotice = msg) }
    }

    fun playerUseHiddenWeapon() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val player = state.player
        if (player.hiddenWeapons <= 0) {
            audio.playFail()
            return
        }
        val enemy = state.combatEnemy
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(player, state.talents, state.shatterBuffTurns, state.luanPiFengStacks, state.evasionBoostTurns, endlessOrNull)
        val rawBurst = (stats.atk * 1.95f).roundToInt().coerceAtLeast(180)
        val slicedShield = (enemy.shield * 0.50f).roundToInt()
        val newEnemyBase = enemy.copy(
            shield = (enemy.shield - slicedShield).coerceAtLeast(0),
            status = enemy.status.copy(
                armorShredTurns = 2,
                poisonStacks = (enemy.status.poisonStacks + 2).coerceAtMost(10)
            )
        )
        val (damagedEnemy, dealt) = applyDamageToEnemy(newEnemyBase, rawBurst, extraShieldBreakMult = 1.8f)
        val updatedPlayer = player.copy(hiddenWeapons = player.hiddenWeapons - 1)
        audio.playBasicAttack(ElementType.METAL, true)
        emitVfx(VfxKind.ELEMENT_STRIKE, ElementType.METAL, toEnemy = true, intensity = 1.4f)
        emitPopup("暗器破盾 -$dealt!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFFD866)
        appendLog("手挥寒光飞出【唐门神机暗器】！削去半数护盾并穿刺 $dealt 破甲毒伤！")
        finalizePlayerAction(updatedPlayer, damagedEnemy)
    }

    fun sublimateRingToMillion(ringIndex: Int) {
        val state = _uiState.value
        val res = EndlessAndGodhoodEngine.sublimateRingToMillion(state.player, ringIndex)
        if (res == null) {
            audio.playFail()
            _uiState.update {
                it.copy(lastBannerNotice = "升华百万年神环需神祇解锁、选定十万年魂环并消耗 5,000 年魂环底蕴！")
            }
            return
        }
        val (promoted, msg) = res
        audio.playGodAscension()
        if (state.endlessRun.active) {
            storage.saveEndlessRun(promoted, state.endlessRun)
        } else {
            storage.saveAll(promoted, state.talents)
        }
        _uiState.update { it.copy(player = promoted, lastBannerNotice = msg) }
    }

    // ==================== V10.0 ENDLESS ABYSS MODE & LEADERBOARD ====================

    fun startEndlessMode(modeType: EndlessModeType) {
        cancelEnemyTurnJob()
        audio.playLevelUp()
        val state = _uiState.value
        val soulId = state.player.martialSoulId.ifBlank { "blue_silver_grass" }

        var endlessPlayer = when (modeType) {
            EndlessModeType.ROGUELIKE_CLIMB -> {
                EndlessAndGodhoodEngine.createRoguelikeStartPlayer(soulId, state.talents)
            }
            EndlessModeType.GOD_KING_APEX -> {
                val eligibleCarry = state.hasSavedRun || state.player.ascendedGodKing || state.player.level >= 70
                val baseCarry = if (eligibleCarry) {
                    state.player
                } else {
                    val starter = EndlessAndGodhoodEngine.createRoguelikeStartPlayer(soulId, state.talents)
                    val apexSoul = GameData.soulById(starter.martialSoulId)
                    val presetAges = listOf(4_000, 8_000, 15_000, 28_000, 45_000, 68_000, 88_000, 100_000, 120_000)
                    val used = mutableSetOf<String>()
                    val nineRings = presetAges.mapIndexed { idx, yrs ->
                        val elem = if (idx % 3 == 0) apexSoul.element else GameData.enemyTemplates[idx % GameData.enemyTemplates.size].element
                        val s1 = GameData.generateSkillForElement(elem, yrs, idx, isBonus = false, excludeBaseNames = used)
                        used += s1.baseName
                        val rawRing = SpiritRing("apex_$idx", idx, yrs, elem, apexSoul.element, "神渊圣兽", s1, null)
                        GameEventsAndSkills.ensureDualSkillForRing(rawRing, used).also { r ->
                            r.bonusSkill?.let { used += it.baseName }
                        }
                    }
                    starter.copy(
                        level = 100,
                        maxHp = 2_400,
                        hp = 2_400,
                        maxMp = 900,
                        mp = 900,
                        baseAtk = 260,
                        baseDef = 135,
                        baseSpd = 56,
                        baseCrit = 0.24f,
                        rings = nineRings,
                        ascendedGodKing = true,
                        hiddenWeapons = 2,
                        spiritTool = EndlessAndGodhoodEngine.generateSpiritTool(15, ToolRarity.LEGENDARY)
                    )
                }
                if (baseCarry.level >= 100 || baseCarry.ascendedGodKing || !baseCarry.godhood.unlocked) {
                    EndlessAndGodhoodEngine.activateGodhoodForPlayer(baseCarry, state.talents)
                } else baseCarry
            }
        }

        endlessPlayer = endlessPlayer.copy(
            endlessBestClimb = state.player.endlessBestClimb,
            endlessBestApex = state.player.endlessBestApex
        )
        val derived = CombatEngine.computeDerivedStats(endlessPlayer, state.talents)
        endlessPlayer = endlessPlayer.copy(hp = derived.maxHp, mp = derived.maxMp, shield = 0)

        val endless = EndlessRunState(
            active = true,
            modeType = modeType,
            currentFloor = 1,
            bestFloorThisRun = 0,
            abyssScore = EndlessAndGodhoodEngine.computeEndlessScore(1, endlessPlayer)
        )
        storage.saveEndlessRun(endlessPlayer, endless)
        _uiState.update {
            it.copy(
                player = endlessPlayer,
                endlessRun = endless,
                hasEndlessRun = true,
                combatEnemy = null,
                combatLogs = listOf("已开启【${modeType.displayName}】，踏入第 1 层深渊试炼！"),
                lastBannerNotice = "欢迎进入无尽深渊 · ${modeType.displayName}！",
                screen = GameScreen.ENDLESS_HUB
            )
        }
    }

    fun continueEndlessMode() {
        val loaded = storage.loadEndlessRun()
        if (loaded == null) {
            audio.playFail()
            _uiState.update { it.copy(hasEndlessRun = false, lastBannerNotice = "暂无可续战的无尽深渊存档。") }
            return
        }
        audio.playUiTap()
        val (p, endless) = loaded
        val targetScreen = if (endless.pendingBlessingChoices.isNotEmpty()) GameScreen.ENDLESS_BLESSING else GameScreen.ENDLESS_HUB
        _uiState.update {
            it.copy(
                player = p,
                endlessRun = endless,
                hasEndlessRun = true,
                combatEnemy = null,
                screen = targetScreen
            )
        }
    }

    fun exploreEndlessEvent() {
        val state = _uiState.value
        val e = state.endlessRun
        if (state.screen != GameScreen.ENDLESS_HUB || !e.active || e.eventExploredThisFloor) return
        audio.playEventDiscover()
        val evt = EndlessEventsCatalog.pickEndlessEvent(e.currentFloor, state.player, e)
        val updatedEndless = e.copy(
            eventExploredThisFloor = true,
            seenEndlessEventIds = e.seenEndlessEventIds + evt.id
        )
        storage.saveEndlessRun(state.player, updatedEndless)
        _uiState.update {
            it.copy(
                endlessRun = updatedEndless,
                activeEvent = evt,
                eventOutcomeText = null,
                eventOutcomeIsNegative = false,
                screen = GameScreen.EVENT
            )
        }
    }

    fun challengeEndlessFloor() {
        val state = _uiState.value
        val e = state.endlessRun
        if (state.screen != GameScreen.ENDLESS_HUB || !e.active) return
        val enemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
            floor = e.currentFloor,
            player = state.player,
            endless = e,
            onVictoryTag = "endless_floor_clear"
        )
        launchEndlessCombat(state.player, e, enemy)
    }

    private fun launchEndlessCombat(
        p: PlayerState,
        endless: EndlessRunState,
        enemy: CombatEnemy,
        bonusGold: Int = 0
    ) {
        val updatedP = if (p.godhood.unlocked) {
            p.copy(
                shield = 0,
                godhood = p.godhood.copy(
                    divinePower = max(p.godhood.divinePower, 45),
                    positionSwapCooldown = 0,
                    divineSkillCooldown = 0,
                    activeDomainPosition = null,
                    domainTurnsLeft = 0,
                    artifactSkillCounter = 0
                )
            )
        } else {
            p.copy(shield = 0)
        }
        audio.setCombatTension(enraged = enemy.template.isBoss, lowHp = false)
        if (enemy.template.isBoss) audio.playBossEnrage() else audio.playUiTap()
        val logs = buildList {
            add("踏入无尽深渊第 ${endless.currentFloor} 层，迎战【${enemy.template.name}】(Lv.${enemy.level})！")
            if (enemy.template.introQuote.isNotBlank()) add(enemy.template.introQuote)
            if (enemy.template.isBoss) add("提示：Boss 第 15 回合起触发「神威狂暴」，请把握节奏！")
        }
        _uiState.update {
            it.copy(
                player = updatedP,
                endlessRun = endless,
                combatEnemy = enemy,
                isPlayerTurn = true,
                shatterBuffTurns = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                pendingCombatBonusGold = bonusGold,
                isGodTrialCombat = false,
                activeEvent = null,
                eventOutcomeText = null,
                combatLogs = logs,
                floatingNumbers = emptyList(),
                screen = GameScreen.COMBAT
            )
        }
    }

    private fun handleEndlessCombatVictory(player0: PlayerState, enemy: CombatEnemy) {
        audio.playVictory()
        val state = _uiState.value
        var p = player0.copy(shield = 0)
        var e = state.endlessRun
        val tag = enemy.onVictoryTag
        val bonusGold = state.pendingCombatBonusGold

        val goldEarned = bonusGold + 65 + e.currentFloor * 22
        val expEarned = 180 + e.currentFloor * 95
        p = applyExpWithLevelLock(p.copy(gold = p.gold + goldEarned), expEarned, state.talents)

        // Special event multi-wave arena check
        if (tag == "hell_arena_wave" && e.pendingWaveCount > 0) {
            val leftWaves = e.pendingWaveCount - 1
            val waveNo = 3 - leftWaves
            val nextE = e.copy(pendingWaveCount = leftWaves)
            val contra = GameData.eventEnemySlaughterContra(((e.currentFloor - 1) / 4).coerceIn(0, 6))
            val nextEnemy = EndlessAndGodhoodEngine.spawnEndlessEnemy(
                floor = e.currentFloor,
                player = p,
                endless = nextE,
                customTemplate = contra.copy(name = "杀戮场第${waveNo}波 · 修罗死士"),
                onVictoryTag = "hell_arena_wave"
            )
            storage.saveEndlessRun(p, nextE)
            launchEndlessCombat(p, nextE, nextEnemy)
            return
        }

        // Non-floor-clear event combats award their event reward and return to the SAME Endless floor hub
        if (tag != "endless_floor_clear") {
            val evtMsg = when (tag) {
                "crystal_guard" -> {
                    val tool = p.spiritTool?.let { EndlessAndGodhoodEngine.reforgeSpiritTool(it) }
                        ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.EPIC)
                    p = p.copy(heritageYears = p.heritageYears + 1_200, spiritTool = tool)
                    "击退血龙护宝古兽！获 +1,200 底蕴并强化【${tool.name}】！"
                }
                "hell_arena_wave" -> {
                    p = p.copy(slaughterDomainUnlocked = true, heritageYears = p.heritageYears + 1_000)
                    "地狱杀戮场三连全胜！【杀神领域】彻底觉醒（永久伤害 +10%），+1,000 底蕴！"
                }
                "ditian_duel" -> {
                    val tool = p.spiritTool?.let { EndlessAndGodhoodEngine.reforgeSpiritTool(it) }
                        ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.LEGENDARY)
                    p = p.copy(heritageYears = p.heritageYears + 1_800, spiritTool = tool)
                    "与兽神帝天平分秋色！获 +1,800 底蕴及【${tool.name}】！"
                }
                "evil_tiger_duel" -> {
                    val bone = GameData.generateSpiritBone((e.currentFloor / 4).coerceIn(0, 6), ElementType.DARK)
                    val curBone = p.bones[bone.slot]
                    if (curBone == null || bone.years > curBone.years) {
                        p = p.copy(bones = p.bones + (bone.slot to bone), heritageYears = p.heritageYears + 1_200)
                    } else {
                        p = p.copy(heritageYears = p.heritageYears + 1_500)
                    }
                    "斩破暗魔邪神虎！锻得魂骨【${bone.name}】与高额底蕴！"
                }
                "xiaobai_escort" -> {
                    e = e.copy(xiaobaiAssistFloors = e.xiaobaiAssistFloors + 5)
                    "护送小白突围成功！小白携海魂兽群助战 5 层！"
                }
                "angel_trial" -> {
                    val unlocked = p.godhood.unlockedPositions + GodPosition.ANGEL_GOD
                    p = p.copy(godhood = p.godhood.copy(unlockedPositions = unlocked))
                    if (e.activeAffixes.isNotEmpty()) e = e.copy(activeAffixes = e.activeAffixes.drop(1))
                    "通过千仞雪圣殿试炼！净化 1 条深渊词缀并解锁【天使之神】神位！"
                }
                else -> "深渊奇遇捷报！获 +$goldEarned 金魂币与 +$expEarned 经验。"
            }
            storage.saveEndlessRun(p, e)
            _uiState.update {
                it.copy(
                    player = p,
                    endlessRun = e,
                    combatEnemy = null,
                    pendingCombatBonusGold = 0,
                    combatLogs = (it.combatLogs + evtMsg).takeLast(8),
                    lastBannerNotice = evtMsg,
                    screen = GameScreen.ENDLESS_HUB
                )
            }
            return
        }

        // Standard Endless floor progression victory!
        val finishedFloor = e.currentFloor
        val heritageGain = (enemy.ringYears * 0.06f).roundToInt().coerceAtLeast(180)
        p = p.copy(heritageYears = p.heritageYears + heritageGain)

        if (EndlessAndGodhoodEngine.isEliteFloor(finishedFloor) && p.spiritTool == null) {
            p = p.copy(spiritTool = EndlessAndGodhoodEngine.generateSpiritTool(finishedFloor, ToolRarity.RARE))
        }

        val bestFloor = maxOf(e.bestFloorThisRun, finishedFloor)
        p = when (e.modeType) {
            EndlessModeType.ROGUELIKE_CLIMB -> p.copy(endlessBestClimb = maxOf(p.endlessBestClimb, bestFloor))
            EndlessModeType.GOD_KING_APEX -> p.copy(endlessBestApex = maxOf(p.endlessBestApex, bestFloor))
        }

        val nextFloor = finishedFloor + 1
        val nextScore = EndlessAndGodhoodEngine.computeEndlessScore(bestFloor, p)
        val nextAffixes = EndlessAndGodhoodEngine.rollAffixesForFloor(nextFloor, e.activeAffixes)
        val isBossClear = EndlessAndGodhoodEngine.isBossFloor(finishedFloor)
        val choices = if (isBossClear) EndlessAndGodhoodEngine.rollBlessingChoices(e.blessings) else emptyList()

        e = e.copy(
            currentFloor = nextFloor,
            bestFloorThisRun = bestFloor,
            abyssScore = nextScore,
            activeAffixes = nextAffixes,
            pendingBlessingChoices = choices,
            restShopAvailable = isBossClear,
            restHealedThisFloor = false,
            restForgedThisFloor = false,
            eventExploredThisFloor = false,
            foresightFloorsLeft = (e.foresightFloorsLeft - 1).coerceAtLeast(0),
            xiaobaiAssistFloors = (e.xiaobaiAssistFloors - 1).coerceAtLeast(0),
            bijiRegenFloors = (e.bijiRegenFloors - 1).coerceAtLeast(0),
            affixImmuneFloors = (e.affixImmuneFloors - 1).coerceAtLeast(0),
            bloodyMaryFloors = (e.bloodyMaryFloors - 1).coerceAtLeast(0),
            nineTreasureScrollFloors = (e.nineTreasureScrollFloors - 1).coerceAtLeast(0),
            asuraTempSwordFloors = (e.asuraTempSwordFloors - 1).coerceAtLeast(0)
        )

        storage.saveEndlessRun(p, e)
        if (isBossClear || finishedFloor % 5 == 0) {
            submitEndlessEntryAsync(p, e, bestFloor)
        }

        val winMsg = "斩破第 $finishedFloor 层【${enemy.template.name}】！+$goldEarned 金币 · +$heritageGain 底蕴，进军第 $nextFloor 层！"
        _uiState.update {
            it.copy(
                player = p,
                endlessRun = e,
                combatEnemy = null,
                pendingCombatBonusGold = 0,
                combatLogs = (it.combatLogs + winMsg).takeLast(8),
                lastBannerNotice = winMsg,
                screen = if (isBossClear) GameScreen.ENDLESS_BLESSING else GameScreen.ENDLESS_HUB
            )
        }
    }

    fun selectEndlessBlessing(blessing: AbyssBlessing) {
        val state = _uiState.value
        if (state.screen != GameScreen.ENDLESS_BLESSING) return
        audio.playLevelUp()
        val updatedE = state.endlessRun.copy(
            blessings = state.endlessRun.blessings + blessing,
            pendingBlessingChoices = emptyList(),
            restShopAvailable = true
        )
        val msg = "已领悟深渊赐福【${blessing.name}】！${blessing.desc}"
        storage.saveEndlessRun(state.player, updatedE)
        _uiState.update {
            it.copy(
                endlessRun = updatedE,
                combatLogs = (it.combatLogs + msg).takeLast(8),
                lastBannerNotice = msg,
                screen = GameScreen.ENDLESS_HUB
            )
        }
    }

    fun endlessRestHeal() {
        val state = _uiState.value
        val e = state.endlessRun
        if (!e.active || !e.restShopAvailable || e.restHealedThisFloor) return
        audio.playSpringHeal()
        var p = state.player.copy(backlashPenaltyPct = 0f)
        val stats = CombatEngine.computeDerivedStats(p, state.talents, endless = e)
        p = p.copy(
            hp = (p.hp + (stats.maxHp * 0.65f).roundToInt()).coerceAtMost(stats.maxHp),
            mp = (p.mp + (stats.maxMp * 0.65f).roundToInt()).coerceAtMost(stats.maxMp)
        )
        val updatedE = e.copy(restHealedThisFloor = true)
        storage.saveEndlessRun(p, updatedE)
        _uiState.update {
            it.copy(
                player = p,
                endlessRun = updatedE,
                combatLogs = (it.combatLogs + "圣泉沐浴回复 65% 生命与魂力，并清除反噬暗伤！").takeLast(8)
            )
        }
    }

    fun endlessReforgeTool() {
        val state = _uiState.value
        val e = state.endlessRun
        if (!e.active || !e.restShopAvailable || e.restForgedThisFloor) return
        audio.playRingForge()
        val newTool = state.player.spiritTool?.let { EndlessAndGodhoodEngine.reforgeSpiritTool(it) }
            ?: EndlessAndGodhoodEngine.generateSpiritTool(e.currentFloor, ToolRarity.EPIC)
        val p = state.player.copy(spiritTool = newTool)
        val updatedE = e.copy(restForgedThisFloor = true)
        val msg = "神匠重铸完成！魂导器升阶为 [${newTool.rarity.displayName}] ${newTool.name} +${newTool.enhanceLv}！"
        storage.saveEndlessRun(p, updatedE)
        _uiState.update {
            it.copy(
                player = p,
                endlessRun = updatedE,
                combatLogs = (it.combatLogs + msg).takeLast(8)
            )
        }
    }

    fun endlessUpgradeRings() {
        val state = _uiState.value
        val p = state.player
        if (!state.endlessRun.active || p.heritageYears < 300 || p.activeRings.isEmpty()) {
            audio.playFail()
            return
        }
        audio.playRingForge()
        val boosted = upgradeActiveRingsYears(p.copy(heritageYears = p.heritageYears - 300), boostPct = 0.05f, maxGainPerRing = 1_500)
        storage.saveEndlessRun(boosted, state.endlessRun)
        _uiState.update {
            it.copy(
                player = boosted,
                combatLogs = (it.combatLogs + "消耗 300 年底蕴温养全环年限 +5%（单环上限 +1,500 年）！").takeLast(8)
            )
        }
    }

    fun abandonEndlessAndSubmit() {
        val state = _uiState.value
        val e = state.endlessRun
        if (!e.active) return
        val floorCleared = e.bestFloorThisRun.coerceAtLeast(e.currentFloor - 1).coerceAtLeast(1)
        val bestP = when (e.modeType) {
            EndlessModeType.ROGUELIKE_CLIMB -> state.player.copy(endlessBestClimb = maxOf(state.player.endlessBestClimb, floorCleared))
            EndlessModeType.GOD_KING_APEX -> state.player.copy(endlessBestApex = maxOf(state.player.endlessBestApex, floorCleared))
        }
        storage.clearEndlessRun()
        val targetBoard = e.modeType
        _uiState.update {
            it.copy(
                player = bestP,
                endlessRun = EndlessRunState(),
                hasEndlessRun = false,
                leaderboardBoard = targetBoard,
                leaderboardReturnScreen = GameScreen.TITLE,
                screen = GameScreen.LEADERBOARD,
                leaderboardLoading = true
            )
        }
        viewModelScope.launch {
            val entry = buildLeaderboardEntry(bestP, e, floorCleared, state.leaderboardNickname)
            val subRes = leaderboardRepo.submitScore(entry)
            _uiState.update {
                it.copy(
                    leaderboardEntries = subRes.entries,
                    leaderboardOnline = subRes.syncedOnline,
                    leaderboardLoading = false,
                    leaderboardStatusNote = subRes.message,
                    leaderboardPendingCount = leaderboardRepo.pendingCount()
                )
            }
        }
    }

    fun openLeaderboard(board: EndlessModeType? = null, returnTo: GameScreen? = null) {
        audio.playUiTap()
        val st = _uiState.value
        val chosenBoard = board ?: st.leaderboardBoard
        val retScreen = returnTo ?: st.screen
        _uiState.update {
            it.copy(
                leaderboardBoard = chosenBoard,
                leaderboardReturnScreen = retScreen,
                leaderboardEntries = leaderboardRepo.loadCachedTop50(chosenBoard),
                leaderboardLoading = true,
                screen = GameScreen.LEADERBOARD
            )
        }
        refreshLeaderboard()
    }

    fun selectLeaderboardBoard(board: EndlessModeType) {
        audio.playUiTap()
        _uiState.update {
            it.copy(
                leaderboardBoard = board,
                leaderboardEntries = leaderboardRepo.loadCachedTop50(board),
                leaderboardLoading = true
            )
        }
        refreshLeaderboard()
    }

    fun refreshLeaderboard() {
        val board = _uiState.value.leaderboardBoard
        _uiState.update { it.copy(leaderboardLoading = true) }
        viewModelScope.launch {
            val res = leaderboardRepo.fetchTop50(board)
            _uiState.update {
                it.copy(
                    leaderboardEntries = res.entries,
                    leaderboardOnline = res.isOnline,
                    leaderboardLoading = false,
                    leaderboardStatusNote = res.statusNote,
                    leaderboardPendingCount = leaderboardRepo.pendingCount()
                )
            }
        }
    }

    fun updateLeaderboardNickname(raw: String) {
        val saved = leaderboardRepo.saveNickname(raw)
        audio.playUiTap()
        _uiState.update { it.copy(leaderboardNickname = saved) }
        if (_uiState.value.endlessRun.active) {
            submitCurrentEndlessToLeaderboard(saved)
        }
    }

    fun submitCurrentEndlessToLeaderboard(customNickname: String? = null) {
        val st = _uiState.value
        val e = st.endlessRun
        if (!e.active) return
        val nick = if (customNickname != null) leaderboardRepo.saveNickname(customNickname) else st.leaderboardNickname
        val floorCleared = e.bestFloorThisRun.coerceAtLeast(e.currentFloor).coerceAtLeast(1)
        _uiState.update { it.copy(leaderboardNickname = nick, leaderboardStatusNote = "正在提交战绩...") }
        viewModelScope.launch {
            val entry = buildLeaderboardEntry(st.player, e, floorCleared, nick)
            val subRes = leaderboardRepo.submitScore(entry)
            _uiState.update {
                it.copy(
                    leaderboardBoard = e.modeType,
                    leaderboardEntries = subRes.entries,
                    leaderboardOnline = subRes.syncedOnline,
                    leaderboardStatusNote = subRes.message,
                    leaderboardPendingCount = leaderboardRepo.pendingCount(),
                    combatLogs = (it.combatLogs + subRes.message).takeLast(8)
                )
            }
        }
    }

    fun returnFromLeaderboard() {
        audio.playUiTap()
        val st = _uiState.value
        val target = when (st.leaderboardReturnScreen) {
            GameScreen.ENDLESS_HUB -> if (st.endlessRun.active) GameScreen.ENDLESS_HUB else GameScreen.TITLE
            else -> st.leaderboardReturnScreen
        }
        _uiState.update { it.copy(screen = target) }
    }

    private fun buildLeaderboardEntry(
        player: PlayerState,
        endless: EndlessRunState,
        maxFloor: Int,
        nickname: String
    ): LeaderboardEntry {
        val soulName = GameData.soulById(player.activeSoulId).name
        val godTitle = if (player.godhood.unlocked) player.godhood.primaryPosition.displayName else ""
        return LeaderboardEntry(
            playerId = _uiState.value.leaderboardLocalPlayerId.ifBlank { leaderboardRepo.getOrCreatePlayerId() },
            boardType = endless.modeType,
            nickname = nickname,
            martialSoul = soulName,
            godTitle = godTitle,
            level = player.level,
            maxFloor = maxFloor,
            score = EndlessAndGodhoodEngine.computeEndlessScore(maxFloor, player),
            ringSummary = EndlessAndGodhoodEngine.buildRingSummary(player)
        )
    }

    private fun submitEndlessEntryAsync(player: PlayerState, endless: EndlessRunState, floorCleared: Int) {
        val nick = _uiState.value.leaderboardNickname
        viewModelScope.launch {
            val entry = buildLeaderboardEntry(player, endless, floorCleared, nick)
            leaderboardRepo.submitScore(entry)
            _uiState.update { it.copy(leaderboardPendingCount = leaderboardRepo.pendingCount()) }
        }
    }

    fun exportSaveCode(): String {
        val s = _uiState.value
        return storage.exportSaveCode(if (s.hasSavedRun) s.player else null, s.talents)
    }

    fun importSaveCode(code: String): Boolean {
        cancelEnemyTurnJob()
        val result = storage.importSaveCode(code) ?: return false
        val (p, t) = result
        audio.setCombatTension(false, false)
        audio.playLevelUp()
        val rawSafeP = p?.copy(currentStageIndex = p.currentStageIndex.coerceIn(0, GameData.dungeonStages.lastIndex))
        val safeP = if (rawSafeP != null) {
            val derived = CombatEngine.computeDerivedStats(rawSafeP, t)
            rawSafeP.copy(
                hp = rawSafeP.hp.coerceIn(1, derived.maxHp),
                mp = rawSafeP.mp.coerceIn(0, derived.maxMp)
            )
        } else null
        _uiState.update {
            it.copy(
                talents = t,
                player = safeP ?: PlayerState(),
                hasSavedRun = safeP != null,
                dungeonNodes = if (safeP != null) GameData.generateDungeonFloor(safeP.currentStageIndex) else emptyList(),
                currentNodeId = null,
                combatEnemy = null,
                pendingRingDrop = null,
                activeEvent = null,
                eventOutcomeText = null,
                huntingTargets = emptyList(),
                shatterBuffTurns = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                pendingCombatBonusGold = 0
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
        intensity: Float = 1f,
        soulId: String = "",
        skillLabel: String = ""
    ) {
        val evt = VfxBurstEvent(
            id = vfxSeq++,
            kind = kind,
            element = element,
            ringSlotIndex = ringSlotIndex,
            ringTier = ringTier,
            toEnemy = toEnemy,
            intensity = intensity,
            soulId = soulId,
            skillLabel = skillLabel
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
