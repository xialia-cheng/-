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
    val audioStyle: AudioStyle = AudioStyle.SYMPHONIC_CINEMATIC,
    val updateState: AppUpdateUiState = AppUpdateUiState(),
    val hasSavedRun: Boolean = false,
    val talents: ReincarnationTalents = ReincarnationTalents(),
    val player: PlayerState = PlayerState(),
    val dungeonNodes: List<DungeonNode> = emptyList(),
    val currentNodeId: String? = null,
    val combatEnemy: CombatEnemy? = null,
    val isPlayerTurn: Boolean = true,
    val shatterBuffTurns: Int = 0,
    val shatterCooldown: Int = 0,
    val shatteredRingSlots: Set<Int> = emptySet(),
    val signatureArtCooldown: Int = 0,
    val luanPiFengStacks: Int = 0,
    val evasionBoostTurns: Int = 0,
    val avatarTurns: Int = 0,
    val avatarRingTier: RingTier? = null,
    val armorCheatDeathUsed: Boolean = false,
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
    val isDualGodTrialCombat: Boolean = false,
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
    private var leaderboardFetchJob: Job? = null
    private var leaderboardSubmitJob: Job? = null

    init {
        val loadedTalents = storage.loadTalents()
        val hasRun = storage.hasActiveRun()
        val hasEndless = storage.hasActiveEndlessRun()
        val loadedPlayer = storage.loadPlayer()
        val storedAudio = storage.loadAudioSettings()
        val restoredStyle = runCatching { AudioStyle.valueOf(storedAudio.styleName) }
            .getOrDefault(AudioStyle.SYMPHONIC_CINEMATIC)
        val installedVersion = AppUpdateManager.getInstalledVersionName(appContext)
        val savedNick = leaderboardRepo.getSavedNickname()
        val localPid = leaderboardRepo.getOrCreatePlayerId()
        val cachedTop = leaderboardRepo.loadCachedTop50(EndlessModeType.ROGUELIKE_CLIMB)

        // Set isMuted BEFORE isBgmEnabled so cold-start muted sessions never briefly start BGM
        audio.bgmVolume = storedAudio.bgmVolume
        audio.sfxVolume = storedAudio.sfxVolume
        audio.audioStyle = restoredStyle
        audio.isMuted = storedAudio.isMuted
        audio.isBgmEnabled = storedAudio.isBgmEnabled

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
                        val isBoss = st.isGodTrialCombat || st.isDualGodTrialCombat || (st.combatEnemy?.template?.isBoss == true)
                        if (isBoss) BgmMood.BOSS_EPIC else BgmMood.COMBAT
                    }
                    GameScreen.GOD_TRIAL_SELECT, GameScreen.DIVINE_REALM, GameScreen.ENDLESS_BLESSING -> BgmMood.BOSS_EPIC
                    else -> BgmMood.EXPLORE
                }
                audio.setBgmMood(mood)
            }
        }
        if (!storedAudio.isMuted && storedAudio.isBgmEnabled) {
            audio.startBgm()
        }
        // Silent background auto-update check on launch
        checkForAppUpdates(silent = true)
    }

    override fun onCleared() {
        super.onCleared()
        enemyTurnJob?.cancel()
        updateJob?.cancel()
        leaderboardFetchJob?.cancel()
        leaderboardSubmitJob?.cancel()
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

    fun onAudioBecomingNoisy() {
        audio.onBecomingNoisy()
    }

    private fun cancelEnemyTurnJob() {
        enemyTurnJob?.cancel()
        enemyTurnJob = null
    }

    private fun resetGodhoodCombatState(g: GodhoodState): GodhoodState {
        if (!g.unlocked) return g
        return g.copy(
            divinePower = max(g.divinePower, 45),
            positionSwapCooldown = 0,
            divineSkillCooldown = 0,
            artifactSkillCooldown = 0,
            activeDomainPosition = null,
            domainTurnsLeft = 0,
            artifactSkillCounter = 0
        )
    }

    private fun normalizePlayerOnCombatExit(
        p: PlayerState,
        talents: ReincarnationTalents = _uiState.value.talents,
        endless: EndlessRunState? = if (_uiState.value.endlessRun.active) _uiState.value.endlessRun else null,
        avatarWasActive: Boolean = _uiState.value.avatarTurns > 0
    ): PlayerState {
        val clearedGod = if (p.godhood.unlocked) {
            p.godhood.copy(
                positionSwapCooldown = 0,
                divineSkillCooldown = 0,
                artifactSkillCooldown = 0,
                activeDomainPosition = null,
                domainTurnsLeft = 0,
                artifactSkillCounter = 0
            )
        } else p.godhood
        val basePlayer = p.copy(shield = 0, godhood = clearedGod)
        val nonAvatarStats = CombatEngine.computeDerivedStats(basePlayer, talents, endless = endless, avatarActive = false)
        val scaledHp = if (avatarWasActive && p.hp > 0) {
            val avStats = CombatEngine.computeDerivedStats(basePlayer, talents, endless = endless, avatarActive = true)
            (p.hp.toFloat() * nonAvatarStats.maxHp / avStats.maxHp.coerceAtLeast(1))
                .roundToInt()
                .coerceIn(1, nonAvatarStats.maxHp)
        } else {
            if (p.hp <= 0) 0 else p.hp.coerceIn(1, nonAvatarStats.maxHp)
        }
        val clampedMp = p.mp.coerceIn(0, nonAvatarStats.maxMp)
        return basePlayer.copy(hp = scaledHp, mp = clampedMp)
    }

    private fun hasDivineArmor(player: PlayerState, armor: DivineArmor): Boolean {
        val g = player.godhood
        return g.unlocked && (g.divineArmor == armor || g.secondaryDivineArmor == armor)
    }

    private fun persistCurrentMode(
        player: PlayerState,
        talents: ReincarnationTalents = _uiState.value.talents,
        endless: EndlessRunState = _uiState.value.endlessRun
    ) {
        if (endless.active) {
            storage.saveEndlessRun(player, endless)
            storage.saveAll(if (storage.hasActiveRun()) storage.loadPlayer() else null, talents)
        } else {
            storage.saveAll(player, talents)
        }
    }

    private fun grantPlayerShield(
        player: PlayerState,
        stats: DerivedStats,
        rawAmount: Int,
        endless: EndlessRunState = _uiState.value.endlessRun,
        isAvatar: Boolean = false
    ): Pair<PlayerState, Int> {
        val ruleMult = 1f + endless.godRuleHealShieldBonus
        val affixMult = if (endless.active && endless.affixImmuneFloors <= 0 && AbyssAffix.SHIELD_DECAY in endless.activeAffixes) 0.80f else 1f
        val gained = (rawAmount * ruleMult * affixMult).roundToInt().coerceAtLeast(0)
        val capRatio = if (player.activeSoulId == "titan_ape" || isAvatar) 0.52f else 0.45f
        val cap = (stats.maxHp * capRatio).roundToInt().coerceAtLeast(1)
        val newShield = (player.shield + gained).coerceAtMost(maxOf(player.shield, cap))
        val added = (newShield - player.shield).coerceAtLeast(0)
        return player.copy(shield = newShield) to added
    }

    private fun healPlayer(
        player: PlayerState,
        stats: DerivedStats,
        rawHp: Int,
        endless: EndlessRunState = _uiState.value.endlessRun
    ): Pair<PlayerState, Int> {
        val formMult = if (GameData.soulById(player.activeSoulId).form == SoulForm.PLANT) 1.12f else 1f
        val vitalMult = if (SynergyId.VITAL_SPRING in stats.activeSynergies) 1.30f else 1f
        val ruleMult = 1f + endless.godRuleHealShieldBonus
        val affixMult = if (endless.active && endless.affixImmuneFloors <= 0 && AbyssAffix.HEAL_REDUCED in endless.activeAffixes) 0.75f else 1f
        val gain = (rawHp * formMult * vitalMult * ruleMult * affixMult).roundToInt().coerceAtLeast(0)
        val startHp = player.hp.coerceAtMost(stats.maxHp)
        val newHp = (startHp + gain).coerceIn(startHp, stats.maxHp)
        val actual = (newHp - startHp).coerceAtLeast(0)
        var outPlayer = player.copy(hp = newHp)
        // Life Armor passive: 80% of overheal converts into shield (cap 40% maxHp)
        val overheal = (gain - actual).coerceAtLeast(0)
        if (overheal > 0 && hasDivineArmor(outPlayer, DivineArmor.LIFE_ARMOR)) {
            val shieldFromOverheal = (overheal * 0.80f).roundToInt().coerceAtLeast(1)
            val lifeCap = (stats.maxHp * 0.40f).roundToInt().coerceAtLeast(1)
            val nextSh = (outPlayer.shield + shieldFromOverheal).coerceAtMost(maxOf(outPlayer.shield, lifeCap))
            outPlayer = outPlayer.copy(shield = nextSh)
        }
        return outPlayer to actual
    }

    private fun equipBoneWithInheritance(player: PlayerState, newBone: SpiritBone): Pair<PlayerState, String> {
        val existing = player.bones[newBone.slot]
        val newBase = CraftsmanAndGearEngine.boneBasePowerScore(newBone)
        val oldBase = existing?.let { CraftsmanAndGearEngine.boneBasePowerScore(it) } ?: -1
        return if (existing == null || newBase > oldBase) {
            val inherited = CraftsmanAndGearEngine.inheritBoneEnhancement(newBone, existing)
            val updated = player.copy(bones = player.bones + (inherited.slot to inherited))
            val inheritNote = if (existing != null && inherited.enhanceLevel > 0) "（无损继承+${inherited.enhanceLevel}）" else ""
            updated to "吸收装备魂骨【${inherited.name}】$inheritNote！"
        } else {
            val goldGain = 120 + (newBone.years / 250).coerceIn(40, 480)
            val heritageGain = (newBone.years * 0.08f).roundToInt().coerceIn(80, 3500)
            val updated = player.copy(
                gold = player.gold + goldGain,
                heritageYears = player.heritageYears + heritageGain
            )
            updated to "已有更高+0基础魂骨【${existing.name}】，新魂骨炼化为 +$goldGain 金币与 +$heritageGain 年底蕴！"
        }
    }

    private fun equipSoulGuideWithInheritance(
        player: PlayerState,
        newGuide: SoulGuide,
        dismantleRefund: Int = 60 + newGuide.grade * 30
    ): Pair<PlayerState, String> {
        val existing = player.soulGuides[newGuide.slot]
        val newBase = CraftsmanAndGearEngine.soulGuideBasePowerScore(newGuide)
        val oldBase = existing?.let { CraftsmanAndGearEngine.soulGuideBasePowerScore(it) } ?: -1
        return if (existing == null || newBase >= oldBase) {
            val inherited = CraftsmanAndGearEngine.inheritSoulGuideEnhancement(newGuide, existing)
            val updated = player.copy(soulGuides = player.soulGuides + (inherited.slot to inherited))
            val inheritNote = if (existing != null && inherited.enhanceLevel > 0) "（无损继承+${inherited.enhanceLevel}）" else ""
            updated to "穿戴【${inherited.quality.displayName}·${inherited.name}】$inheritNote！"
        } else {
            val updated = player.copy(gold = player.gold + dismantleRefund)
            updated to "已有更高+0基础魂导器【${existing.quality.displayName}·${existing.name}】，自动分解获得 +$dismantleRefund 金币！"
        }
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
        _uiState.update {
            if (screen == GameScreen.TITLE) {
                it.copy(
                    screen = screen,
                    lastBannerNotice = null,
                    hasSavedRun = storage.hasActiveRun(),
                    hasEndlessRun = storage.hasActiveEndlessRun()
                )
            } else {
                it.copy(screen = screen, lastBannerNotice = null)
            }
        }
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
        val hasEndless = storage.hasActiveEndlessRun()
        _uiState.update {
            it.copy(
                player = clampedPlayer,
                hasSavedRun = true,
                hasEndlessRun = hasEndless,
                endlessRun = EndlessRunState(),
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
                avatarTurns = 0,
                avatarRingTier = null,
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
        val hasEndless = storage.hasActiveEndlessRun()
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
                talents = talents,
                hasSavedRun = true,
                hasEndlessRun = hasEndless,
                endlessRun = EndlessRunState(),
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
                avatarTurns = 0,
                avatarRingTier = null,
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
        persistCurrentMode(p, state.talents, state.endlessRun)
        _uiState.update { it.copy(player = p, lastBannerNotice = notice, screen = GameScreen.DUNGEON_HUB) }
    }

    private fun upgradeActiveRingsYears(
        p: PlayerState,
        boostPct: Float = 0f,
        flatYears: Int = 0,
        maxGainPerRing: Int = Int.MAX_VALUE,
        lowestOnly: Boolean = false
    ): PlayerState {
        val baseList = if (p.usingTwinSoul && p.twinSoulId != null) p.twinRings else p.rings
        val mutableCandidates = baseList.indices.filter { !baseList[it].isGodRing && baseList[it].years < 1_500_000 }
        if (mutableCandidates.isEmpty()) return p
        val activeSoul = GameData.soulById(p.activeSoulId)
        val usedNames = p.ownedSkillBaseNames.toMutableSet()
        val targetIndex = if (lowestOnly) {
            mutableCandidates.minByOrNull { baseList[it].years } ?: mutableCandidates.first()
        } else -1
        val upgraded = baseList.mapIndexed { idx, r ->
            if (r.isGodRing || r.years >= 1_500_000) return@mapIndexed r
            if (lowestOnly && idx != targetIndex) return@mapIndexed r
            val rawGain = if (flatYears > 0) flatYears else (r.years * boostPct).roundToInt().coerceAtLeast(1)
            val clampedGain = rawGain.coerceAtMost(maxGainPerRing)
            val newYears = (r.years + clampedGain).coerceAtMost(1_500_000)
            val updatedPrimary = if (r.slotIndex == 6) {
                GameEventsAndSkills.createMartialSoulAvatarSkill(activeSoul.element, newYears, activeSoul.name)
            } else {
                GameEventsAndSkills.refreshSkillForRingYears(r.skill, newYears, r.slotIndex, false)
            }
            usedNames += updatedPrimary.baseName
            val updatedBonus = r.bonusSkill?.let {
                GameEventsAndSkills.refreshSkillForRingYears(it, newYears, r.slotIndex, true)
            }
            updatedBonus?.let { usedNames += it.baseName }
            GameEventsAndSkills.ensureDualSkillForRing(
                ring = r.copy(
                    years = newYears,
                    element = if (r.slotIndex == 6) activeSoul.element else r.element,
                    skill = updatedPrimary,
                    bonusSkill = updatedBonus
                ),
                excludeBaseNames = usedNames,
                activeSoulElement = activeSoul.element,
                activeSoulName = activeSoul.name
            ).also { res ->
                res.bonusSkill?.let { usedNames += it.baseName }
            }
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
        dualGodTrial: Boolean = false,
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
            else -> audio.playEncounterStart(isBoss = boss || godTrial || dualGodTrial)
        }
        val basePlayer = state.player.copy(
            shield = 0,
            godhood = resetGodhoodCombatState(state.player.godhood)
        )
        val soul = GameData.soulById(basePlayer.activeSoulId)
        val derived = CombatEngine.computeDerivedStats(basePlayer, state.talents)
        val angelPct = if (soul.id == "six_winged_angel") 0.12f else 0f
        val seaArmorPct = if (hasDivineArmor(basePlayer, DivineArmor.SEA_GOD_ARMOR)) 0.18f else 0f
        val openingPct = angelPct + seaArmorPct + derived.openingShieldPct
        val rawStarting = (derived.maxHp * openingPct * (1f + derived.shieldBoostPct)).roundToInt()
        val (combatPlayer, startingShield) = if (rawStarting > 0) {
            grantPlayerShield(basePlayer, derived, rawStarting, state.endlessRun)
        } else basePlayer to 0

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
                val shieldTitle = when {
                    seaArmorPct > 0f -> "海神神装·沧澜水壁"
                    angelPct > 0f -> "天使神辉"
                    else -> "金身罡气"
                }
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
                shatterCooldown = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                avatarTurns = 0,
                avatarRingTier = null,
                armorCheatDeathUsed = false,
                pendingCombatBonusGold = bonusGold,
                isGodTrialCombat = godTrial,
                isDualGodTrialCombat = dualGodTrial,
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
        if (state.player.godhood.primaryLocked && state.player.godhood.primaryPosition != path.toGodPosition()) return
        val nextTrial = (state.player.godTrialStage + 1).coerceIn(1, 9)
        val lockedPos = path.toGodPosition()
        val p = state.player.copy(
            godTrialPath = path,
            godhood = state.player.godhood.copy(
                primaryPosition = lockedPos,
                primaryLocked = true,
                unlockedPositions = state.player.godhood.unlockedPositions + lockedPos
            )
        )
        val template = GameData.godTrialBoss(path, nextTrial)
        val enemy = CombatEngine.spawnEnemy(
            template = template,
            playerLevel = max(95, p.level),
            stageIndex = GameData.dungeonStages.lastIndex,
            difficulty = p.difficulty
        )
        storage.saveAll(p, state.talents)
        _uiState.update { it.copy(player = p) }
        startCombat(null, elite = true, boss = true, customEnemy = enemy, godTrial = true, audioMode = "GOD_TRIAL")
    }

    private fun applyDamageToEnemy(
        enemy: CombatEnemy,
        rawDmg: Int,
        ringTier: RingTier? = null,
        extraShieldBreakMult: Float = 1f,
        ignoreShield: Boolean = false
    ): Pair<CombatEnemy, Int> {
        val state = _uiState.value
        val (outMult, _) = EndlessAndGodhoodEngine.planarSuppressionMultipliers(state.player, enemy)
        val endlessMult = if (state.endlessRun.active && state.endlessRun.asuraTempSwordFloors > 0) 1.10f else 1f
        val executeMult = if (state.player.godhood.unlocked &&
            state.player.godhood.activeDomainPosition == GodPosition.ASURA_GOD &&
            enemy.hp < enemy.maxHp * 0.40f
        ) 1.25f else 1f
        val vulnMult = if (enemy.vulnerableTurns > 0) 1.18f else 1f
        val rakshasaArmorMult = if (hasDivineArmor(state.player, DivineArmor.RAKSHASA_ARMOR) && enemy.status.poisonStacks > 0) {
            1f + (enemy.status.poisonStacks * 0.05f).coerceAtMost(0.35f)
        } else 1f
        val suppressShield = ignoreShield || (state.player.godhood.unlocked &&
            state.player.godhood.activeDomainPosition == GodPosition.ASURA_GOD)
        var remaining = (rawDmg * outMult * endlessMult * executeMult * vulnMult * rakshasaArmorMult)
            .roundToInt()
            .coerceAtLeast(1)
        var newShield = enemy.shield
        var totalDealt = 0
        if (newShield > 0 && !suppressShield) {
            val tierBreak = when (ringTier) {
                RingTier.GOD_RING -> 1.75f
                RingTier.MILLION_YEAR -> 1.50f
                else -> 1f
            }
            val shieldMult = tierBreak * extraShieldBreakMult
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

    /** Destruction Divine Armor passive: critical hits unleash 65% ATK true purple lightning damage. */
    private fun applyDestructionCritProc(
        player: PlayerState,
        stats: DerivedStats,
        enemy: CombatEnemy,
        didCrit: Boolean
    ): Pair<CombatEnemy, Int> {
        if (!didCrit || enemy.hp <= 0 || !hasDivineArmor(player, DivineArmor.DESTRUCTION_ARMOR)) {
            return enemy to 0
        }
        val trueBolt = (stats.atk * 0.65f).roundToInt().coerceAtLeast(18)
        val (eAfter, boltDealt) = applyDamageToEnemy(enemy, trueBolt, ignoreShield = true)
        emitPopup("毁灭神雷 -$boltDealt", isOnEnemy = true, isCrit = true, colorHex = 0xFFD066FF)
        appendLog("【毁灭神装 · 破灭雷殛】暴击引动紫霄真雷，穿透追加 $boltDealt 真实雷伤！")
        return eAfter to boltDealt
    }

    /** Endless Bloody Mary buff: 10% combat lifesteal on direct hits. */
    private fun applyBloodyMaryVamp(
        player: PlayerState,
        stats: DerivedStats,
        dealt: Int,
        endless: EndlessRunState
    ): PlayerState {
        if (!endless.active || endless.bloodyMaryFloors <= 0 || dealt <= 0) return player
        val vamp = (dealt * 0.10f).roundToInt().coerceAtLeast(4).coerceAtMost((stats.maxHp * 0.18f).roundToInt().coerceAtLeast(8))
        val (healedP, _) = healPlayer(player, stats, vamp, endless)
        return healedP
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
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = nextStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )

        val spdThresholdMet = stats.spd >= (enemy.spd * 0.9f).roundToInt()
        val spdCritBonus = (if (stats.spd > enemy.spd) 0.05f else 0f) +
            (if (soul.id == "swift_swallow" && spdThresholdMet) 0.10f else 0f)
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f
        val angelBonus = if (soul.id == "six_winged_angel") {
            if (enemy.template.element == ElementType.DARK || enemy.template.element == ElementType.POISON) 0.24f else 0.12f
        } else 0f
        val swallowFirstBonus = if (soul.id == "swift_swallow" && spdThresholdMet && enemy.turnCounter == 0) 0.15f else 0f
        val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
            atk = stats.atk,
            skillMultiplier = 1.0f,
            ringYears = 0,
            isSameElement = false,
            skillBonusPct = angelBonus + swallowFirstBonus,
            enemyDef = enemy.def,
            armorPenPct = (when {
                soul.id == "clear_sky_hammer" -> 0.18f
                soul.form == SoulForm.TOOL -> 0.12f
                else -> 0f
            }) + stats.extraArmorPen,
            enemyArmorShred = enemy.status.armorShredTurns > 0,
            critChance = stats.critChance + spdCritBonus + turn0Crit,
            critMult = stats.critMultiplier,
            affinityBonusPct = stats.elemAffinityBonus,
            enemyLevel = enemy.level
        )

        audio.playBasicAttack(soul.element, isCrit)

        val mpRegen = CombatEngine.basicAttackMpRegen(stats.maxMp, state.talents)
        var workingPlayer = player.copy(mp = (player.mp + mpRegen).coerceAtMost(stats.maxMp))
        var newStatus = enemy.status

        if (soul.id == "jade_phosphor_serpent") {
            newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 1).coerceAtMost(9))
        }

        val ext = player.externalBone
        if (ext != null && ext.vampPct > 0f) {
            val rawVamp = (rawDmg * ext.vampPct.coerceAtMost(0.22f)).roundToInt()
            if (rawVamp > 0) {
                val (hpP, _) = healPlayer(workingPlayer, stats, rawVamp, state.endlessRun)
                workingPlayer = hpP
            }
            if (ElementType.POISON in ext.elements) {
                newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 1).coerceAtMost(9))
            }
        }

        val asuraBreakBonus = if (player.godhood.unlocked && player.godhood.primaryPosition == GodPosition.ASURA_GOD) 0.35f else 0f
        var (damagedEnemy, dealt) = applyDamageToEnemy(
            enemy.copy(status = newStatus),
            rawDmg,
            extraShieldBreakMult = 1f + stats.shieldBreakBonus + asuraBreakBonus
        )
        val (eAfterBolt, _) = applyDestructionCritProc(workingPlayer, stats, damagedEnemy, isCrit)
        damagedEnemy = eAfterBolt
        workingPlayer = applyBloodyMaryVamp(workingPlayer, stats, dealt, state.endlessRun)
        if (nextStacks != state.luanPiFengStacks) {
            _uiState.update { it.copy(luanPiFengStacks = nextStacks) }
        }

        emitVfx(VfxKind.ELEMENT_STRIKE, soul.element, toEnemy = true, intensity = if (isCrit) 1.2f else 0.85f)
        emitPopup(if (isCrit) "暴击 -$dealt!" else "-$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = if (isCrit) 0xFFFFE082 else 0xFFFFFFFF)

        val soulTitle = if (player.isEvolved) soul.evolvedName else soul.name
        val stackNote = if (soul.id == "clear_sky_hammer") " [乱披风×$nextStacks]" else ""
        appendLog("催动【$soulTitle】平A突袭，斩出 $dealt 伤害${if (isCrit) "（要害暴击！）" else ""}$stackNote，回聚 $mpRegen 点魂力。")
        finalizePlayerAction(workingPlayer, damagedEnemy)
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
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = nextStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val mpCost = CombatEngine.innateSkillMpCost(stats.maxMp, stats.mpCostReduction)
        if (player.mp < mpCost) {
            audio.playFail()
            appendLog("经脉魂力不足！施展【${soul.innateSkillName}】需 $mpCost 魂力。")
            return
        }

        val hits = if (soul.id == "swift_swallow" || soul.id == "blue_lightning_dragon") 2 else 1
        val mult = if (hits == 2) 0.72f else 1.32f
        val spdThresholdMet = stats.spd >= (enemy.spd * 0.9f).roundToInt()
        val swallowCrit = if (soul.id == "swift_swallow" && spdThresholdMet) 0.10f else 0f
        val swallowFirstBonus = if (soul.id == "swift_swallow" && spdThresholdMet && enemy.turnCounter == 0) 0.15f else 0f
        val angelBonus = if (soul.id == "six_winged_angel") {
            if (enemy.template.element == ElementType.DARK || enemy.template.element == ElementType.POISON) 0.24f else 0.12f
        } else 0f
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f
        var totalDmg = 0
        var anyCrit = false
        repeat(hits) {
            val (hitDmg, crit) = CombatEngine.calculateSkillHitDamage(
                atk = stats.atk,
                skillMultiplier = mult,
                ringYears = 0,
                isSameElement = true,
                skillBonusPct = stats.skillDmgBonus + angelBonus + swallowFirstBonus,
                enemyDef = enemy.def,
                armorPenPct = (if (soul.id == "clear_sky_hammer") 0.22f else 0.06f) + stats.extraArmorPen,
                enemyArmorShred = enemy.status.armorShredTurns > 0,
                critChance = stats.critChance + (if (soul.id == "spirit_eyes") 0.12f else 0f) + swallowCrit + turn0Crit,
                critMult = stats.critMultiplier,
                affinityBonusPct = stats.elemAffinityBonus,
                enemyLevel = enemy.level
            )
            totalDmg += hitDmg
            if (crit) anyCrit = true
        }
        audio.playBasicAttack(soul.element, anyCrit)

        var workingPlayer = player.copy(mp = (player.mp - mpCost).coerceAtLeast(0))
        var newStatus = enemy.status
        var extra = ""
        when (soul.id) {
            "blue_silver_grass" -> {
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.ROOT, 0.35f)
                newStatus = ctrlSt
                if (ctrlTag != null) extra = ctrlTag
            }
            "titan_ape" -> {
                val (shP, sh) = grantPlayerShield(workingPlayer, stats, (stats.maxHp * 0.12f * (1f + stats.shieldBoostPct)).roundToInt(), state.endlessRun)
                workingPlayer = shP
                extra = " [+$sh 盾]"
            }
            "evil_phoenix" -> {
                newStatus = newStatus.copy(burnStacks = (newStatus.burnStacks + 1).coerceAtMost(6), burnAtkSnapshot = stats.baseNonBurstAtk)
                extra = " [灼烧]"
            }
            "ice_scorpion" -> {
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.FREEZE, 0.30f)
                newStatus = ctrlSt
                if (ctrlTag != null) extra = ctrlTag
            }
            "blue_lightning_dragon" -> {
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.STUN, 0.30f)
                newStatus = ctrlSt
                if (ctrlTag != null) extra = ctrlTag
            }
            "jade_phosphor_serpent" -> {
                newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 2).coerceAtMost(9))
                extra = " [剧毒×2]"
            }
            "six_winged_angel" -> {
                val (hpP, h) = healPlayer(workingPlayer, stats, (stats.maxHp * 0.08f).roundToInt(), state.endlessRun)
                workingPlayer = hpP
                extra = " [+$h 圣愈]"
            }
            "spirit_eyes" -> {
                newStatus = newStatus.copy(blindTurns = 1)
                extra = " [精神干扰]"
            }
            "clear_sky_hammer" -> { extra = " [乱披风×$nextStacks]" }
        }

        val asuraBreakBonus = if (player.godhood.unlocked && player.godhood.primaryPosition == GodPosition.ASURA_GOD) 0.35f else 0f
        val dragonBreakBonus = if (soul.id == "blue_lightning_dragon") 0.35f else 0f
        var (damagedEnemy, dealt) = applyDamageToEnemy(
            enemy.copy(status = newStatus),
            totalDmg,
            extraShieldBreakMult = 1f + stats.shieldBreakBonus + asuraBreakBonus + dragonBreakBonus
        )
        val (eAfterBolt, _) = applyDestructionCritProc(workingPlayer, stats, damagedEnemy, anyCrit)
        damagedEnemy = eAfterBolt
        workingPlayer = applyBloodyMaryVamp(workingPlayer, stats, dealt, state.endlessRun)
        if (nextStacks != state.luanPiFengStacks) {
            _uiState.update { it.copy(luanPiFengStacks = nextStacks) }
        }

        emitVfx(VfxKind.ELEMENT_STRIKE, soul.element, toEnemy = true, intensity = if (anyCrit) 1.3f else 1.0f)
        emitPopup(if (anyCrit) "暴击 -$dealt!" else "-$dealt", isOnEnemy = true, isCrit = anyCrit, colorHex = 0xFF80E5FF)
        appendLog("武魂本源觉醒！施展【${soul.innateSkillName}】打出 $dealt 伤害！$extra")
        finalizePlayerAction(workingPlayer, damagedEnemy)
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
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = nextStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )

        val isAvatarSkill = skill.effectType == SkillEffectType.MARTIAL_SOUL_AVATAR
        val mpCost = CombatEngine.finalRingMpCost(
            ring = ring,
            skill = skill,
            stats = stats,
            iceFireClashActive = SynergyId.ICE_FIRE_CLASH in stats.activeSynergies,
            isBonusSkill = isBonus,
            avatarActive = state.avatarTurns > 0,
            activeAffixes = if (state.endlessRun.active && state.endlessRun.affixImmuneFloors <= 0) state.endlessRun.activeAffixes else emptyList(),
            activeSoulElement = soul.element
        )
        if (player.mp < mpCost) {
            audio.playFail()
            appendLog("经脉魂力不足！释放【${skill.name}】需 $mpCost 魂力。")
            return
        }

        val isSameElement = skill.element == soul.element || ring.element == soul.element
        val extraArmorPen = (if (soul.id == "clear_sky_hammer") 0.18f else 0f) + stats.extraArmorPen
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f
        val asuraBreakBonus = if (player.godhood.unlocked && player.godhood.primaryPosition == GodPosition.ASURA_GOD) 0.35f else 0f
        val cdTurns = CombatEngine.ringSkillCooldown(tier = ring.tier, isBonusSkill = isBonus, isAvatarSkill = isAvatarSkill)

        // ==================== CANON 7TH RING: MARTIAL SOUL AVATAR ====================
        if (isAvatarSkill) {
            val (waveRaw, waveCrit) = CombatEngine.calculateSkillHitDamage(
                atk = stats.atk,
                skillMultiplier = 1.15f,
                ringYears = ring.years,
                isSameElement = true,
                skillBonusPct = stats.skillDmgBonus,
                enemyDef = enemy.def,
                armorPenPct = skill.armorPenPct + extraArmorPen,
                enemyArmorShred = enemy.status.armorShredTurns > 0,
                critChance = stats.critChance + turn0Crit,
                critMult = stats.critMultiplier,
                affinityBonusPct = stats.elemAffinityBonus,
                enemyLevel = enemy.level,
                isGodRing = ring.isGodRing
            )
            audio.playRingSkillCast(ring.tier, skill.element, true)
            val paidPlayer = player.copy(mp = (player.mp - mpCost).coerceAtLeast(0))
            val newStats = CombatEngine.computeDerivedStats(
                player = paidPlayer,
                talents = state.talents,
                shatterBuffTurns = state.shatterBuffTurns,
                luanPiFengStacks = nextStacks,
                evasionBoostTurns = state.evasionBoostTurns,
                endless = endlessOrNull,
                avatarActive = true
            )
            val scaledHp = (paidPlayer.hp.toFloat() * newStats.maxHp / stats.maxHp.coerceAtLeast(1))
                .roundToInt()
                .coerceIn(1, newStats.maxHp)
            val shieldPct = when (ring.tier) {
                RingTier.GOD_RING -> 0.34f
                RingTier.MILLION_YEAR -> 0.30f
                RingTier.HUNDRED_THOUSAND_YEAR -> 0.24f
                else -> 0.18f
            }
            val rawShield = (newStats.maxHp * shieldPct * (1f + newStats.shieldBoostPct)).roundToInt()
            val (shieldedPlayer, actualAdded) = grantPlayerShield(
                player = paidPlayer.copy(hp = scaledHp),
                stats = newStats,
                rawAmount = rawShield,
                endless = state.endlessRun,
                isAvatar = true
            )
            var (damagedEnemy, dealt) = applyDamageToEnemy(
                enemy,
                waveRaw,
                ring.tier,
                extraShieldBreakMult = 1.25f + stats.shieldBreakBonus + asuraBreakBonus
            )
            val (eAfterBolt, _) = applyDestructionCritProc(shieldedPlayer, newStats, damagedEnemy, waveCrit)
            damagedEnemy = eAfterBolt

            _uiState.update {
                it.copy(
                    luanPiFengStacks = nextStacks,
                    avatarTurns = 2,
                    avatarRingTier = ring.tier,
                    ringSkillCooldowns = if (cdTurns > 0) it.ringSkillCooldowns + (cdKey to cdTurns) else it.ringSkillCooldowns
                )
            }
            emitVfx(
                kind = VfxKind.RING_CAST_RISE,
                element = soul.element,
                ringSlotIndex = ring.slotIndex,
                ringTier = ring.tier,
                toEnemy = true,
                intensity = 1.75f,
                soulId = player.activeSoulId,
                skillLabel = "武魂真身"
            )
            emitPopup("武魂真身! +${actualAdded}盾", isOnEnemy = false, isCrit = true, colorHex = ring.tier.glowColor.value.toLong())
            emitPopup(if (waveCrit) "冲击暴击 -$dealt" else "震荡 -$dealt", isOnEnemy = true, isCrit = waveCrit, colorHex = 0xFFFFE082)
            val cdTag = if (cdTurns > 0) " [冷却${cdTurns}回合]" else ""
            appendLog("【第七魂环 · ${skill.name}】开启！真身降临震出 $dealt 冲击伤并凝结 $actualAdded 真身护盾，未来 2 回合全属性+50% · 同系耗蓝-15%！$cdTag")
            finalizePlayerAction(
                updatedPlayer = shieldedPlayer,
                updatedEnemy = damagedEnemy,
                justSetRingCdKey = if (cdTurns > 0) cdKey else null,
                justSetAvatar = true
            )
            return
        }

        // ==================== STANDARD & DUAL RING SKILLS ====================
        val spdThresholdMet = stats.spd >= (enemy.spd * 0.9f).roundToInt()
        var soulTraitDmgBonus = 0f
        if (soul.id == "ice_scorpion" && (enemy.status.frozenTurns > 0 || enemy.status.armorShredTurns > 0)) {
            soulTraitDmgBonus += 0.30f
        }
        if (soul.id == "six_winged_angel") {
            soulTraitDmgBonus += if (enemy.template.element == ElementType.DARK || enemy.template.element == ElementType.POISON) 0.24f else 0.12f
        }
        if (soul.id == "swift_swallow" && spdThresholdMet) {
            soulTraitDmgBonus += 0.15f
        }

        var totalDmg = 0
        var anyCrit = false
        val hits = skill.hitCount.coerceAtLeast(1)
        val swallowCritBonus = if (soul.id == "swift_swallow" && spdThresholdMet) 0.10f else 0f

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
                    (if (stats.spd > enemy.spd) 0.05f else 0f) + swallowCritBonus + turn0Crit,
                critMult = stats.critMultiplier,
                affinityBonusPct = stats.elemAffinityBonus,
                enemyLevel = enemy.level,
                isGodRing = ring.isGodRing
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
            // Pre-defense true damage based on ATK & skill multiplier
            val preDefTrueDmg = (stats.atk * skill.multiplier * hits * 0.16f).roundToInt().coerceAtLeast(10)
            totalDmg += preDefTrueDmg
            extraLog += " [冰火双极+${preDefTrueDmg}真伤]"
        }

        var workingPlayer = player.copy(mp = (player.mp - mpCost).coerceAtLeast(0))
        var newEnemyStatus = enemy.status

        val controlBonus = (if (soul.form == SoulForm.PLANT) 0.12f else 0f) +
            (if (soul.id == "blue_silver_grass") 0.15f else 0f)
        when (skill.effectType) {
            SkillEffectType.DRAIN_VAMP -> {
                val vitalBoost = if (SynergyId.VITAL_SPRING in stats.activeSynergies) 1.30f else 1f
                val maxVamp = minOf((totalDmg * 0.22f).roundToInt().coerceAtLeast(8), (stats.maxHp * 0.30f).roundToInt().coerceAtLeast(8))
                val rawHeal = (totalDmg * skill.healPct * vitalBoost).roundToInt().coerceIn(8, maxVamp)
                val (hpP, heal) = healPlayer(workingPlayer, stats, rawHeal, state.endlessRun)
                workingPlayer = hpP
                if (SynergyId.VITAL_SPRING in stats.activeSynergies) {
                    val mpPlus = max(8, (stats.maxMp * 0.06f).roundToInt())
                    workingPlayer = workingPlayer.copy(mp = (workingPlayer.mp + mpPlus).coerceAtMost(stats.maxMp))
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
                val rawShield = (stats.maxHp * skill.shieldPct * (1f + stats.shieldBoostPct)).roundToInt()
                val (shP, actualAdded) = grantPlayerShield(workingPlayer, stats, rawShield, state.endlessRun)
                workingPlayer = shP
                if (SynergyId.MAGMA_CRUSH in stats.activeSynergies && actualAdded > 0) {
                    val magma = (actualAdded * 0.35f).roundToInt().coerceAtLeast(4)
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
                emitPopup("+$actualAdded 盾", isOnEnemy = false, colorHex = 0xFFF29D38)
            }
            SkillEffectType.BURN_STRIKE -> {
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(
                        burnStacks = (newEnemyStatus.burnStacks + 2).coerceAtMost(8),
                        burnAtkSnapshot = stats.baseNonBurstAtk
                    )
                    extraLog += " [灼烧+2]"
                }
                if (SynergyId.WIND_FLAME in stats.activeSynergies && newEnemyStatus.burnStacks > 0 && Random.nextFloat() < 0.35f) {
                    val detonateCap = (stats.baseNonBurstAtk * 3.8f).roundToInt().coerceAtLeast(16)
                    val detonate = (stats.baseNonBurstAtk * 0.55f * newEnemyStatus.burnStacks * (1f + stats.dotDmgBonus))
                        .roundToInt()
                        .coerceAtMost(detonateCap)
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
                        poisonStacks = (newEnemyStatus.poisonStacks + 3).coerceAtMost(9),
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
                val rawShield = (stats.maxHp * skill.shieldPct * (1f + stats.shieldBoostPct)).roundToInt()
                val (shP, _) = grantPlayerShield(workingPlayer, stats, rawShield, state.endlessRun)
                val (hpP, _) = healPlayer(shP, stats, (stats.maxHp * skill.healPct).roundToInt(), state.endlessRun)
                workingPlayer = hpP
                if (Random.nextFloat() < skill.statusChance) {
                    newEnemyStatus = newEnemyStatus.copy(blindTurns = 1)
                    extraLog += " [致盲]"
                }
            }
            SkillEffectType.CURSE_SIPHON -> {
                val mpGain = max(10, (stats.maxMp * 0.05f).roundToInt())
                workingPlayer = workingPlayer.copy(mp = (workingPlayer.mp + mpGain).coerceAtMost(stats.maxMp))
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
                            burnAtkSnapshot = stats.baseNonBurstAtk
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

        if (skill.effectType != SkillEffectType.SHIELD_SLAM && skill.effectType != SkillEffectType.HOLY_PURIFY_STRIKE && skill.shieldPct > 0f) {
            val rawShield = (stats.maxHp * skill.shieldPct * (1f + stats.shieldBoostPct)).roundToInt()
            val (shP, _) = grantPlayerShield(workingPlayer, stats, rawShield, state.endlessRun)
            workingPlayer = shP
        }
        if (skill.effectType != SkillEffectType.DRAIN_VAMP && skill.effectType != SkillEffectType.HOLY_PURIFY_STRIKE && skill.healPct > 0f) {
            val (hpP, _) = healPlayer(workingPlayer, stats, (stats.maxHp * skill.healPct).roundToInt(), state.endlessRun)
            workingPlayer = hpP
        }

        if (skill.element == ElementType.GRASS && SynergyId.ROOT_GUARD in stats.activeSynergies) {
            val rawRootShield = (stats.maxHp * 0.08f * (1f + stats.shieldBoostPct)).roundToInt()
            val (shP, actualRoot) = grantPlayerShield(workingPlayer, stats, rawRootShield, state.endlessRun)
            workingPlayer = shP
            if (actualRoot > 0) extraLog += " [根深蒂固+${actualRoot}盾]"
        }

        player.externalBone?.let { ext ->
            if (ext.vampPct > 0f) {
                val rawExtVamp = (totalDmg * ext.vampPct.coerceAtMost(0.22f) * 0.6f).roundToInt()
                if (rawExtVamp > 0) {
                    val (hpP, _) = healPlayer(workingPlayer, stats, rawExtVamp, state.endlessRun)
                    workingPlayer = hpP
                }
            }
        }

        if (cdTurns > 0) {
            _uiState.update { it.copy(ringSkillCooldowns = it.ringSkillCooldowns + (cdKey to cdTurns)) }
        }

        var (updatedEnemy, dealt) = applyDamageToEnemy(
            enemy.copy(status = newEnemyStatus),
            totalDmg,
            ring.tier,
            extraShieldBreakMult = 1f + stats.shieldBreakBonus + asuraBreakBonus
        )
        val (eAfterBolt, _) = applyDestructionCritProc(workingPlayer, stats, updatedEnemy, anyCrit)
        updatedEnemy = eAfterBolt
        workingPlayer = applyBloodyMaryVamp(workingPlayer, stats, dealt, state.endlessRun)

        emitVfx(
            kind = VfxKind.RING_CAST_RISE,
            element = skill.element,
            ringSlotIndex = ring.slotIndex,
            ringTier = ring.tier,
            toEnemy = true,
            intensity = when {
                ring.tier == RingTier.GOD_RING -> 2.0f
                ring.tier == RingTier.MILLION_YEAR -> 1.85f
                ring.tier == RingTier.HUNDRED_THOUSAND_YEAR -> 1.55f
                anyCrit -> 1.35f
                else -> 1.05f
            },
            soulId = player.activeSoulId,
            skillLabel = skill.name,
            godPosition = ring.godPosition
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
        finalizePlayerAction(workingPlayer, updatedEnemy, justSetRingCdKey = if (cdTurns > 0) cdKey else null)
    }

    /** Alias kept for compatibility; delegates to active martial soul's unique signature art. */
    fun playerShatterRing() = playerUseSignatureArt()

    /**
     * Unique Martial Soul Signature Art:
     * - ONLY Clear Sky Hammer (昊天锤) can perform 大须弥炸环 (Ring Shatter, 1T CD, cannot shatter 10th God Ring)!
     * - The other 9 martial souls each unleash their own canon-faithful active ultimate with cooldown.
     */
    fun playerUseSignatureArt() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val player = state.player
        val enemy = state.combatEnemy
        val soul = GameData.soulById(player.activeSoulId)

        if (soul.canShatterRings) {
            if (state.shatterCooldown > 0) {
                audio.playSkillCooldownDenied()
                appendLog("【大须弥炸环】经脉回气中（还剩 ${state.shatterCooldown} 回合）！")
                return
            }
            // EXCLUSIVE TO CLEAR SKY HAMMER (昊天锤): 大须弥炸环 (10th Innate God Ring cannot be shattered)
            val available = player.activeRings.filter { !it.isGodRing && it.slotIndex !in state.shatteredRingSlots }
            val targetRing = available.maxByOrNull { it.years }
            if (targetRing == null) {
                audio.playFail()
                appendLog("尚无可震碎的凡界魂环！需至少拥有 1 枚未碎魂环方可施展【大须弥炸环】。")
                return
            }
            val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
            val preStats = CombatEngine.computeDerivedStats(
                player = player,
                talents = state.talents,
                shatterBuffTurns = 0,
                luanPiFengStacks = state.luanPiFengStacks,
                evasionBoostTurns = state.evasionBoostTurns,
                endless = endlessOrNull,
                avatarActive = state.avatarTurns > 0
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
                    shatterCooldown = 1,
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
            appendLog("【昊天锤 · 大须弥炸环】强行震碎第${targetRing.slotIndex + 1}环(${targetRing.tier.displayName})！轰出 $dealt 毁灭伤，2回合攻击+65%！")
            finalizePlayerAction(
                updatedPlayer = player,
                updatedEnemy = updatedEnemy,
                justSetShatter = true,
                justSetShatterCd = true,
                forceActiveSkill = true
            )
            return
        }

        // All other 9 Martial Souls use cooldown & MP gated canon signature arts
        if (state.signatureArtCooldown > 0) {
            audio.playSkillCooldownDenied()
            appendLog("【${soul.signatureArtName}】尚在冷却中（剩余 ${state.signatureArtCooldown} 回合）。")
            return
        }

        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = state.luanPiFengStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val sigMpCost = CombatEngine.signatureArtMpCost(soul, stats.maxMp, stats.mpCostReduction)
        if (player.mp < sigMpCost) {
            audio.playFail()
            appendLog("经脉魂力不足！施展【${soul.signatureArtName}】需 $sigMpCost 魂力。")
            return
        }

        val topYears = player.activeRings.maxOfOrNull { it.years } ?: 0
        var workingPlayer = player.copy(mp = (player.mp - sigMpCost).coerceAtLeast(0))
        val turn0Crit = if (enemy.turnCounter == 0) stats.firstStrikeCritBonus else 0f
        var newStatus = enemy.status
        var updatedEnemy = enemy
        var extraEvasionTurns = state.evasionBoostTurns
        var setEvasion = false

        audio.playSignatureArt(soul.id, RingTier.fromYears(topYears))
        var didAnyCrit = false
        var dealtSig = 0
        when (soul.id) {
            "blue_silver_grass" -> {
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.55f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.10f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus,
                    enemyLevel = enemy.level
                )
                didAnyCrit = isCrit
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.ROOT, 1.0f)
                newStatus = ctrlSt
                val (healedP, heal) = healPlayer(workingPlayer, stats, (stats.maxHp * 0.14f).roundToInt(), state.endlessRun)
                val mpGain = (stats.maxMp * 0.14f).roundToInt()
                workingPlayer = healedP.copy(mp = (healedP.mp + mpGain).coerceAtMost(stats.maxMp))
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.GRASS, toEnemy = true, intensity = 1.5f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("蓝银领域 -$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = 0xFF47D967)
                val ccNote = if (ctrlTag == " [免控抵御]") "（目标免控）" else "并定身敌人"
                appendLog("【蓝银领域 · 寄生缚杀】展开！消耗 $sigMpCost 魂力造成 $dealt 伤害$ccNote，回复 $heal 生命与 $mpGain 魂力！")
            }
            "titan_ape" -> {
                val rawShield = (stats.maxHp * 0.32f * (1f + stats.shieldBoostPct)).roundToInt()
                val (shieldP, addedSh) = grantPlayerShield(workingPlayer, stats, rawShield, state.endlessRun)
                workingPlayer = shieldP
                newStatus = newStatus.copy(armorShredTurns = 2)
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.85f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.25f + stats.extraArmorPen, true,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus,
                    enemyLevel = enemy.level
                )
                didAnyCrit = isCrit
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1.4f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.EARTH, toEnemy = true, intensity = 1.6f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("苍穹破 -$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = 0xFFFFB74D)
                appendLog("【泰坦苍穹破】凝结 $addedSh 点厚盾并重力砸出 $dealt 伤害，附加 2 回合破甲！")
            }
            "evil_phoenix" -> {
                val stacks = enemy.status.burnStacks
                val detonateCap = (stats.baseNonBurstAtk * 4.0f).roundToInt().coerceAtLeast(24)
                val detonateTrueDmg = if (stacks > 0) {
                    (stats.baseNonBurstAtk * 0.78f * stacks * 1.25f * (1f + stats.dotDmgBonus))
                        .roundToInt()
                        .coerceAtMost(detonateCap)
                } else 0
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.75f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.15f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus,
                    enemyLevel = enemy.level
                )
                didAnyCrit = isCrit
                newStatus = newStatus.copy(burnStacks = 2, burnAtkSnapshot = stats.baseNonBurstAtk)
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg + detonateTrueDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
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
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus,
                    enemyLevel = enemy.level
                )
                didAnyCrit = isCrit
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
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
                        stats.atk, 0.80f, topYears, true, stats.skillDmgBonus, enemy.def,
                        0.25f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                        stats.critChance + 0.15f + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus,
                        enemyLevel = enemy.level
                    )
                    sum += hit
                    if (c) critAny = true
                }
                didAnyCrit = critAny
                val (ctrlSt, ctrlTag) = tryApplyHardControl(enemy, newStatus, ControlKind.STUN, 0.70f)
                newStatus = ctrlSt
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), sum, extraShieldBreakMult = 1.75f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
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
                val spdThresholdMet = stats.spd >= (enemy.spd * 0.9f).roundToInt()
                repeat(3) {
                    val (hit, c) = CombatEngine.calculateSkillHitDamage(
                        stats.atk, 0.72f, topYears, true, stats.skillDmgBonus + 0.15f, enemy.def,
                        0.15f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                        stats.critChance + 0.12f + (if (spdThresholdMet) 0.10f else 0f) + turn0Crit,
                        stats.critMultiplier, stats.elemAffinityBonus,
                        enemyLevel = enemy.level
                    )
                    sum += hit
                    if (c) critAny = true
                }
                didAnyCrit = critAny
                extraEvasionTurns = 1
                setEvasion = true
                val (e2, dealt) = applyDamageToEnemy(enemy, sum, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.WIND, toEnemy = true, intensity = 1.55f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("疾风残影 -$dealt", isOnEnemy = true, isCrit = critAny, colorHex = 0xFF45E6C8)
                appendLog("【疾风残影 · 瞬影连斩】消耗 $sigMpCost 魂力极速 3 连斩出 $dealt 伤害，本回合闪避大幅提升！")
            }
            "jade_phosphor_serpent" -> {
                val stacks = (enemy.status.poisonStacks + 3).coerceAtMost(9)
                newStatus = newStatus.copy(poisonStacks = stacks)
                val uncappedBurst = (enemy.maxHp * 0.032f * stacks * (1f + stats.dotDmgBonus)).roundToInt()
                val bossCap = if (enemy.template.isBoss) {
                    (stats.atk * 3.6f * (1f + stats.dotDmgBonus)).roundToInt().coerceAtMost((enemy.maxHp * 0.12f).roundToInt())
                } else {
                    (enemy.maxHp * 0.35f).roundToInt()
                }
                val poisonBurst = uncappedBurst.coerceAtMost(bossCap.coerceAtLeast(stats.atk)).coerceAtLeast(stats.atk)
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), poisonBurst, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.POISON, toEnemy = true, intensity = 1.6f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("万毒蚀骨 -$dealt", isOnEnemy = true, isCrit = true, colorHex = 0xFFB566FF)
                appendLog("【碧磷毒阵 · 万毒蚀骨】剧毒飙升至 $stacks 层并立刻引爆 $dealt 猛毒爆伤！")
            }
            "six_winged_angel" -> {
                val (healedP, heal) = healPlayer(workingPlayer, stats, (stats.maxHp * 0.22f).roundToInt(), state.endlessRun)
                workingPlayer = healedP
                newStatus = newStatus.copy(blindTurns = 2)
                val angelTrait = if (enemy.template.element == ElementType.DARK || enemy.template.element == ElementType.POISON) 0.24f else 0.12f
                val (rawDmg, isCrit) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.80f, topYears, true, stats.skillDmgBonus + angelTrait, enemy.def,
                    0.20f + stats.extraArmorPen, enemy.status.armorShredTurns > 0,
                    stats.critChance + turn0Crit, stats.critMultiplier, stats.elemAffinityBonus,
                    enemyLevel = enemy.level
                )
                didAnyCrit = isCrit
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.LIGHT, toEnemy = true, intensity = 1.65f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("天使裁决 -$dealt", isOnEnemy = true, isCrit = isCrit, colorHex = 0xFFFFF59D)
                appendLog("【天使领域 · 圣裁净化】圣辉回复 $heal 生命，降下 $dealt 神圣裁决并令敌方致盲 2 回合！")
            }
            else -> { // spirit_eyes
                val (rawDmg, _) = CombatEngine.calculateSkillHitDamage(
                    stats.atk, 1.95f, topYears, true, stats.skillDmgBonus, enemy.def,
                    0.70f + stats.extraArmorPen, true, 1.0f, stats.critMultiplier, stats.elemAffinityBonus,
                    enemyLevel = enemy.level
                )
                didAnyCrit = true
                newStatus = newStatus.copy(blindTurns = 2, curseTurns = 2)
                val (e2, dealt) = applyDamageToEnemy(enemy.copy(status = newStatus), rawDmg, extraShieldBreakMult = 1f + stats.shieldBreakBonus)
                updatedEnemy = e2; dealtSig = dealt
                emitVfx(VfxKind.SIGNATURE_ART, ElementType.DARK, toEnemy = true, intensity = 1.65f, soulId = soul.id, skillLabel = soul.signatureArtName)
                emitPopup("灵魂冲击 -$dealt!", isOnEnemy = true, isCrit = true, colorHex = 0xFFDFB8FF)
                appendLog("【灵魂冲击 · 命运洞穿】穿透护甲精神必暴 $dealt 伤害，令敌方致盲并诅咒 2 回合！")
            }
        }
        val (eAfterBolt, _) = applyDestructionCritProc(workingPlayer, stats, updatedEnemy, didAnyCrit)
        updatedEnemy = eAfterBolt
        workingPlayer = applyBloodyMaryVamp(workingPlayer, stats, dealtSig, state.endlessRun)

        _uiState.update {
            it.copy(
                signatureArtCooldown = soul.signatureCooldown,
                evasionBoostTurns = extraEvasionTurns
            )
        }
        finalizePlayerAction(
            updatedPlayer = workingPlayer,
            updatedEnemy = updatedEnemy,
            justSetEvasion = setEvasion,
            justSetSigCd = true,
            forceActiveSkill = true
        )
    }

    fun playerUsePotion() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        if (state.player.potions <= 0) {
            audio.playFail()
            return
        }
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(
            player = state.player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = state.luanPiFengStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val healMult = state.player.difficulty.healMult
        val rawHealHp = (stats.maxHp * 0.40f * healMult).roundToInt().coerceAtLeast(24)
        val (healedP, actualHp) = healPlayer(state.player, stats, rawHealHp, state.endlessRun)
        val healMp = (stats.maxMp * 0.38f * healMult).roundToInt().coerceAtLeast(24)
        val p = healedP.copy(
            potions = state.player.potions - 1,
            mp = (healedP.mp + healMp).coerceAtMost(stats.maxMp)
        )
        audio.playHeal()
        emitVfx(VfxKind.HEAL_BURST, ElementType.GRASS, toEnemy = false)
        emitPopup("+$actualHp HP", isOnEnemy = false, colorHex = 0xFF47D967)
        appendLog("咬下一口奥斯卡特制恢复大香肠，温热魂力瞬间回复 $actualHp 生命与 $healMp 魂力！")
        finalizePlayerAction(p, state.combatEnemy)
    }

    private fun finalizePlayerAction(
        updatedPlayer: PlayerState,
        updatedEnemy: CombatEnemy,
        justSetRingCdKey: Int? = null,
        allowArtifactFollowup: Boolean = true,
        justSetAvatar: Boolean = false,
        justSetShatter: Boolean = false,
        justSetShatterCd: Boolean = false,
        justSetEvasion: Boolean = false,
        justSetSigCd: Boolean = false,
        justSetDivineSkillCd: Boolean = false,
        justSetArtifactCd: Boolean = false,
        forceActiveSkill: Boolean = false
    ) {
        val preState = _uiState.value
        val usedPotion = updatedPlayer.potions < preState.player.potions
        val prevTotal = preState.combatEnemy?.let { it.hp + it.shield } ?: 0
        val dealtToEnemy = (prevTotal - (updatedEnemy.hp + updatedEnemy.shield)).coerceAtLeast(0)
        val isActiveSkill = forceActiveSkill || (!usedPotion && (justSetRingCdKey != null || updatedPlayer.mp < preState.player.mp))

        var pNext = updatedPlayer
        var eNext = updatedEnemy
        val endlessActive = preState.endlessRun.active
        val affixes = if (endlessActive && preState.endlessRun.affixImmuneFloors == 0) {
            preState.endlessRun.activeAffixes
        } else emptyList()

        // Rakshasa Domain passive: 15% vamp on all direct damage dealt
        if (dealtToEnemy > 0 && pNext.godhood.unlocked && pNext.godhood.activeDomainPosition == GodPosition.RAKSHASA_GOD) {
            val curStats = CombatEngine.computeDerivedStats(
                player = pNext,
                talents = preState.talents,
                shatterBuffTurns = preState.shatterBuffTurns,
                luanPiFengStacks = preState.luanPiFengStacks,
                evasionBoostTurns = preState.evasionBoostTurns,
                endless = if (endlessActive) preState.endlessRun else null,
                avatarActive = preState.avatarTurns > 0
            )
            val rakVamp = (dealtToEnemy * 0.15f).roundToInt().coerceIn(8, (curStats.maxHp * 0.20f).roundToInt().coerceAtLeast(12))
            val (hpP, _) = healPlayer(pNext, curStats, rakVamp, preState.endlessRun)
            pNext = hpP
        }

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
                        player = pNext,
                        talents = preState.talents,
                        shatterBuffTurns = preState.shatterBuffTurns,
                        luanPiFengStacks = preState.luanPiFengStacks,
                        evasionBoostTurns = preState.evasionBoostTurns,
                        endless = if (endlessActive) preState.endlessRun else null,
                        avatarActive = preState.avatarTurns > 0
                    )
                    val fuRaw = EndlessAndGodhoodEngine.calculateSuperArtifactFollowupDamage(
                        atk = curStats.atk,
                        artifact = artifact,
                        enemyDef = eNext.def,
                        skillDmgBonus = curStats.skillDmgBonus,
                        divineRank = g.divineRank
                    )
                    val (eAfterFu, fuDealt) = applyDamageToEnemy(eNext, fuRaw)
                    eNext = eAfterFu
                    when (artifact) {
                        SuperArtifact.SEA_GOD_TRIDENT -> eNext = eNext.copy(status = eNext.status.copy(armorShredTurns = 2))
                        SuperArtifact.ASURA_DEMON_SWORD -> eNext = eNext.copy(status = eNext.status.copy(curseTurns = 2))
                        SuperArtifact.ANGEL_HOLY_SWORD -> {
                            val (sp, _) = grantPlayerShield(pNext, curStats, (curStats.maxHp * 0.10f).roundToInt(), preState.endlessRun)
                            pNext = sp
                        }
                        SuperArtifact.RAKSHASA_SCYTHE -> {
                            val vampCap = (curStats.maxHp * 0.16f).roundToInt().coerceAtLeast(12)
                            val vamp = (fuDealt * 0.20f).roundToInt().coerceIn(12, vampCap)
                            val (hpP, _) = healPlayer(pNext, curStats, vamp, preState.endlessRun)
                            pNext = hpP
                            eNext = eNext.copy(status = eNext.status.copy(poisonStacks = (eNext.status.poisonStacks + 1).coerceAtMost(9)))
                        }
                        SuperArtifact.LIFE_ANCIENT_TREE -> {
                            val (hpP, _) = healPlayer(pNext, curStats, (curStats.maxHp * 0.12f).roundToInt(), preState.endlessRun)
                            val (sp, _) = grantPlayerShield(hpP, curStats, (curStats.maxHp * 0.08f).roundToInt(), preState.endlessRun)
                            pNext = sp
                        }
                        SuperArtifact.DESTRUCTION_SCEPTER -> {
                            val shCut = (eNext.shield * 0.25f).roundToInt()
                            eNext = eNext.copy(
                                shield = (eNext.shield - shCut).coerceAtLeast(0),
                                status = eNext.status.copy(armorShredTurns = 2)
                            )
                        }
                    }
                    emitVfx(
                        kind = VfxKind.SUPER_ARTIFACT_FOLLOWUP,
                        element = artifact.element,
                        toEnemy = true,
                        intensity = 1.25f,
                        skillLabel = artifact.displayName,
                        godPosition = g.primaryPosition,
                        superArtifact = artifact
                    )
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
            executeEnemyTurn(
                justSetRingCdKey = justSetRingCdKey,
                justSetAvatar = justSetAvatar,
                justSetShatter = justSetShatter,
                justSetShatterCd = justSetShatterCd,
                justSetEvasion = justSetEvasion,
                justSetSigCd = justSetSigCd,
                justSetDivineSkillCd = justSetDivineSkillCd,
                justSetArtifactCd = justSetArtifactCd
            )
        }
    }

    private fun executeEnemyTurn(
        justSetRingCdKey: Int? = null,
        justSetAvatar: Boolean = false,
        justSetShatter: Boolean = false,
        justSetShatterCd: Boolean = false,
        justSetEvasion: Boolean = false,
        justSetSigCd: Boolean = false,
        justSetDivineSkillCd: Boolean = false,
        justSetArtifactCd: Boolean = false
    ) {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || state.isPlayerTurn) return
        val enemy0 = state.combatEnemy ?: return
        var player = state.player
        val soul = GameData.soulById(player.activeSoulId)
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = state.luanPiFengStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val affixes = if (state.endlessRun.active && state.endlessRun.affixImmuneFloors == 0) {
            state.endlessRun.activeAffixes
        } else emptyList()
        var enemy = enemy0
        var st = enemy.status
        var cheatDeathUsedNow = state.armorCheatDeathUsed
        val asuraBlocksShield = player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.ASURA_GOD

        // Timed endless encounter guard (e.g. Xiaobai 6-turn escort)
        if (enemy.isEndlessFloor && enemy.endlessTimeLimitTurns > 0 && enemy.turnCounter >= enemy.endlessTimeLimitTurns) {
            cancelEnemyTurnJob()
            audio.setCombatTension(false, false)
            audio.playFail()
            val clearedP = normalizePlayerOnCombatExit(player, state.talents, state.endlessRun, state.avatarTurns > 0)
            val curE = state.endlessRun.copy(eventExploredThisFloor = true)
            storage.saveEndlessRun(clearedP, curE)
            _uiState.update {
                it.copy(
                    player = clearedP,
                    endlessRun = curE,
                    combatEnemy = null,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    shatterCooldown = 0,
                    armorCheatDeathUsed = false,
                    pendingCombatBonusGold = 0,
                    lastBannerNotice = "未能于 ${enemy.endlessTimeLimitTurns} 回合内突围，护送目标暂避撤离（保留当前进度）。",
                    screen = GameScreen.ENDLESS_HUB
                )
            }
            return
        }

        // 1. Start-of-turn DoT: Poison & Burn routed cleanly through applyDamageToEnemy with caps
        if (st.poisonStacks > 0) {
            val poisonDomainMult = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.RAKSHASA_GOD) 1.50f else 1f
            val poisonMult = (if (soul.id == "jade_phosphor_serpent") 1.30f else 1f) * (1f + stats.dotDmgBonus) * poisonDomainMult
            val rawPoison = (enemy.maxHp * 0.025f * st.poisonStacks * poisonMult).roundToInt().coerceAtLeast(4)
            val poisonDmg = if (enemy.template.isBoss) {
                rawPoison.coerceAtMost((enemy.maxHp * 0.12f).roundToInt().coerceAtMost((stats.atk * 4.0f * poisonMult).roundToInt().coerceAtLeast(40)))
            } else {
                val nonBossCap = minOf(
                    (enemy.maxHp * 0.14f).roundToInt().coerceAtLeast(16),
                    (stats.atk * 5.0f * poisonMult).roundToInt().coerceAtLeast(40)
                )
                rawPoison.coerceAtMost(nonBossCap)
            }
            val (ePoisoned, actualPoison) = applyDamageToEnemy(enemy, poisonDmg)
            enemy = ePoisoned
            audio.playStatusTick(ElementType.POISON)
            emitVfx(VfxKind.STATUS_TICK, ElementType.POISON, toEnemy = true, intensity = 0.6f)
            emitPopup("毒 -$actualPoison", isOnEnemy = true, colorHex = 0xFFB566FF)
            appendLog("碧磷剧毒攻心，${enemy.template.name} 承受 $actualPoison 毒伤！")
            if (enemy.hp <= 0) {
                handleCombatVictory(player, enemy)
                return
            }
        }
        if (st.burnStacks > 0) {
            val angelBurnMult = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.ANGEL_GOD) 2.0f else 1f
            val phoenixBurnMult = (if (soul.id == "evil_phoenix") 1.25f else 1f) * (1f + stats.dotDmgBonus) * angelBurnMult
            val burnCap = (stats.baseNonBurstAtk * 3.8f * phoenixBurnMult).roundToInt().coerceAtLeast(16)
            val burnBase = (max(stats.baseNonBurstAtk, st.burnAtkSnapshot) * 0.24f * st.burnStacks * phoenixBurnMult)
                .roundToInt()
                .coerceIn(4, burnCap)
            val burnCrit = SynergyId.WIND_FLAME in stats.activeSynergies && Random.nextFloat() < stats.critChance
            val burnDmg = (if (burnCrit) (burnBase * stats.critMultiplier).roundToInt() else burnBase)
                .coerceAtMost((burnCap * 1.4f).roundToInt())
            val (eBurned, actualBurn) = applyDamageToEnemy(enemy, burnDmg)
            enemy = eBurned
            audio.playStatusTick(ElementType.FIRE)
            emitVfx(VfxKind.STATUS_TICK, ElementType.FIRE, toEnemy = true, intensity = 0.6f)
            emitPopup(if (burnCrit) "灼暴 -$actualBurn" else "灼 -$actualBurn", isOnEnemy = true, colorHex = 0xFFFF6E40)
            appendLog("烈焰余烬灼烧，令敌方再受 $actualBurn 火伤！")
            if (enemy.hp <= 0) {
                handleCombatVictory(player, enemy)
                return
            }
        }

        // Boss Enrage trigger at < 40% HP (Asura domain suppresses enemy shields)
        if (enemy.template.isBoss && !enemy.isEnraged && enemy.hp < (enemy.maxHp * 0.40f)) {
            val rageShield = if (asuraBlocksShield) 0 else (enemy.maxHp * 0.22f).roundToInt()
            enemy = enemy.copy(
                isEnraged = true,
                shield = enemy.shield + rageShield,
                maxShield = max(enemy.maxShield, enemy.shield + rageShield)
            )
            audio.playBossEnrage()
            emitPopup("兽皇狂怒!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFF4D6A)
            val shMsg = if (rageShield > 0) "，并凝聚 $rageShield 点护体兽盾！" else "（修罗神域封锁了敌方护盾）！"
            appendLog("【兽皇狂怒】${enemy.template.name} 陷入狂暴！攻击永久+25%$shMsg")
        }

        // Endless 15-Turn Boss神威狂暴: tracked via stacks without mutating enemy.atk permanently
        if (enemy.isEndlessFloor && enemy.template.isBoss && enemy.turnCounter >= 15) {
            val nextEnrage = enemy.endlessBossEnrageStacks + 1
            enemy = enemy.copy(
                endlessBossEnrageStacks = nextEnrage,
                isEnraged = true
            )
            audio.playBossEnrage()
            emitPopup("神威狂暴×$nextEnrage", isOnEnemy = true, isCrit = true, colorHex = 0xFFFF4D6A)
            appendLog("【深渊Boss · 神威狂暴×$nextEnrage】第${enemy.turnCounter + 1}回合触发深渊神威暴走，攻击威胁暴增！")
        }

        // All 8 Divine Realm Boss Mechanics + Dual-God Trial Boss Phase 2
        val mech = enemy.template.divineBossMechanic
        var mechanicAtkMult = 1f
        var asuraSunderActive = false
        if (mech != null) {
            when (mech) {
                "THUNDER_OVERCHARGE" -> if (enemy.turnCounter % 3 == 2) {
                    mechanicAtkMult *= 1.35f
                    emitPopup("雷神超载!", isOnEnemy = true, isCrit = true, colorHex = 0xFFB388FF)
                    appendLog("【雷神超载】九天雷霆灌注，${enemy.template.name} 本回合雷击威力提升 35%！")
                }
                "ICE_FIRE_PHASE" -> if (enemy.turnCounter % 2 == 0) {
                    if (!asuraBlocksShield) {
                        val addSh = (enemy.maxHp * 0.12f).roundToInt()
                        enemy = enemy.copy(shield = enemy.shield + addSh, maxShield = max(enemy.maxShield, enemy.shield + addSh))
                        appendLog("【冰火双相 · 极寒霜壁】${enemy.template.name} 凝结 $addSh 点寒冰护盾！")
                    }
                } else {
                    mechanicAtkMult *= 1.25f
                    appendLog("【冰火双相 · 炽炎焚天】${enemy.template.name} 切换烈焰形态，本回合伤害 +25%！")
                }
                "TIDAL_PRESSURE" -> {
                    val mpDrain = (stats.maxMp * 0.08f).roundToInt().coerceAtLeast(10)
                    player = player.copy(mp = (player.mp - mpDrain).coerceAtLeast(0))
                    if (enemy.hp < enemy.maxHp * 0.55f && !asuraBlocksShield && enemy.turnCounter % 2 == 0) {
                        val addSh = (enemy.maxHp * 0.12f).roundToInt()
                        enemy = enemy.copy(shield = enemy.shield + addSh, maxShield = max(enemy.maxShield, enemy.shield + addSh))
                        appendLog("【怒海潮压】海威抽离 $mpDrain 魂力并聚起 $addSh 点海渊神盾！")
                    } else {
                        appendLog("【怒海潮压】无尽海压席卷，抽离你 $mpDrain 点魂力！")
                    }
                }
                "SOLAR_PURGE" -> if (enemy.turnCounter % 2 == 1) {
                    st = st.copy(
                        blindTurns = 0,
                        curseTurns = if (st.curseTurns > 0) 0 else st.curseTurns,
                        armorShredTurns = if (st.curseTurns == 0 && st.armorShredTurns > 0) 0 else st.armorShredTurns
                    )
                    enemy = enemy.copy(status = st)
                    appendLog("【炽阳净世】太阳神火燃尽负面印记，令攻击更显凌厉！")
                }
                "LIFE_DESTRUCTION_CYCLE" -> if (enemy.turnCounter % 2 == 1) {
                    val regen = (enemy.maxHp * 0.05f).roundToInt()
                    enemy = enemy.copy(hp = (enemy.hp + regen).coerceAtMost(enemy.maxHp))
                    emitPopup("+$regen", isOnEnemy = true, colorHex = 0xFF55E88A)
                    appendLog("【生死轮转 · 生机潮汐】${enemy.template.name} 沐浴生命神泉回复 $regen 生命！")
                } else {
                    mechanicAtkMult *= 1.30f
                    appendLog("【生死轮转 · 紫霄毁灭】毁灭雷云降临，本回合神罚伤害 +30%！")
                }
                "ASURA_SHIELD_SUNDER" -> {
                    asuraSunderActive = true
                }
                "DRAGON_MULTIAURA" -> if (enemy.turnCounter % 2 == 0) {
                    if (!asuraBlocksShield) {
                        val addSh = (enemy.maxHp * 0.12f).roundToInt()
                        enemy = enemy.copy(shield = enemy.shield + addSh, maxShield = max(enemy.maxShield, enemy.shield + addSh))
                        appendLog("【九彩龙鳞】龙神古鳞折射神辉，再聚 $addSh 点龙御神盾！")
                    }
                } else {
                    mechanicAtkMult *= 1.25f
                    appendLog("【龙神吐息】九大元素龙息齐鸣，本回合攻击威力 +25%！")
                }
                "GENESIS_PHASE2" -> {
                    if (!enemy.genesisPhase2Triggered && enemy.hp < enemy.maxHp * 0.50f) {
                        st = StatusState()
                        val voidSh = if (asuraBlocksShield) 0 else (enemy.maxHp * 0.25f).roundToInt()
                        enemy = enemy.copy(
                            status = st,
                            genesisPhase2Triggered = true,
                            isEnraged = true,
                            shield = enemy.shield + voidSh,
                            maxShield = max(enemy.maxShield, enemy.shield + voidSh)
                        )
                        audio.playBossEnrage()
                        emitPopup("创世二阶段!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFFD859)
                        appendLog("【创世二阶段 · 万界归元】${enemy.template.name} 彻底净化所有异常，凝结 $voidSh 点虚空神盾进入狂暴形态！")
                    } else if (enemy.turnCounter % 3 == 2) {
                        val regen = (enemy.maxHp * 0.04f).roundToInt()
                        enemy = enemy.copy(hp = (enemy.hp + regen).coerceAtMost(enemy.maxHp))
                        emitPopup("+$regen", isOnEnemy = true, colorHex = 0xFF55E88A)
                        appendLog("【创世余韵】时空法则回溯，恢复 $regen 生命！")
                    }
                }
                "DUAL_GOD_TRIAL_BOSS" -> {
                    val pGod = enemy.template.dualGodPrimary
                    val sGod = enemy.template.dualGodSecondary
                    if (!enemy.dualGodPhase2Triggered && enemy.hp < enemy.maxHp * 0.50f) {
                        st = StatusState()
                        val dualSh = if (asuraBlocksShield) 0 else (enemy.maxHp * 0.18f).roundToInt()
                        enemy = enemy.copy(
                            status = st,
                            dualGodPhase2Triggered = true,
                            isEnraged = true,
                            shield = enemy.shield + dualSh,
                            maxShield = max(enemy.maxShield, enemy.shield + dualSh)
                        )
                        audio.playBossEnrage()
                        emitPopup("双神融合·二阶段!", isOnEnemy = true, isCrit = true, colorHex = 0xFFFFD859)
                        appendLog("【双神终极考核 · 二阶段】${pGod?.displayName ?: "主神"}与${sGod?.displayName ?: "副神"}神威合流！净化异常并凝结 $dualSh 点双神护盾！")
                    } else if (enemy.turnCounter % 2 == 1) {
                        mechanicAtkMult *= 1.22f
                        if ((pGod == GodPosition.LIFE_GOD || sGod == GodPosition.LIFE_GOD) && enemy.hp < enemy.maxHp) {
                            val regen = (enemy.maxHp * 0.04f).roundToInt()
                            enemy = enemy.copy(hp = (enemy.hp + regen).coerceAtMost(enemy.maxHp))
                        }
                        if (pGod == GodPosition.ASURA_GOD || sGod == GodPosition.ASURA_GOD) {
                            asuraSunderActive = true
                        }
                        appendLog("【双神融合神威】${pGod?.displayName ?: ""}×${sGod?.displayName ?: ""}神技交织，本回合神罚威力 +22%！")
                    }
                }
                // Legacy aliases kept safe
                "SEA_ILLUSION_SHIELD", "SOLAR_AEGIS" -> if (enemy.turnCounter % 3 == 2 && !asuraBlocksShield) {
                    val addSh = (enemy.maxHp * 0.14f).roundToInt()
                    enemy = enemy.copy(shield = enemy.shield + addSh, maxShield = max(enemy.maxShield, enemy.shield + addSh))
                    appendLog("【神界律动】${enemy.template.name} 神域回流，再聚 $addSh 点神护之盾！")
                }
                "LIFE_REGEN_AURA" -> if (enemy.turnCounter % 3 == 2) {
                    val regen = (enemy.maxHp * 0.06f).roundToInt()
                    enemy = enemy.copy(hp = (enemy.hp + regen).coerceAtMost(enemy.maxHp))
                    emitPopup("+$regen", isOnEnemy = true, colorHex = 0xFF55E88A)
                    appendLog("【生命神光】${enemy.template.name} 沐浴生命神泉回复 $regen 生命！")
                }
                "DRAGON_GENESIS" -> if (enemy.turnCounter % 3 == 2) {
                    st = st.copy(curseTurns = 0, armorShredTurns = 0, blindTurns = 0)
                    val regen = (enemy.maxHp * 0.04f).roundToInt()
                    enemy = enemy.copy(status = st, hp = (enemy.hp + regen).coerceAtMost(enemy.maxHp))
                    appendLog("【龙神创世吟】九彩神光流转，净化异常并恢复 $regen 生命！")
                }
            }
        }

        // Endless Turn-Shield Affix
        if (AbyssAffix.ENEMY_TURN_SHIELD in affixes && !asuraBlocksShield) {
            val affShield = (enemy.maxHp * 0.05f).roundToInt().coerceAtLeast(10)
            enemy = enemy.copy(
                shield = enemy.shield + affShield,
                maxShield = max(enemy.maxShield, enemy.shield + affShield)
            )
        }

        var justSetBotAvatar = false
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

            // Periodic Elite/Boss shield refresh (blocked by Asura Domain)
            if (!asuraBlocksShield && !enemy.isSpiritMaster &&
                ((enemy.template.isBoss && enemy.turnCounter % 3 == 1) ||
                    (enemy.template.isElite && !enemy.template.isBoss && enemy.turnCounter % 4 == 2))
            ) {
                val addSh = (enemy.maxHp * if (enemy.template.isBoss) 0.18f else 0.14f).roundToInt()
                enemy = enemy.copy(shield = enemy.shield + addSh, maxShield = max(enemy.maxShield, enemy.shield + addSh))
                appendLog("${enemy.template.name} 运转妖力凝聚了 $addSh 点护盾！")
            }

            val spdDodgeBonus = ((stats.spd - enemy.spd).coerceAtLeast(0) * 0.004f).coerceAtMost(0.08f)
            val isBlindMiss = st.blindTurns > 0 && Random.nextFloat() < 0.55f
            val isDodge = Random.nextFloat() < (stats.dodgeChance + spdDodgeBonus).coerceAtMost(0.68f)
            val (_, planarTakenMult) = EndlessAndGodhoodEngine.planarSuppressionMultipliers(player, enemy)
            val frenzyMult = if (AbyssAffix.BLOOD_FRENZY in affixes && enemy.hp < enemy.maxHp * 0.40f) 1.15f else 1f
            val bossEnrageMult = if (enemy.endlessBossEnrageStacks > 0) (1f + enemy.endlessBossEnrageStacks * 0.12f).coerceAtMost(2.8f) else 1f
            val domainRuleTakenMult = if (state.endlessRun.active) state.endlessRun.godRuleTakenDmgMult else 1f
            val takenScale = planarTakenMult * frenzyMult * bossEnrageMult * domainRuleTakenMult * mechanicAtkMult
            val shieldDecayMult = if (AbyssAffix.SHIELD_DECAY in affixes) 1.12f else 1f
            val botAvatarScale = if (enemy.avatarTurns > 0) 1.35f else 1f

            // Shared incoming-hit resolution: handles Shields, Sea/Asura/Rakshasa/Angel/Life Divine Armors, Titan Ape reflect, Phoenix rebirth
            fun resolveIncomingHit(rawIncoming: Int, heavyHit: Boolean, hitLogText: String) {
                var remaining = rawIncoming
                var newShield = player.shield
                if (asuraSunderActive && newShield > 0) {
                    val sundered = (newShield * 0.35f).roundToInt().coerceAtLeast(1)
                    newShield = (newShield - sundered).coerceAtLeast(0)
                    appendLog("【修罗裂盾】血剑斩碎你 $sundered 点护盾！")
                }
                if (newShield > 0) {
                    val effHit = (remaining * shieldDecayMult).roundToInt().coerceAtLeast(1)
                    val absorbed = minOf(newShield, effHit)
                    newShield -= absorbed
                    remaining = if (effHit > absorbed) ((effHit - absorbed) / shieldDecayMult).roundToInt() else 0
                    audio.playShieldBlock()
                    if (newShield == 0 && SynergyId.MAGMA_CRUSH in stats.activeSynergies) {
                        val blastCap = (stats.atk * 0.75f).roundToInt().coerceAtLeast(12)
                        val rawBlast = (absorbed * 0.45f).roundToInt().coerceIn(8, blastCap)
                        val (e2, actualBlast) = applyDamageToEnemy(enemy, rawBlast)
                        enemy = e2
                        emitPopup("熔岩 -$actualBlast", isOnEnemy = true, colorHex = 0xFFFF5729)
                        appendLog("【熔岩重压】护盾碎裂反震 $actualBlast 烈焰反伤！")
                    }
                    if (newShield == 0 && hasDivineArmor(player, DivineArmor.SEA_GOD_ARMOR)) {
                        val seaCounter = (stats.def * 1.20f).roundToInt().coerceAtLeast(24)
                        val (eSea, seaDealt) = applyDamageToEnemy(enemy, seaCounter)
                        enemy = eSea
                        emitPopup("瀚海反震 -$seaDealt", isOnEnemy = true, colorHex = 0xFF38D4FF)
                        appendLog("【海神神装 · 破浪反击】神盾碎裂激荡怒涛，反震 $seaDealt 神伤！")
                    }
                } else {
                    audio.playEnemyHit(heavyHit)
                }

                // Titan Ape passive: reflect (16% DEF + 12% rawDmg <= 95% ATK)
                if (soul.id == "titan_ape") {
                    val reflectCap = (stats.atk * 0.95f).roundToInt().coerceAtLeast(12)
                    val rawReflect = (stats.def * 0.16f + rawIncoming * 0.12f).roundToInt().coerceIn(5, reflectCap)
                    val (eRef, actualReflect) = applyDamageToEnemy(enemy, rawReflect)
                    enemy = eRef
                    emitPopup("反震 -$actualReflect", isOnEnemy = true, colorHex = 0xFFFFB74D)
                }

                // Asura Divine Armor passive: 18% thorns capped at 80% ATK
                if (hasDivineArmor(player, DivineArmor.ASURA_ARMOR) && enemy.hp > 0) {
                    val asuraThornsCap = (stats.atk * 0.80f).roundToInt().coerceAtLeast(16)
                    val asuraThorns = (rawIncoming * 0.18f).roundToInt().coerceIn(8, asuraThornsCap)
                    val (eAsura, thornsDealt) = applyDamageToEnemy(enemy, asuraThorns)
                    enemy = eAsura
                    emitPopup("血甲反伤 -$thornsDealt", isOnEnemy = true, colorHex = 0xFFFF4D6A)
                }

                // Rakshasa Divine Armor passive: counter-apply 2 poison + 1T curse when struck
                if (hasDivineArmor(player, DivineArmor.RAKSHASA_ARMOR) && enemy.hp > 0) {
                    st = st.copy(
                        poisonStacks = (st.poisonStacks + 2).coerceAtMost(9),
                        curseTurns = maxOf(st.curseTurns, 1)
                    )
                    enemy = enemy.copy(status = st)
                    appendLog("【罗刹神装 · 魔怨反噬】反手蚀染 2 层剧毒与 1 回合诅咒！")
                }

                var newHp = (player.hp - remaining).coerceAtLeast(0)
                if (newHp <= 0 && soul.id == "evil_phoenix" && !player.phoenixRebirthUsed) {
                    newHp = (stats.maxHp * 0.50f).roundToInt()
                    player = player.copy(hp = newHp, shield = newShield, phoenixRebirthUsed = true)
                    audio.playHeal()
                    emitVfx(VfxKind.HEAL_BURST, ElementType.FIRE, toEnemy = false)
                    emitPopup("浴火重生!", isOnEnemy = false, isCrit = true, colorHex = 0xFFFF5729)
                    appendLog("【邪火凤凰 · 浴火重生】凤鸣九霄！于绝境烈焰中涅槃回复 50% 生命！")
                } else if (newHp <= 0 && !cheatDeathUsedNow &&
                    (hasDivineArmor(player, DivineArmor.LIFE_ARMOR) || hasDivineArmor(player, DivineArmor.ANGEL_ARMOR))
                ) {
                    cheatDeathUsedNow = true
                    val isLife = hasDivineArmor(player, DivineArmor.LIFE_ARMOR)
                    val reviveRatio = if (isLife) 0.50f else 0.45f
                    newHp = (stats.maxHp * reviveRatio).roundToInt().coerceAtLeast(1)
                    player = player.copy(hp = newHp, shield = newShield)
                    audio.playHeal()
                    emitVfx(VfxKind.HEAL_BURST, if (isLife) ElementType.GRASS else ElementType.LIGHT, toEnemy = false)
                    emitPopup(if (isLife) "生命不灭!" else "天使不朽!", isOnEnemy = false, isCrit = true, colorHex = if (isLife) 0xFF55E88A else 0xFFFFE57F)
                    appendLog(
                        if (isLife) "【生命神装 · 永恒古树庇护】抵御致命一击，重焕 50% 生命！"
                        else "【天使神装 · 炽翼神光护体】抵御致命一击，圣辉重燃 45% 生命！"
                    )
                } else {
                    player = player.copy(hp = newHp, shield = newShield)
                    emitPopup("-$rawIncoming", isOnEnemy = false, isCrit = heavyHit, colorHex = 0xFFFF3855)
                    appendLog(hitLogText)
                }
            }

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
                        if (bSkill.effectType == SkillEffectType.MARTIAL_SOUL_AVATAR) {
                            val boostMaxHp = (enemy.maxHp * 1.35f).roundToInt()
                            val boostHp = (enemy.hp * 1.35f).roundToInt().coerceIn(1, boostMaxHp)
                            val avShield = if (asuraBlocksShield) 0 else (boostMaxHp * 0.16f).roundToInt()
                            enemy = enemy.copy(
                                maxHp = boostMaxHp,
                                hp = boostHp,
                                avatarTurns = 2,
                                shield = enemy.shield + avShield,
                                maxShield = max(enemy.maxShield, enemy.shield + avShield)
                            )
                            justSetBotAvatar = true
                            emitPopup("武魂真身!", isOnEnemy = true, isCrit = true, colorHex = bRing.tier.glowColor.value.toLong())
                            supportNote += " [武魂真身·属性暴涨 & +${avShield}盾]"
                        } else {
                            if (bSkill.shieldPct > 0f && !asuraBlocksShield) {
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
                        }

                        if (isBlindMiss || isDodge) {
                            audio.playDodge()
                            emitPopup("闪避!", isOnEnemy = false, colorHex = 0xFF45E6C8)
                            appendLog("${enemy.template.name} 亮起第${bRing.slotIndex + 1}魂环施放【${bSkill.name}】，被你鬼影迷踪灵巧闪避！$supportNote")
                        } else {
                            val effectiveBotAtk = ((enemy.atk * (if (justSetBotAvatar) 1.15f else botAvatarScale))).roundToInt()
                            var rawDmg = CombatEngine.calculateBotSkillDamage(
                                enemyAtk = effectiveBotAtk,
                                ring = bRing,
                                skill = bSkill,
                                playerDef = stats.def,
                                enemyCursed = st.curseTurns > 0,
                                isEnraged = enemy.isEnraged,
                                enemyLevel = enemy.level
                            )
                            if (soul.id == "titan_ape") rawDmg = (rawDmg * 0.90f).roundToInt().coerceAtLeast(1)
                            rawDmg = (rawDmg * takenScale).roundToInt().coerceAtLeast(1)
                            emitVfx(VfxKind.ENEMY_ATTACK, bSkill.element, toEnemy = false, intensity = if (is100k) 1.45f else 1.15f)
                            resolveIncomingHit(
                                rawIncoming = rawDmg,
                                heavyHit = is100k || bRing.years >= 10_000,
                                hitLogText = "${enemy.template.name} 第${bRing.slotIndex + 1}魂环闪耀！施放【${bSkill.name}】造成 $rawDmg 伤害！$supportNote"
                            )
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
                                enemyAtk = (enemy.atk * botAvatarScale).roundToInt(),
                                isSpecial = false,
                                playerDef = stats.def,
                                enemyCursed = st.curseTurns > 0,
                                isEnraged = enemy.isEnraged,
                                enemyLevel = enemy.level,
                                enemyRingYears = enemy.ringYears,
                                isBoss = enemy.template.isBoss
                            )
                            if (soul.id == "titan_ape") rawDmg = (rawDmg * 0.90f).roundToInt().coerceAtLeast(1)
                            rawDmg = (rawDmg * takenScale).roundToInt().coerceAtLeast(1)
                            emitVfx(VfxKind.ENEMY_ATTACK, enemy.template.element, toEnemy = false, intensity = 0.85f)
                            resolveIncomingHit(
                                rawIncoming = rawDmg,
                                heavyHit = false,
                                hitLogText = "${enemy.template.name} 武魂平击造成 $rawDmg 伤害，同时凝聚魂力 +${decision.mpRegen} MP！"
                            )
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
                if (soul.id == "titan_ape") rawDmg = (rawDmg * 0.90f).roundToInt().coerceAtLeast(1)
                rawDmg = (rawDmg * takenScale).roundToInt().coerceAtLeast(1)
                emitVfx(VfxKind.ENEMY_ATTACK, enemy.template.element, toEnemy = false, intensity = if (isSpecial) 1.35f else 0.9f)
                val moveName = if (isSpecial) "【${enemy.template.specialSkillName}】" else "猛扑"
                val dmgRatio = rawDmg.toFloat() / stats.maxHp.coerceAtLeast(1).toFloat()
                val logMsg = when {
                    dmgRatio < 0.02f -> "${enemy.template.name} 以 $moveName 试探轻擦，仅对你造成 $rawDmg 点伤害。"
                    dmgRatio <= 0.15f -> "${enemy.template.name} 发动 $moveName 击中你，造成 $rawDmg 点伤害！"
                    dmgRatio <= 0.20f -> "${enemy.template.name} 倾力挥出 $moveName 猛击你，造成 $rawDmg 点伤害！"
                    else -> "${enemy.template.name} 爆发 $moveName，重创你 $rawDmg 点生命！"
                }
                resolveIncomingHit(rawIncoming = rawDmg, heavyHit = isSpecial, hitLogText = logMsg)
                enemy = enemy.copy(isChargingSpecial = false)
            }
        }

        // Victory first if player already survived and enemy died from reflect/shield-blast
        if (enemy.hp <= 0 && player.hp > 0) {
            handleCombatVictory(player, enemy)
            return
        }

        // Endless Xiangsi DuanChangHong lethal revive protection — consume IMMEDIATELY before any early return!
        if (player.hp <= 0 && state.endlessRun.active && state.endlessRun.reviveTalismanActive) {
            _uiState.update { it.copy(endlessRun = it.endlessRun.copy(reviveTalismanActive = false)) }
            player = player.copy(
                hp = (stats.maxHp * 0.65f).roundToInt().coerceAtLeast(1),
                mp = (player.mp + (stats.maxMp * 0.50f).roundToInt()).coerceAtMost(stats.maxMp)
            )
            audio.playHeal()
            emitVfx(VfxKind.HEAL_BURST, ElementType.GRASS, toEnemy = false)
            emitPopup("相思断肠红护命!", isOnEnemy = false, isCrit = true, colorHex = 0xFFFF7590)
            appendLog("【仙品护主 · 相思断肠红】花魂破碎替死！令你回春至 65% 气血！")
        }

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

        // Destruction Armor end-turn passive: every 2 turns shatter 30% of enemy shield
        if (hasDivineArmor(player, DivineArmor.DESTRUCTION_ARMOR) && nextTurn % 2 == 0 && enemy.shield > 0) {
            val shCut = (enemy.shield * 0.30f).roundToInt().coerceAtLeast(1)
            enemy = enemy.copy(shield = (enemy.shield - shCut).coerceAtLeast(0))
            emitPopup("毁灭破盾 -$shCut", isOnEnemy = true, colorHex = 0xFFD066FF)
            appendLog("【毁灭神装 · 破盾雷网】每 2 回合击碎敌方 $shCut 点护盾！")
        }

        val nextBotMp = if (enemy.isSpiritMaster) {
            (enemy.mp + (enemy.maxMp * 0.04f).roundToInt().coerceAtLeast(4)).coerceAtMost(enemy.maxMp)
        } else enemy.mp
        val nextBotAvatarTurns = if (justSetBotAvatar || enemy.avatarTurns <= 0) enemy.avatarTurns else (enemy.avatarTurns - 1).coerceAtLeast(0)
        if (!justSetBotAvatar && enemy.avatarTurns > 0 && nextBotAvatarTurns == 0) {
            val unscaledMax = (enemy.maxHp / 1.35f).roundToInt().coerceAtLeast(100)
            val unscaledHp = (enemy.hp / 1.35f).roundToInt().coerceIn(1, unscaledMax)
            enemy = enemy.copy(maxHp = unscaledMax, hp = unscaledHp)
        }
        val willCharge = !enemy.isSpiritMaster && enemy.template.isBoss && (nextTurn % 3 == 2)
        val updatedForIntent = enemy.copy(
            status = st,
            turnCounter = nextTurn,
            mp = nextBotMp,
            isChargingSpecial = willCharge,
            avatarTurns = nextBotAvatarTurns,
            vulnerableTurns = (enemy.vulnerableTurns - 1).coerceAtLeast(0)
        )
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

        // End-of-turn shield decay (-20%) + heals/regens + Divine Armor passives
        val decayedShield = (player.shield * 0.80f).roundToInt()
        player = player.copy(shield = decayedShield)

        val baseMpRegen = CombatEngine.naturalTurnMpRegen(stats.maxMp, stats.turnMpRegenBonus)
        val grassHpRegen = if (soul.id == "blue_silver_grass") (stats.maxHp * 0.035f).roundToInt() else 0
        val grassMpRegen = if (soul.id == "blue_silver_grass") (stats.maxMp * 0.025f).roundToInt() else 0
        val bijiHeal = if (state.endlessRun.active && state.endlessRun.bijiRegenFloors > 0) (stats.maxHp * 0.08f).roundToInt() else 0
        val angelArmorHeal = if (hasDivineArmor(player, DivineArmor.ANGEL_ARMOR)) (stats.maxHp * 0.06f).roundToInt() else 0
        val domainHpHeal = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.LIFE_GOD) {
            (stats.maxHp * 0.10f).roundToInt()
        } else 0
        // Calibrated Sea God Domain: 6% MP + 4 bonus Divine Power/turn
        val domainMpHeal = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.SEA_GOD) {
            (stats.maxMp * 0.06f).roundToInt()
        } else 0
        val seaDomainDivineBonus = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.SEA_GOD) 4 else 0
        val domainShieldGain = if (player.godhood.unlocked && player.godhood.activeDomainPosition == GodPosition.ANGEL_GOD) {
            (stats.maxHp * 0.10f).roundToInt()
        } else 0
        val seaArmorTurnShield = if (hasDivineArmor(player, DivineArmor.SEA_GOD_ARMOR) && nextTurn % 3 == 0) {
            (stats.maxHp * 0.18f).roundToInt()
        } else 0

        val totalRawTurnHeal = grassHpRegen + bijiHeal + angelArmorHeal + domainHpHeal
        if (totalRawTurnHeal > 0) {
            val (hpP, _) = healPlayer(player, stats, totalRawTurnHeal, state.endlessRun)
            player = hpP
        }
        val totalTurnShield = domainShieldGain + seaArmorTurnShield
        if (totalTurnShield > 0) {
            val (shP, addedSh) = grantPlayerShield(player, stats, totalTurnShield, state.endlessRun)
            player = shP
            if (seaArmorTurnShield > 0 && addedSh > 0) {
                appendLog("【海神神装 · 潮汐壁垒】每 3 回合自动刷新 $addedSh 点海神护盾！")
            }
        }
        var nextHp = player.hp
        var nextMp = (player.mp + baseMpRegen + grassMpRegen + domainMpHeal).coerceAtMost(stats.maxMp)
        var nextShield = player.shield

        val curGod = player.godhood
        val nextGodhood = if (curGod.unlocked) {
            val nextDomainTurns = (curGod.domainTurnsLeft - 1).coerceAtLeast(0)
            curGod.copy(
                divinePower = EndlessAndGodhoodEngine.gainDivinePower(curGod.divinePower, 8 + seaDomainDivineBonus),
                positionSwapCooldown = (curGod.positionSwapCooldown - 1).coerceAtLeast(0),
                divineSkillCooldown = if (justSetDivineSkillCd) curGod.divineSkillCooldown else (curGod.divineSkillCooldown - 1).coerceAtLeast(0),
                artifactSkillCooldown = if (justSetArtifactCd) curGod.artifactSkillCooldown else (curGod.artifactSkillCooldown - 1).coerceAtLeast(0),
                domainTurnsLeft = nextDomainTurns,
                activeDomainPosition = if (nextDomainTurns > 0) curGod.activeDomainPosition else null
            )
        } else curGod

        val nextShatter = if (justSetShatter) state.shatterBuffTurns else (state.shatterBuffTurns - 1).coerceAtLeast(0)
        val nextShatterCd = if (justSetShatterCd) state.shatterCooldown else (state.shatterCooldown - 1).coerceAtLeast(0)
        val nextSigCd = if (justSetSigCd) state.signatureArtCooldown else (state.signatureArtCooldown - 1).coerceAtLeast(0)
        val nextEva = if (justSetEvasion) state.evasionBoostTurns else (state.evasionBoostTurns - 1).coerceAtLeast(0)
        val nextAvatar = if (justSetAvatar) state.avatarTurns else (state.avatarTurns - 1).coerceAtLeast(0)

        var expiredAvatarTier = state.avatarRingTier
        if (state.avatarTurns > 0 && nextAvatar == 0) {
            expiredAvatarTier = null
            val postStats = CombatEngine.computeDerivedStats(
                player = player,
                talents = state.talents,
                shatterBuffTurns = nextShatter,
                luanPiFengStacks = state.luanPiFengStacks,
                evasionBoostTurns = nextEva,
                endless = endlessOrNull,
                avatarActive = false
            )
            nextHp = (nextHp.toFloat() * postStats.maxHp / stats.maxHp.coerceAtLeast(1))
                .roundToInt()
                .coerceIn(1, postStats.maxHp)
            nextMp = nextMp.coerceAtMost(postStats.maxMp)
            val postShieldCap = (postStats.maxHp * if (soul.id == "titan_ape") 0.52f else 0.45f).roundToInt()
            nextShield = nextShield.coerceAtMost(postShieldCap)
            appendLog("【武魂真身】时间结束，真身幻影消散归元！")
        }

        val nextRingCds = _uiState.value.ringSkillCooldowns
            .mapValues { (k, v) -> if (k == justSetRingCdKey) v else v - 1 }
            .filterValues { it > 0 }
        audio.setCombatTension(enraged = enemy.isEnraged, lowHp = nextHp < (stats.maxHp * 0.30f))
        _uiState.update {
            it.copy(
                player = player.copy(hp = nextHp, mp = nextMp, shield = nextShield, godhood = nextGodhood),
                combatEnemy = enemy,
                shatterBuffTurns = nextShatter,
                shatterCooldown = nextShatterCd,
                signatureArtCooldown = nextSigCd,
                ringSkillCooldowns = nextRingCds,
                evasionBoostTurns = nextEva,
                avatarTurns = nextAvatar,
                avatarRingTier = expiredAvatarTier,
                armorCheatDeathUsed = cheatDeathUsedNow,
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
        val state = _uiState.value
        val talents = state.talents
        var p = normalizePlayerOnCombatExit(player0, talents, null, state.avatarTurns > 0)
        val maxStageIdx = GameData.dungeonStages.lastIndex
        val fortuneMult = 1f + talents.fortuneHunterLv * 0.08f
        val yearsBonusMult = 1f + talents.fortuneHunterLv * 0.06f
        val bonusGold = state.pendingCombatBonusGold
        val activeSoul = GameData.soulById(p.activeSoulId)

        val storyRivalId = enemy.template.storyRivalId
        val isFirstStoryClear = storyRivalId != null && storyRivalId !in p.defeatedStoryRivals
        val isRepeatStorySpar = storyRivalId != null && !isFirstStoryClear

        // Dual-God Trial Victory ("双神同堂 · 终极对战考核")
        if (state.isDualGodTrialCombat) {
            val targetGod = p.godhood.pendingDualGodTarget
            if (targetGod != null) {
                p = EndlessAndGodhoodEngine.completeDualGodTrial(p, targetGod)
            }
            val postStats = CombatEngine.computeDerivedStats(p, talents)
            p = p.copy(
                hp = postStats.maxHp,
                mp = postStats.maxMp,
                gold = p.gold + 3_500 + bonusGold,
                heritageYears = p.heritageYears + 12_000,
                bossesSlain = p.bossesSlain + 1
            )
            audio.playGodAscension()
            storage.saveAll(p, talents)
            val secName = targetGod?.displayName ?: p.godhood.secondaryPosition?.displayName ?: "第二神位"
            val priName = p.godhood.primaryPosition.displayName
            _uiState.update {
                it.copy(
                    player = p,
                    hasSavedRun = true,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    isGodTrialCombat = false,
                    isDualGodTrialCombat = false,
                    pendingCombatBonusGold = 0,
                    screen = GameScreen.DIVINE_REALM,
                    lastBannerNotice = "✦ 双神同堂考核功成！已永久贯通【$priName × $secName】双神位共鸣，第十先天神环升华为双神双色圣辉，并获赠 +3,500 金魂币与 +12,000 底蕴！"
                )
            }
            return
        }

        // Calibrated gold economy matching Craftsman forging & +1..+10 enhancement curves
        val stageIdx = p.currentStageIndex
        val baseGoldGain = when {
            state.isGodTrialCombat -> 680 + p.godTrialStage * 115
            enemy.template.isBoss -> 230 + stageIdx * 145
            enemy.template.isElite -> 125 + stageIdx * 82
            else -> 68 + stageIdx * 46
        }
        val goldGain = if (isRepeatStorySpar) 0 else (baseGoldGain * p.difficulty.goldMult).roundToInt()
        val totalGoldAwarded = if (isRepeatStorySpar) 0 else (goldGain + bonusGold)

        val expGain = when {
            enemy.template.isBoss -> 380 + p.currentStageIndex * 540
            enemy.template.isElite -> 250 + p.currentStageIndex * 380
            else -> 155 + p.currentStageIndex * 255
        }
        val innateExpMult = 1f + (p.innatePower - 7).coerceAtLeast(0) * 0.14f
        var totalExp = if (isRepeatStorySpar) 0 else (expGain * innateExpMult * p.difficulty.expMult * fortuneMult).roundToInt()

        p = p.copy(
            gold = p.gold + totalGoldAwarded,
            elitesSlain = p.elitesSlain + if (!isRepeatStorySpar && enemy.template.isElite) 1 else 0,
            bossesSlain = p.bossesSlain + if (!isRepeatStorySpar && enemy.template.isBoss) 1 else 0
        )

        if (!isRepeatStorySpar && (enemy.template.isElite || enemy.template.isBoss)) {
            p.externalBone?.let { eb ->
                p = p.copy(externalBone = eb.copy(years = (eb.years + 500).coerceAtMost(200_000)))
            }
        }

        // Apply base EXP first so hitting a 10-level bottleneck during this kill immediately unlocks ring drop!
        if (totalExp > 0) {
            p = applyExpWithLevelLock(p, totalExp, talents)
        }

        // God Trial Victory progression -> preserves save & enters Post-Godhood Divine Realm!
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
                    p.copy(level = 100, exp = 0, ascendedGodKing = true),
                    newTalents
                )
                val godDerived = CombatEngine.computeDerivedStats(p, newTalents)
                p = p.copy(hp = godDerived.maxHp, mp = godDerived.maxMp)
                audio.playGodAscension()
                storage.saveAll(p, newTalents)
                val primaryName = p.godhood.primaryPosition.displayName
                val armorName = (p.godhood.divineArmor ?: DivineArmor.forPosition(p.godhood.primaryPosition)).displayName
                _uiState.update {
                    it.copy(
                        player = p,
                        talents = newTalents,
                        hasSavedRun = true,
                        combatEnemy = null,
                        ringSkillCooldowns = emptyMap(),
                        shatterCooldown = 0,
                        avatarTurns = 0,
                        avatarRingTier = null,
                        armorCheatDeathUsed = false,
                        isGodTrialCombat = false,
                        isDualGodTrialCombat = false,
                        pendingCombatBonusGold = 0,
                        screen = GameScreen.DIVINE_REALM,
                        lastBannerNotice = "九考功成！继承唯一主神位【$primaryName】，凝聚第十先天神环与【$armorName】，晋升【${p.godhood.divineRank.displayName}】并获 +$earnedDivinity 神格点！"
                    )
                }
                return
            } else {
                audio.playVictory()
                if (p.canUnlockNextRingSlot) {
                    val drop = CombatEngine.createRingDropFromEnemy(
                        enemy = enemy,
                        slotHint = p.activeRings.size.coerceAtMost(8),
                        ownedSkillBaseNames = p.ownedSkillBaseNames,
                        activeSoulElement = activeSoul.element,
                        activeSoulName = activeSoul.name
                    )
                    scheduleDelayedRingCondenseSound(RingTier.fromYears(drop.years))
                    storage.saveAll(p, talents)
                    _uiState.update {
                        it.copy(
                            player = p,
                            combatEnemy = null,
                            ringSkillCooldowns = emptyMap(),
                            shatterCooldown = 0,
                            avatarTurns = 0,
                            avatarRingTier = null,
                            armorCheatDeathUsed = false,
                            isGodTrialCombat = false,
                            isDualGodTrialCombat = false,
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
                            shatterCooldown = 0,
                            avatarTurns = 0,
                            avatarRingTier = null,
                            armorCheatDeathUsed = false,
                            isGodTrialCombat = false,
                            isDualGodTrialCombat = false,
                            pendingCombatBonusGold = 0,
                            screen = GameScreen.GOD_TRIAL_SELECT,
                            lastBannerNotice = "通过${p.godTrialPath?.displayName}第${nextTrialStage}考！神赐威压令全魂环 +2,500 年并获 +$bonusHeritage 底蕴！"
                        )
                    }
                }
                return
            }
        }

        // Post-Godhood Divine Realm Boss Victory (五重神阶主线征途 — 单一主神位严格锁定，至一级主神开放双神终极考核)
        val divineBoss = GameData.divineBossById(enemy.template.id)
        if (divineBoss != null) {
            audio.playGodAscension()
            val posExpGain = divineBoss.positionExpReward
            val heritageGain = divineBoss.heritageReward
            val clearedSet = p.godhood.clearedDivineBossIds + divineBoss.id
            val tier3Done = GameData.divineRealmBosses.filter { it.tierRank == DivineRank.TIER_3_GOD }.all { it.id in clearedSet }
            val tier2Done = GameData.divineRealmBosses.filter { it.tierRank == DivineRank.TIER_2_GOD }.all { it.id in clearedSet }
            val tier1Done = GameData.divineRealmBosses.filter { it.tierRank == DivineRank.TIER_1_MAIN_GOD }.all { it.id in clearedSet }
            val kingDone = GameData.divineRealmBosses.filter { it.tierRank == DivineRank.GOD_KING }.all { it.id in clearedSet }

            var nextRank = p.godhood.divineRank
            if (tier3Done && nextRank.ordinal < DivineRank.TIER_2_GOD.ordinal) nextRank = DivineRank.TIER_2_GOD
            if (tier2Done && nextRank.ordinal < DivineRank.TIER_1_MAIN_GOD.ordinal) nextRank = DivineRank.TIER_1_MAIN_GOD
            if (tier1Done && nextRank.ordinal < DivineRank.GOD_KING.ordinal) nextRank = DivineRank.GOD_KING
            if (kingDone && nextRank.ordinal < DivineRank.SUPREME_GOD_KING.ordinal) nextRank = DivineRank.SUPREME_GOD_KING

            var updatedTalents = talents
            var curSense = p.godhood.divineSense + 12
            val newClaimed = p.godhood.claimedRankRewards.toMutableSet()
            var promoNote = ""
            for (r in DivineRank.entries) {
                if (r.ordinal in DivineRank.TIER_2_GOD.ordinal..nextRank.ordinal && r.name !in newClaimed) {
                    newClaimed += r.name
                    val divReward = (r.promotionDivinityReward * p.difficulty.divinityMult).roundToInt().coerceAtLeast(r.promotionDivinityReward)
                    updatedTalents = updatedTalents.copy(divinityPoints = updatedTalents.divinityPoints + divReward)
                    curSense += r.divineSenseBonus
                    promoNote += " 【神阶晋升→${r.displayName}！+${divReward}神格点 · 神识+${r.divineSenseBonus}】"
                    if (r == DivineRank.TIER_1_MAIN_GOD && !p.godhood.secondaryLocked) {
                        promoNote += " 【已解锁「双神同堂 · 终极对战考核」！】"
                    }
                }
            }
            // Strictly preserve single primary god lock (do NOT auto-unlock all 6 gods)
            val nextPositions = p.godhood.unlockedPositions

            p = p.copy(
                heritageYears = p.heritageYears + heritageGain,
                godhood = p.godhood.copy(
                    divineRank = nextRank,
                    clearedDivineBossIds = clearedSet,
                    claimedRankRewards = newClaimed,
                    unlockedPositions = nextPositions,
                    positionExp = p.godhood.positionExp + posExpGain,
                    divineSense = curSense
                )
            )
            p = p.copy(
                rings = EndlessAndGodhoodEngine.ensureInnateGodRing(
                    p.rings, p.godhood.primaryPosition, p.godhood.secondaryPosition
                )
            )

            var lootNote = ""
            if (Random.nextFloat() < 0.85f) {
                val gDrop = CraftsmanAndGearEngine.generateSoulGuide(GameData.dungeonStages.lastIndex)
                val (gp, gMsg) = equipSoulGuideWithInheritance(p, gDrop, dismantleRefund = 120 + gDrop.grade * 40)
                p = gp
                lootNote += " $gMsg"
            }
            if (Random.nextFloat() < 0.60f) {
                val bDrop = GameData.generateSpiritBone(GameData.dungeonStages.lastIndex, divineBoss.template.element, yearsBonusMult * 1.15f)
                val (bp, bMsg) = equipBoneWithInheritance(p, bDrop)
                p = bp
                lootNote += " $bMsg"
            }
            val postStats = CombatEngine.computeDerivedStats(p, updatedTalents)
            p = p.copy(hp = postStats.maxHp, mp = postStats.maxMp)
            storage.saveAll(p, updatedTalents)
            val divineNotice = "斩破神界强敌【${divineBoss.template.name}】！+$totalGoldAwarded 金币 · +$posExpGain 神位经验 · +${CraftsmanAndGearEngine.formatYearsChinese(heritageGain)}底蕴！$promoNote$lootNote"
            _uiState.update {
                it.copy(
                    player = p,
                    talents = updatedTalents,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    isGodTrialCombat = false,
                    isDualGodTrialCombat = false,
                    pendingCombatBonusGold = 0,
                    lastBannerNotice = divineNotice,
                    screen = GameScreen.DIVINE_REALM
                )
            }
            return
        }

        audio.playVictory()

        var boneDrop: SpiritBone? = null
        var boneMsgNote = ""
        val eliteBoneChance = (0.45f + talents.fortuneHunterLv * 0.05f).coerceAtMost(0.85f)
        if (!isRepeatStorySpar && (enemy.template.isBoss || (enemy.template.isElite && Random.nextFloat() < eliteBoneChance))) {
            val rolledBone = GameData.generateSpiritBone(
                stageIndex = p.currentStageIndex,
                preferredElement = enemy.template.element,
                yearsBonusMult = yearsBonusMult
            )
            val beforeBone = p.bones[rolledBone.slot]
            val (updatedBoneP, bMsg) = equipBoneWithInheritance(p, rolledBone)
            p = updatedBoneP
            if (p.bones[rolledBone.slot] !== beforeBone && p.bones[rolledBone.slot]?.id == rolledBone.id) {
                boneDrop = p.bones[rolledBone.slot]
            }
            boneMsgNote = " $bMsg"
        }

        // Soul Guide (魂导器) loot drop (disabled on repeat Story Rival sparring to prevent farming)
        var guideDropNote = ""
        val guideDropChance = when {
            enemy.template.isBoss -> 0.85f
            enemy.template.isElite -> (0.42f + talents.fortuneHunterLv * 0.04f).coerceAtMost(0.75f)
            else -> 0.14f
        }
        if (!isRepeatStorySpar && Random.nextFloat() < guideDropChance) {
            val missingSlots = SoulGuideSlot.entries.filter { it !in p.soulGuides }
            val preferredSlot = if (missingSlots.isNotEmpty() && Random.nextFloat() < 0.72f) missingSlots.random() else null
            val droppedGuide = CraftsmanAndGearEngine.generateSoulGuide(
                stageIndex = p.currentStageIndex,
                slotOverride = preferredSlot
            )
            val (gp, gMsg) = equipSoulGuideWithInheritance(p, droppedGuide, dismantleRefund = 45 + droppedGuide.grade * 24)
            p = gp
            guideDropNote = " $gMsg"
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
            extraRefineNote = " （演武复战切磋：精进实战心得，不再重复发放经验、外附魂骨年限、赏金与装备掉落）"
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
            (if (!isRepeatStorySpar) "收获 +$totalGoldAwarded 金魂币" + (if (bonusGold > 0) "（含悬赏+$bonusGold）" else "") + "、+$totalExp 经验。" else "演武胜利！") +
            boneMsgNote +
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
                stageNotice += " 终极海神岛魔鲸王已伏诛！神界大门洞开，即刻开启【六大神考】登顶神王！"
            }
        }

        storage.saveAll(p, talents)

        if (shouldDropRing || (p.canUnlockNextRingSlot && !enemy.isSpiritMaster)) {
            val drop = CombatEngine.createRingDropFromEnemy(
                enemy = enemy,
                slotHint = p.activeRings.size.coerceAtMost(8),
                ownedSkillBaseNames = p.ownedSkillBaseNames,
                activeSoulElement = activeSoul.element,
                activeSoulName = activeSoul.name
            )
            scheduleDelayedRingCondenseSound(RingTier.fromYears(drop.years))
            _uiState.update {
                it.copy(
                    player = p,
                    dungeonNodes = nextNodes,
                    currentNodeId = nextNodeId,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    isGodTrialCombat = false,
                    isDualGodTrialCombat = false,
                    pendingCombatBonusGold = 0,
                    pendingRingDrop = drop,
                    pendingBoneDrop = boneDrop,
                    lastAbsorbMessage = null,
                    lastBannerNotice = stageNotice,
                    screen = GameScreen.RING_ABSORB
                )
            }
        } else {
            val nextScreen = if (p.currentStageIndex >= maxStageIdx && p.bossesSlain >= (maxStageIdx + 1) && p.godTrialPath == null && !p.godhood.unlocked) {
                GameScreen.GOD_TRIAL_SELECT
            } else GameScreen.DUNGEON_HUB
            _uiState.update {
                it.copy(
                    player = p,
                    dungeonNodes = nextNodes,
                    currentNodeId = nextNodeId,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    isGodTrialCombat = false,
                    isDualGodTrialCombat = false,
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
        var p = p0.copy(exp = p0.exp + expGain.coerceAtLeast(0))
        val soul = GameData.soulById(p.activeSoulId)
        while (p.exp >= p.expToNextLevel && p.level < 100 && !p.isLevelLocked) {
            val curLv = p.level
            val hpGain = 22 + curLv / 2 + when (soul.form) {
                SoulForm.BEAST -> 6
                SoulForm.PLANT -> 5
                else -> 0
            }
            val mpGain = 7 + (curLv / 18) * 2 + when (soul.form) {
                SoulForm.PLANT, SoulForm.SPECIAL -> 4
                else -> 0
            }
            val atkGain = 3 + curLv / 11 + when (soul.form) {
                SoulForm.TOOL -> 1
                SoulForm.BEAST -> if (curLv % 2 == 0) 1 else 0
                else -> 0
            }
            val defGain = 2 + curLv / 16 + when (soul.form) {
                SoulForm.TOOL, SoulForm.BEAST -> if (curLv % 3 == 0) 1 else 0
                else -> 0
            }
            val spdGain = if (curLv % (if (soul.form == SoulForm.SPECIAL) 3 else 4) == 0) 1 else 0
            p = p.copy(
                exp = p.exp - p.expToNextLevel,
                level = curLv + 1,
                maxHp = p.maxHp + hpGain,
                maxMp = p.maxMp + mpGain,
                baseAtk = p.baseAtk + atkGain,
                baseDef = p.baseDef + defGain,
                baseSpd = p.baseSpd + spdGain
            )
            val derived = CombatEngine.computeDerivedStats(p, talents)
            p = p.copy(
                hp = (p.hp + (derived.maxHp * 0.35f).roundToInt()).coerceAtMost(derived.maxHp),
                mp = (p.mp + (derived.maxMp * 0.35f).roundToInt()).coerceAtMost(derived.maxMp)
            )
        }
        if (p.level >= 100 && p.exp > 0) {
            val hAdd = (p.exp / 35).coerceAtLeast(5)
            val posAdd = if (p.godhood.unlocked) (p.exp / 45).coerceAtLeast(4) else 0
            p = p.copy(
                exp = 0,
                heritageYears = p.heritageYears + hAdd,
                godhood = if (posAdd > 0) p.godhood.copy(positionExp = p.godhood.positionExp + posAdd) else p.godhood
            )
        }
        return p
    }

    /**
     * Strict Douluo Canon ring absorption (Option A: permanent binding, no overwriting old rings):
     * - Strictly requires [PlayerState.canUnlockNextRingSlot] (1 new slot every 10 levels).
     * - Harmonizes Slot 6 (7th ring) to active Martial Soul element & Martial Soul Avatar skill.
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
            val activeSoul = GameData.soulById(p.activeSoulId)
            val isSeventh = slotIdx == 6
            val ringElem = if (isSeventh) activeSoul.element else drop.element
            val primarySkill = if (isSeventh) {
                GameEventsAndSkills.createMartialSoulAvatarSkill(activeSoul.element, drop.years, activeSoul.name)
            } else drop.skill
            val rawRing = SpiritRing(
                id = "ring_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
                slotIndex = slotIdx,
                years = drop.years,
                element = ringElem,
                secondaryElement = drop.secondaryElement,
                sourceBeast = drop.sourceBeast,
                skill = primarySkill,
                bonusSkill = drop.bonusSkill
            )
            val newRing = GameEventsAndSkills.ensureDualSkillForRing(
                ring = rawRing,
                excludeBaseNames = p.ownedSkillBaseNames + primarySkill.baseName,
                activeSoulElement = activeSoul.element,
                activeSoulName = activeSoul.name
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
            persistCurrentMode(p, state.talents, state.endlessRun)

            val realmNote = if (wasLevelLocked && !p.isLevelLocked) " 破境晋升【${p.realmTitle} Lv.${p.level}】！" else ""
            val seventhNote = if (isSeventh) " 第七魂环已与【${activeSoul.name}】共鸣觉醒【武魂真身】！" else ""
            val msg = "第${slotIdx + 1}魂环炼化成功！【${newRing.tier.displayName} · ${CraftsmanAndGearEngine.formatYearsChinese(newRing.years)}】魂技【${newRing.skill.name}】觉醒，魂力上限+$breakthroughMpBonus！$seventhNote$realmNote"
            val maxStage = GameData.dungeonStages.lastIndex
            _uiState.update {
                it.copy(
                    player = p,
                    pendingRingDrop = null,
                    lastBannerNotice = msg,
                    screen = if (p.currentStageIndex >= maxStage && p.bossesSlain >= (maxStage + 1) && p.godTrialPath == null && !p.godhood.unlocked) {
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
            persistCurrentMode(p, state.talents, state.endlessRun)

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
        persistCurrentMode(p, state.talents, state.endlessRun)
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
        val baseList = (if (p0.usingTwinSoul && p0.twinSoulId != null) p0.twinRings else p0.rings).toMutableList()
        if (ringIndex !in baseList.indices) return
        val target = baseList[ringIndex]
        if (target.isGodRing) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "第十先天神环随神阶自然升华，无需消耗底蕴温养！") }
            return
        }
        if (target.years >= 1_500_000) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "该魂环已达凡界年限上限（150 万年），无法继续温养！") }
            return
        }
        val cost = (target.years * 0.25f).roundToInt().coerceIn(200, 15_000)
        if (p0.heritageYears < cost) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "魂环底蕴不足！温养第${ringIndex + 1}环需 ${CraftsmanAndGearEngine.formatYearsChinese(cost)}底蕴（当前 ${CraftsmanAndGearEngine.formatYearsChinese(p0.heritageYears)}）。") }
            return
        }
        val gain = (cost * 0.55f).roundToInt().coerceIn(80, 4_500)
        val newYears = (target.years + gain).coerceAtMost(1_500_000)
        val activeSoul = GameData.soulById(p0.activeSoulId)
        val refreshedPrimary = if (target.slotIndex == 6) {
            GameEventsAndSkills.createMartialSoulAvatarSkill(activeSoul.element, newYears, activeSoul.name)
        } else {
            GameEventsAndSkills.refreshSkillForRingYears(target.skill, newYears, target.slotIndex, false)
        }
        val refreshedBonus = target.bonusSkill?.let {
            GameEventsAndSkills.refreshSkillForRingYears(it, newYears, target.slotIndex, true)
        }
        val upgradedRing = GameEventsAndSkills.ensureDualSkillForRing(
            ring = target.copy(
                years = newYears,
                element = if (target.slotIndex == 6) activeSoul.element else target.element,
                skill = refreshedPrimary,
                bonusSkill = refreshedBonus
            ),
            excludeBaseNames = p0.ownedSkillBaseNames,
            activeSoulElement = activeSoul.element,
            activeSoulName = activeSoul.name
        )
        baseList[ringIndex] = upgradedRing
        val updated = (if (p0.usingTwinSoul && p0.twinSoulId != null) p0.copy(twinRings = baseList) else p0.copy(rings = baseList))
            .copy(heritageYears = p0.heritageYears - cost)
        audio.playRingForge()
        persistCurrentMode(updated, state.talents, state.endlessRun)
        val bonusNote = if (target.bonusSkill == null && upgradedRing.bonusSkill != null) {
            " 突破十万年门槛，觉醒双魂技【${upgradedRing.bonusSkill.name}】！"
        } else ""
        _uiState.update {
            it.copy(
                player = updated,
                lastBannerNotice = "消耗 ${CraftsmanAndGearEngine.formatYearsChinese(cost)}底蕴温养第${ringIndex + 1}环，年限提升至 ${CraftsmanAndGearEngine.formatYearsChinese(newYears)}（${RingTier.fromYears(newYears).displayName}）！$bonusNote"
            )
        }
    }

    /** Craftsman: Enhance an equipped Spirit Bone (+0 -> +10) using Gold with Blessing pity (no destruction/downgrade). */
    fun enhanceSpiritBone(slot: BoneSlot) {
        val state = _uiState.value
        val p0 = state.player
        val bone = p0.bones[slot] ?: return
        if (bone.enhanceLevel >= CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "【${bone.name}】已达强化上限 +${bone.enhanceLevel}（满级 +${CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL}）！") }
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
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val oldDerived = CombatEngine.computeDerivedStats(p0, state.talents, endless = endlessOrNull)
        val rawPlayer = p0.copy(
            gold = p0.gold - cost,
            bones = p0.bones + (slot to updatedBone)
        )
        val newDerived = CombatEngine.computeDerivedStats(rawPlayer, state.talents, endless = endlessOrNull)
        val hpGain = (newDerived.maxHp - oldDerived.maxHp).coerceAtLeast(0)
        val nextPlayer = rawPlayer.copy(hp = (rawPlayer.hp + hpGain).coerceAtMost(newDerived.maxHp))
        if (outcome.succeeded) {
            audio.playRingForge()
        } else {
            audio.playFail()
        }
        persistCurrentMode(nextPlayer, state.talents, state.endlessRun)
        val notice = if (outcome.succeeded) {
            val pityTag = if (outcome.guaranteedByPity) "（祝福保底触发！）" else ""
            "✦ 锻造成功$pityTag【${updatedBone.name}】强化至 +${updatedBone.enhanceLevel}（消耗 $cost 金魂币）！"
        } else {
            "锻造未成，魂骨无损未降级！【${updatedBone.name}】工匠祝福值提升至 ${updatedBone.blessing}%（满100%必成）。"
        }
        _uiState.update { it.copy(player = nextPlayer, lastBannerNotice = notice) }
    }

    /** Craftsman: Enhance an equipped Soul Guide (+0 -> +10) using Gold with Blessing pity (no destruction/downgrade). */
    fun enhanceSoulGuide(slot: SoulGuideSlot) {
        val state = _uiState.value
        val p0 = state.player
        val guide = p0.soulGuides[slot] ?: return
        if (guide.enhanceLevel >= CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "【${guide.name}】已达强化上限 +${guide.enhanceLevel}（满级 +${CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL}）！") }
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
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val oldDerived = CombatEngine.computeDerivedStats(p0, state.talents, endless = endlessOrNull)
        val rawPlayer = p0.copy(
            gold = p0.gold - cost,
            soulGuides = p0.soulGuides + (slot to updatedGuide)
        )
        val newDerived = CombatEngine.computeDerivedStats(rawPlayer, state.talents, endless = endlessOrNull)
        val hpGain = (newDerived.maxHp - oldDerived.maxHp).coerceAtLeast(0)
        val nextPlayer = rawPlayer.copy(hp = (rawPlayer.hp + hpGain).coerceAtMost(newDerived.maxHp))
        if (outcome.succeeded) {
            audio.playRingForge()
        } else {
            audio.playFail()
        }
        persistCurrentMode(nextPlayer, state.talents, state.endlessRun)
        val notice = if (outcome.succeeded) {
            val pityTag = if (outcome.guaranteedByPity) "（祝福保底触发！）" else ""
            "✦ 淬炼成功$pityTag【${updatedGuide.name}】强化至 +${updatedGuide.enhanceLevel}（消耗 $cost 金魂币）！"
        } else {
            "淬炼未成，魂导器无损未降级！【${updatedGuide.name}】工匠祝福值提升至 ${updatedGuide.blessing}%（满100%必成）。"
        }
        _uiState.update { it.copy(player = nextPlayer, lastBannerNotice = notice) }
    }

    /** Craftsman: Forge a new Soul Guide with +0 base quality comparison & 100% lossless enhancement inheritance. */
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
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val oldDerived = CombatEngine.computeDerivedStats(p0, state.talents, endless = endlessOrNull)
        val paidPlayer = p0.copy(
            gold = p0.gold - cost,
            craftForgePity = nextPities.first,
            craftLegendaryPity = nextPities.second
        )
        val (equippedPlayer, eqNotice) = equipSoulGuideWithInheritance(
            player = paidPlayer,
            newGuide = forged,
            dismantleRefund = (cost * 0.45f).roundToInt()
        )
        val newDerived = CombatEngine.computeDerivedStats(equippedPlayer, state.talents, endless = endlessOrNull)
        val hpGain = (newDerived.maxHp - oldDerived.maxHp).coerceAtLeast(0)
        val nextPlayer = equippedPlayer.copy(hp = (equippedPlayer.hp + hpGain).coerceAtMost(newDerived.maxHp))
        if (quality == SoulGuideQuality.LEGENDARY || quality == SoulGuideQuality.EPIC) {
            audio.playLevelUp()
        } else {
            audio.playRingForge()
        }
        persistCurrentMode(nextPlayer, state.talents, state.endlessRun)
        _uiState.update { it.copy(player = nextPlayer, lastBannerNotice = eqNotice) }
    }

    /** Instant local quick-save with explicit mode isolation (never overwrites mainline from Endless). */
    fun quickSave() {
        val s = _uiState.value
        if (s.endlessRun.active) {
            storage.saveEndlessRun(s.player, s.endlessRun)
            storage.saveAll(if (s.hasSavedRun) storage.loadPlayer() else null, s.talents)
            audio.playCoinBuy()
            _uiState.update {
                it.copy(lastBannerNotice = "✓ 无尽存档成功！已保存【第 ${s.endlessRun.currentFloor} 层 · Lv.${s.player.level}】进度。")
            }
            return
        }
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
            val (updatedP, msg) = equipBoneWithInheritance(p, bone)
            p = updatedP
            return msg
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
                val postDerived = CombatEngine.computeDerivedStats(p, state.talents)
                p = p.copy(mp = (p.mp + (postDerived.maxMp * 0.40f).roundToInt()).coerceAtMost(postDerived.maxMp))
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
                val (healedP, gainedHp) = if (healRatio >= 0.99f) {
                    p.copy(hp = curedStats.maxHp) to (curedStats.maxHp - p.hp).coerceAtLeast(0)
                } else {
                    healPlayer(p, curedStats, (curedStats.maxHp * 0.72f * healRatio).roundToInt())
                }
                p = healedP.copy(mp = curedStats.maxMp)
                notice = if (healRatio >= 0.99f) {
                    "篝火调息完毕！生命、魂力重回巅峰，越级吸收留下的反噬暗伤已彻底痊愈！"
                } else {
                    "篝火调息完毕！回复 $gainedHp 气血与满额魂力，并彻底清除了反噬暗伤！"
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
        persistCurrentMode(p, state.talents, state.endlessRun)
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
                val (updatedP, boneMsg) = equipBoneWithInheritance(p, b)
                p = updatedP
                notice = "撬开魂骨秘匣：$boneMsg"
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

        persistCurrentMode(p, state.talents, state.endlessRun)
        val updatedStock = state.merchantItems.map { if (it.id == itemId) it.copy(purchased = true) else it }
        _uiState.update { it.copy(player = p, merchantItems = updatedStock, lastBannerNotice = notice) }
    }

    fun toggleTwinMartialSoul() {
        val state = _uiState.value
        val p = state.player
        if (p.twinSoulId == null) return
        audio.playTwinSoulSwap()
        val rawToggled = p.copy(usingTwinSoul = !p.usingTwinSoul)
        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val derived = CombatEngine.computeDerivedStats(
            player = rawToggled,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = state.luanPiFengStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val toggled = rawToggled.copy(
            hp = rawToggled.hp.coerceAtMost(derived.maxHp),
            mp = rawToggled.mp.coerceAtMost(derived.maxMp)
        )
        persistCurrentMode(toggled, state.talents, state.endlessRun)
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
        val mainlineForMeta = when {
            state.endlessRun.active -> if (state.hasSavedRun) storage.loadPlayer() else null
            state.hasSavedRun -> state.player
            else -> null
        }
        storage.saveAll(mainlineForMeta, next)
        _uiState.update { it.copy(talents = next) }
    }

    private fun handleDefeat(player: PlayerState) {
        cancelEnemyTurnJob()
        audio.setCombatTension(false, false)
        audio.playDefeat()
        val stNow = _uiState.value
        if (stNow.endlessRun.active) {
            val clearedFloor = stNow.endlessRun.bestFloorThisRun
                .coerceAtLeast(stNow.endlessRun.currentFloor - 1)
            val normP = normalizePlayerOnCombatExit(player, stNow.talents, stNow.endlessRun, stNow.avatarTurns > 0)
            val bestUpdatedPlayer = when (stNow.endlessRun.modeType) {
                EndlessModeType.ROGUELIKE_CLIMB ->
                    normP.copy(endlessBestClimb = maxOf(normP.endlessBestClimb, clearedFloor))
                EndlessModeType.GOD_KING_APEX ->
                    normP.copy(endlessBestApex = maxOf(normP.endlessBestApex, clearedFloor))
            }
            storage.recordEndlessBestFloor(stNow.endlessRun.modeType, clearedFloor)
            if (clearedFloor >= 1) {
                submitEndlessEntryAsync(bestUpdatedPlayer, stNow.endlessRun.copy(bestFloorThisRun = clearedFloor), clearedFloor)
            }
            val earned = if (clearedFloor >= 1) ((clearedFloor / 5) + 1).coerceAtLeast(1) else 0
            val newTalents = stNow.talents.copy(divinityPoints = stNow.talents.divinityPoints + earned)
            storage.clearEndlessRun()
            val mainlinePlayer = if (stNow.hasSavedRun) storage.loadPlayer() else null
            storage.saveAll(mainlinePlayer, newTalents)
            _uiState.update {
                it.copy(
                    player = bestUpdatedPlayer,
                    talents = newTalents,
                    endlessRun = EndlessRunState(),
                    hasEndlessRun = false,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    isGodTrialCombat = false,
                    isDualGodTrialCombat = false,
                    pendingCombatBonusGold = 0,
                    screen = GameScreen.DEFEAT,
                    lastBannerNotice = if (clearedFloor >= 1) {
                        "无尽深渊止步第 ${stNow.endlessRun.currentFloor} 层（最高破关第 $clearedFloor 层），已记录至【${stNow.endlessRun.modeType.displayName}】并沉淀 +$earned 点轮回神格点！"
                    } else {
                        "无尽深渊止步第 ${stNow.endlessRun.currentFloor} 层，调整魂环与策略再战深渊！"
                    }
                )
            }
            return
        }

        // Story Rival / Divine Realm Boss / Dual-God Trial defeat: preserve save & recover gracefully instead of wiping mainline!
        val enemy = stNow.combatEnemy
        val isDivineBossFight = enemy != null && GameData.divineBossById(enemy.template.id) != null
        val isStoryRivalFight = enemy != null && enemy.template.storyRivalId != null
        if (stNow.isDualGodTrialCombat || isDivineBossFight || isStoryRivalFight) {
            val normP = normalizePlayerOnCombatExit(player, stNow.talents, null, stNow.avatarTurns > 0)
            val derived = CombatEngine.computeDerivedStats(normP, stNow.talents)
            val recoveredP = normP.copy(
                hp = (derived.maxHp * 0.50f).roundToInt().coerceAtLeast(1),
                mp = (derived.maxMp * 0.50f).roundToInt().coerceAtLeast(0),
                shield = 0
            )
            storage.saveAll(recoveredP, stNow.talents)
            val targetScreen = if (stNow.isDualGodTrialCombat || isDivineBossFight) GameScreen.DIVINE_REALM else GameScreen.DUNGEON_HUB
            val defeatNote = when {
                stNow.isDualGodTrialCombat -> "【双神同堂考核】暂未克敌！已保全神祇本源并恢复 50% 气血魂力，重整魂骨与神技后再战！"
                isDivineBossFight -> "【神界征途】不敌【${enemy?.template?.name ?: "神界强敌"}】！神躯自动归位恢复 50% 状态，存档无损！"
                else -> "【原著强敌演武】惜败于【${enemy?.template?.name ?: "强敌"}】！已调息恢复 50% 气血魂力，可随时再战！"
            }
            _uiState.update {
                it.copy(
                    player = recoveredP,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    isGodTrialCombat = false,
                    isDualGodTrialCombat = false,
                    pendingCombatBonusGold = 0,
                    screen = targetScreen,
                    lastBannerNotice = defeatNote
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
                shatterCooldown = 0,
                avatarTurns = 0,
                avatarRingTier = null,
                armorCheatDeathUsed = false,
                isGodTrialCombat = false,
                isDualGodTrialCombat = false,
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
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = state.luanPiFengStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val (rawDmg, isCrit) = EndlessAndGodhoodEngine.calculateDivineSkillDamage(
            atk = stats.atk,
            position = pos,
            enemyDef = enemy.def,
            critChance = stats.critChance,
            critMult = stats.critMultiplier,
            skillDmgBonus = stats.skillDmgBonus,
            divineRank = g.divineRank,
            resonanceLv = g.divineResonanceLv
        )
        audio.playRingSkillCast(RingTier.GOD_RING, pos.element, true)

        var workingPlayer = player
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
                newStatus = newStatus.copy(burnStacks = (newStatus.burnStacks + 3).coerceAtMost(8), burnAtkSnapshot = stats.baseNonBurstAtk)
                val (shieldP, _) = grantPlayerShield(workingPlayer, stats, (stats.maxHp * 0.22f).roundToInt(), state.endlessRun)
                workingPlayer = shieldP
            }
            GodPosition.RAKSHASA_GOD -> {
                newStatus = newStatus.copy(poisonStacks = (newStatus.poisonStacks + 3).coerceAtMost(9), armorShredTurns = 2)
                val vampAmt = (rawDmg * 0.25f).roundToInt().coerceIn(25, (stats.maxHp * 0.30f).roundToInt().coerceAtLeast(25))
                val (healedP, _) = healPlayer(workingPlayer, stats, vampAmt, state.endlessRun)
                workingPlayer = healedP
            }
            GodPosition.LIFE_GOD -> {
                val (healedP, _) = healPlayer(workingPlayer, stats, (stats.maxHp * 0.30f).roundToInt(), state.endlessRun)
                workingPlayer = healedP
                val (cs, _) = tryApplyHardControl(enemy, newStatus, ControlKind.ROOT, 0.90f)
                newStatus = cs
            }
            GodPosition.DESTRUCTION_GOD -> {
                newStatus = newStatus.copy(armorShredTurns = 2)
                val (cs, _) = tryApplyHardControl(enemy, newStatus, ControlKind.STUN, 0.85f)
                newStatus = cs
            }
        }

        val asuraIgnoreShield = pos == GodPosition.ASURA_GOD
        val asuraBreakBonus = if (pos == GodPosition.ASURA_GOD) 0.35f else 0f
        var (damagedEnemy, dealt) = applyDamageToEnemy(
            enemy = enemy.copy(status = newStatus),
            rawDmg = rawDmg,
            ringTier = RingTier.GOD_RING,
            extraShieldBreakMult = 1.5f + stats.shieldBreakBonus + asuraBreakBonus,
            ignoreShield = asuraIgnoreShield
        )
        val (destEnemy, _) = applyDestructionCritProc(workingPlayer, stats, damagedEnemy, isCrit)
        damagedEnemy = destEnemy
        workingPlayer = applyBloodyMaryVamp(workingPlayer, stats, dealt, state.endlessRun)
        val updatedGod = g.copy(
            divinePower = (g.divinePower - pos.divineCost).coerceAtLeast(0),
            divineSkillCooldown = 2,
            positionExp = g.positionExp + 20
        )
        val updatedPlayer = workingPlayer.copy(godhood = updatedGod)

        emitVfx(
            kind = VfxKind.DIVINE_SKILL,
            element = pos.element,
            toEnemy = true,
            intensity = 1.65f,
            skillLabel = pos.divineSkillName,
            godPosition = pos
        )
        emitPopup(if (isCrit) "神技暴击 -$dealt!" else "神技 -$dealt", isOnEnemy = true, isCrit = true, colorHex = 0xFFFFE57F)
        appendLog("【${pos.displayName} · ${pos.divineSkillName}】降临神罚，爆斩 $dealt 毁灭神伤！")
        finalizePlayerAction(updatedPlayer, damagedEnemy, allowArtifactFollowup = false, justSetDivineSkillCd = true)
    }

    /** Active Super Artifact Ultimate Skill (40 Divine Power, 3T Cooldown, bespoke 6-artifact mechanics & giant phantom VFX). */
    fun playerCastSuperArtifactSkill() {
        val state = _uiState.value
        if (state.screen != GameScreen.COMBAT || !state.isPlayerTurn || state.combatEnemy == null) return
        val player = state.player
        val enemy = state.combatEnemy
        val g = player.godhood
        val artifact = g.superArtifact
        if (!g.unlocked || artifact == null) return
        if (g.artifactSkillCooldown > 0) {
            audio.playSkillCooldownDenied()
            appendLog("神器技【${artifact.activeSkillName}】冷却中（剩 ${g.artifactSkillCooldown} 回合）。")
            return
        }
        val cost = artifact.activeDivineCost
        if (g.divinePower < cost) {
            audio.playFail()
            appendLog("神力不足！驱动【${artifact.displayName} · ${artifact.activeSkillName}】需 $cost 点神力。")
            return
        }

        val endlessOrNull = if (state.endlessRun.active) state.endlessRun else null
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = state.luanPiFengStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val (baseDmg, rolledCrit) = EndlessAndGodhoodEngine.calculateSuperArtifactActiveSkillDamage(
            atk = stats.atk,
            artifact = artifact,
            enemyDef = enemy.def,
            critChance = stats.critChance,
            critMult = stats.critMultiplier,
            skillDmgBonus = stats.skillDmgBonus,
            divineRank = g.divineRank,
            enemyLevel = enemy.level,
            enemyHpRatio = enemy.hp.toFloat() / enemy.maxHp.coerceAtLeast(1).toFloat()
        )
        var rawDmg = baseDmg
        var isCrit = rolledCrit
        var workingPlayer = player
        var workingEnemy = enemy
        var newStatus = enemy.status
        var ignoreShield = false
        var extraNote = ""

        when (artifact) {
            SuperArtifact.SEA_GOD_TRIDENT -> {
                val (cs, applied) = tryApplyHardControl(workingEnemy, newStatus, ControlKind.FREEZE, 0.95f)
                newStatus = cs
                val (shP, shAdded) = grantPlayerShield(workingPlayer, stats, (stats.maxHp * 0.18f).roundToInt(), state.endlessRun)
                workingPlayer = shP.copy(mp = (shP.mp + (stats.maxMp * 0.15f).roundToInt()).coerceAtMost(stats.maxMp))
                extraNote = " 冻结海渊${if (applied != null) "命中" else "遭抗"}，凝盾 +$shAdded 并回蓝 15%！"
            }
            SuperArtifact.ASURA_DEMON_SWORD -> {
                ignoreShield = true
                if (workingEnemy.hp < (workingEnemy.maxHp * 0.40f)) {
                    rawDmg = (rawDmg * 1.35f).roundToInt()
                    extraNote = " 触发修罗斩杀 +35%！"
                }
                newStatus = newStatus.copy(armorShredTurns = maxOf(newStatus.armorShredTurns, 2))
            }
            SuperArtifact.ANGEL_HOLY_SWORD -> {
                val (healedP, hGain) = healPlayer(workingPlayer, stats, (stats.maxHp * 0.22f).roundToInt(), state.endlessRun)
                workingPlayer = healedP
                workingEnemy = workingEnemy.copy(vulnerableTurns = maxOf(workingEnemy.vulnerableTurns, 2))
                newStatus = newStatus.copy(burnStacks = (newStatus.burnStacks + 2).coerceAtMost(8), burnAtkSnapshot = stats.baseNonBurstAtk)
                extraNote = " 圣光自愈 +$hGain，施加 2 回合易伤(+18%)！"
            }
            SuperArtifact.RAKSHASA_SCYTHE -> {
                newStatus = newStatus.copy(
                    poisonStacks = (newStatus.poisonStacks + 4).coerceAtMost(9),
                    curseTurns = maxOf(newStatus.curseTurns, 2)
                )
                extraNote = " 叠加 4 层罗刹剧毒并诅咒 2 回合！"
            }
            SuperArtifact.LIFE_ANCIENT_TREE -> {
                val (healedP, hGain) = healPlayer(workingPlayer, stats, (stats.maxHp * 0.28f).roundToInt(), state.endlessRun)
                val (shP, shGain) = grantPlayerShield(healedP, stats, (stats.maxHp * 0.22f).roundToInt(), state.endlessRun)
                workingPlayer = shP
                extraNote = " 生命复苏 +$hGain HP，森罗护盾 +$shGain！"
            }
            SuperArtifact.DESTRUCTION_SCEPTER -> {
                val shBreak = (workingEnemy.shield * 0.60f).roundToInt()
                workingEnemy = workingEnemy.copy(shield = (workingEnemy.shield - shBreak).coerceAtLeast(0))
                if (!isCrit) {
                    isCrit = true
                    rawDmg = (rawDmg * stats.critMultiplier).roundToInt()
                }
                newStatus = newStatus.copy(armorShredTurns = maxOf(newStatus.armorShredTurns, 2))
                extraNote = if (shBreak > 0) " 紫雷碎盾 -$shBreak 并必定暴击！" else " 毁灭紫雷必定暴击并破甲 2 回合！"
            }
        }

        audio.playSuperArtifactCast()
        var (damagedEnemy, dealt) = applyDamageToEnemy(
            enemy = workingEnemy.copy(status = newStatus),
            rawDmg = rawDmg,
            ringTier = RingTier.GOD_RING,
            extraShieldBreakMult = 1.65f + stats.shieldBreakBonus,
            ignoreShield = ignoreShield
        )
        if (artifact == SuperArtifact.ASURA_DEMON_SWORD || artifact == SuperArtifact.RAKSHASA_SCYTHE) {
            val vamp = (dealt * 0.20f).roundToInt().coerceIn(20, (stats.maxHp * 0.28f).roundToInt().coerceAtLeast(20))
            val (vp, _) = healPlayer(workingPlayer, stats, vamp, state.endlessRun)
            workingPlayer = vp
        }
        val (destEnemy, _) = applyDestructionCritProc(workingPlayer, stats, damagedEnemy, isCrit)
        damagedEnemy = destEnemy
        workingPlayer = applyBloodyMaryVamp(workingPlayer, stats, dealt, state.endlessRun)

        val updatedGod = g.copy(
            divinePower = (g.divinePower - cost).coerceAtLeast(0),
            artifactSkillCooldown = artifact.activeCooldown,
            positionExp = g.positionExp + 15
        )
        val updatedPlayer = workingPlayer.copy(godhood = updatedGod)

        emitVfx(
            kind = VfxKind.SUPER_ARTIFACT_SKILL,
            element = g.primaryPosition.element,
            toEnemy = true,
            intensity = 1.80f,
            skillLabel = "${artifact.displayName} · ${artifact.activeSkillName}",
            godPosition = g.primaryPosition,
            superArtifact = artifact
        )
        emitPopup(if (isCrit) "神器暴击 -$dealt!" else "神器技 -$dealt", isOnEnemy = true, isCrit = true, colorHex = artifact.accentHex)
        appendLog("【超神器 · ${artifact.displayName}】解放【${artifact.activeSkillName}】轰出 $dealt 伤害！$extraNote")
        finalizePlayerAction(updatedPlayer, damagedEnemy, allowArtifactFollowup = false, justSetArtifactCd = true)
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
        emitVfx(
            kind = VfxKind.DOMAIN_EXPAND,
            element = pos.element,
            toEnemy = false,
            intensity = 1.45f,
            skillLabel = pos.domainName,
            godPosition = pos
        )
        emitPopup("展开 ${pos.domainName}!", isOnEnemy = false, isCrit = true, colorHex = pos.accentHex)
        appendLog("神威扩散——【${pos.domainName}】已展开（持续 4 回合）：${pos.domainDesc}")
        val updatedPlayer = state.player.copy(godhood = expanded)
        _uiState.update { it.copy(player = updatedPlayer) }
    }

    fun playerSwapGodPosition() {
        val state = _uiState.value
        val g = state.player.godhood
        val swapped = EndlessAndGodhoodEngine.swapGodPosition(g)
        if (swapped == null) {
            audio.playSkillCooldownDenied()
            val msg = if (g.positionSwapCooldown > 0) "神位切换冷却中（剩 ${g.positionSwapCooldown} 回合）！" else "尚未通过【双神同堂 · 终极对战考核】解锁第二神位！"
            if (state.screen == GameScreen.COMBAT) appendLog(msg) else _uiState.update { it.copy(lastBannerNotice = msg) }
            return
        }
        audio.playUiTap()
        val updatedPlayer = state.player.copy(godhood = swapped)
        val msg = "双神流转！切换主神位为【${swapped.primaryPosition.displayName}】· 超神器【${swapped.superArtifact?.displayName ?: "神兵"}】与神装共鸣！"
        if (state.screen == GameScreen.COMBAT) {
            appendLog(msg)
        } else {
            persistCurrentMode(updatedPlayer, state.talents, state.endlessRun)
        }
        _uiState.update { it.copy(player = updatedPlayer, lastBannerNotice = msg) }
    }

    /** Lock the single second GodPosition target for the Dual-God Trial (irreversible once locked). */
    fun lockDualGodTarget(target: GodPosition) {
        val state = _uiState.value
        val newGodhood = EndlessAndGodhoodEngine.lockDualGodTarget(state.player.godhood, target)
        if (newGodhood == state.player.godhood) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "当前无法锁定【${target.displayName}】作为双神考核目标！") }
            return
        }
        val updated = state.player.copy(godhood = newGodhood)
        audio.playRingForge()
        persistCurrentMode(updated, state.talents, state.endlessRun)
        _uiState.update {
            it.copy(
                player = updated,
                lastBannerNotice = "已永久锁定第二神位考核目标：【${target.displayName}】！击败「双神同堂 · 终极对战考核」即可执掌双神共鸣！"
            )
        }
    }

    /** Launch the 2-phase fused Dual-God Trial Boss fight ("双神同堂 · 终极对战考核"). */
    fun startDualGodTrialBattle() {
        val state = _uiState.value
        val p = state.player
        val g = p.godhood
        if (!g.canChallengeDualGodTrial || state.endlessRun.active) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "需晋升至【一级主神】并锁定第二神位目标后，方可开启双神同堂考核！") }
            return
        }
        val target = g.pendingDualGodTarget ?: return
        val bossTemplate = EndlessAndGodhoodEngine.createDualGodTrialBoss(g.primaryPosition, target)
        val boss = CombatEngine.spawnEnemy(
            template = bossTemplate,
            playerLevel = p.level,
            stageIndex = GameData.dungeonStages.lastIndex,
            difficulty = p.difficulty
        )
        startCombat(
            node = null,
            elite = true,
            boss = true,
            customEnemy = boss,
            godTrial = false,
            dualGodTrial = true,
            audioMode = "GOD_TRIAL"
        )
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
        val stats = CombatEngine.computeDerivedStats(
            player = player,
            talents = state.talents,
            shatterBuffTurns = state.shatterBuffTurns,
            luanPiFengStacks = state.luanPiFengStacks,
            evasionBoostTurns = state.evasionBoostTurns,
            endless = endlessOrNull,
            avatarActive = state.avatarTurns > 0
        )
        val rawBurst = (stats.atk * 1.95f).roundToInt().coerceAtLeast(180)
        val slicedShield = (enemy.shield * 0.50f).roundToInt()
        val newEnemyBase = enemy.copy(
            shield = (enemy.shield - slicedShield).coerceAtLeast(0),
            status = enemy.status.copy(
                armorShredTurns = 2,
                poisonStacks = (enemy.status.poisonStacks + 2).coerceAtMost(9)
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
            val req = if (state.player.godhood.divineRank.sublimationHalfCost) "2,500" else "5,000"
            _uiState.update {
                it.copy(lastBannerNotice = "升华百万年魂环需神祇解锁、选定十万年普通魂环并消耗 $req 年魂环底蕴！")
            }
            return
        }
        val (promoted, msg) = res
        audio.playGodAscension()
        persistCurrentMode(promoted, state.talents, state.endlessRun)
        _uiState.update { it.copy(player = promoted, lastBannerNotice = msg) }
    }

    // ==================== MAINLINE POST-GODHOOD DIVINE REALM (五重神阶) ====================

    fun challengeDivineBoss(bossId: String) {
        val state = _uiState.value
        val p = state.player
        if (!p.godhood.unlocked || state.endlessRun.active) {
            audio.playFail()
            return
        }
        val bossDef = GameData.divineBossById(bossId) ?: return
        if (p.godhood.divineRank.ordinal < bossDef.tierRank.ordinal) {
            audio.playFail()
            _uiState.update {
                it.copy(lastBannerNotice = "需晋升至【${bossDef.tierRank.displayName}】方可挑战【${bossDef.template.name}】！")
            }
            return
        }
        val enemy = CombatEngine.spawnEnemy(
            template = bossDef.template,
            playerLevel = 100 + bossDef.tierRank.ordinal * 8,
            stageIndex = GameData.dungeonStages.lastIndex,
            difficulty = p.difficulty
        )
        startCombat(
            node = null,
            elite = true,
            boss = true,
            customEnemy = enemy,
            godTrial = false,
            audioMode = "GOD_TRIAL",
            bonusGold = bossDef.goldReward
        )
    }

    fun selectGodPositions(primary: GodPosition, secondary: GodPosition? = null) {
        val state = _uiState.value
        val g = state.player.godhood
        if (!g.unlocked) {
            audio.playFail()
            return
        }
        // Respect permanent single primary god lock: only allow swapping between unlocked primary/secondary pair
        if (g.primaryLocked && primary != g.primaryPosition && primary != g.secondaryPosition) {
            audio.playFail()
            _uiState.update { it.copy(lastBannerNotice = "主神位【${g.primaryPosition.displayName}】已永久锁定，无法自由切换至未考核神位！") }
            return
        }
        if (primary == g.secondaryPosition && g.secondaryPosition != null) {
            playerSwapGodPosition()
            return
        }
        if (secondary != null && g.secondaryPosition == null && g.canChallengeDualGodTrial && g.pendingDualGodTarget == null) {
            lockDualGodTarget(secondary)
            return
        }
        audio.playUiTap()
    }

    fun finalizeGodKingReincarnation() {
        cancelEnemyTurnJob()
        val state = _uiState.value
        if (state.screen != GameScreen.DIVINE_REALM) return
        val p = state.player
        if (!p.godhood.unlocked && !p.ascendedGodKing) return
        val bonusDivinity = when (p.godhood.divineRank) {
            DivineRank.SUPREME_GOD_KING -> 30
            DivineRank.GOD_KING -> 18
            DivineRank.TIER_1_MAIN_GOD -> 12
            DivineRank.TIER_2_GOD -> 8
            else -> 6
        }
        val earned = (bonusDivinity * p.difficulty.divinityMult).roundToInt().coerceAtLeast(4)
        // totalGodAscensions was already incremented upon completing God Trial #9
        val updatedTalents = state.talents.copy(
            divinityPoints = state.talents.divinityPoints + earned
        )
        audio.setCombatTension(false, false)
        audio.playGodAscension()
        storage.clearActiveRun()
        storage.saveAll(null, updatedTalents)
        _uiState.update {
            it.copy(
                player = p,
                talents = updatedTalents,
                hasSavedRun = false,
                combatEnemy = null,
                ringSkillCooldowns = emptyMap(),
                shatterCooldown = 0,
                avatarTurns = 0,
                avatarRingTier = null,
                armorCheatDeathUsed = false,
                isGodTrialCombat = false,
                isDualGodTrialCombat = false,
                pendingCombatBonusGold = 0,
                screen = GameScreen.VICTORY_GOD_KING,
                lastBannerNotice = "圆满归位！携【${p.godhood.divineRank.displayName}】神威转世重修，额外铭刻 +$earned 轮回神格点！"
            )
        }
    }

    // ==================== V10.0 ENDLESS ABYSS MODE & LEADERBOARD ====================

    fun startEndlessMode(modeType: EndlessModeType) {
        cancelEnemyTurnJob()
        audio.playLevelUp()
        val state = _uiState.value
        val soulId = if (state.endlessRun.active) {
            storage.loadPlayer()?.martialSoulId?.ifBlank { null } ?: state.player.martialSoulId.ifBlank { "blue_silver_grass" }
        } else {
            state.player.martialSoulId.ifBlank { "blue_silver_grass" }
        }

        var endlessPlayer = when (modeType) {
            EndlessModeType.ROGUELIKE_CLIMB -> {
                EndlessAndGodhoodEngine.createRoguelikeStartPlayer(soulId, state.talents)
            }
            EndlessModeType.GOD_KING_APEX -> {
                val mainlinePlayer = if (state.hasSavedRun) storage.loadPlayer() else null
                val sourcePlayer = mainlinePlayer ?: if (!state.endlessRun.active) state.player else null
                val baseCarry = if (sourcePlayer != null && (sourcePlayer.ascendedGodKing || sourcePlayer.level >= 70)) {
                    sourcePlayer
                } else {
                    val starter = EndlessAndGodhoodEngine.createRoguelikeStartPlayer(soulId, state.talents)
                    val apexSoul = GameData.soulById(starter.martialSoulId)
                    val presetAges = listOf(4_000, 8_000, 15_000, 28_000, 45_000, 68_000, 88_000, 100_000, 120_000)
                    val used = mutableSetOf<String>()
                    val nineRings = presetAges.mapIndexed { idx, yrs ->
                        val elem = if (idx == 6 || idx % 3 == 0) apexSoul.element else GameData.enemyTemplates[idx % GameData.enemyTemplates.size].element
                        val s1 = if (idx == 6) {
                            GameEventsAndSkills.createMartialSoulAvatarSkill(apexSoul.element, yrs, apexSoul.name)
                        } else {
                            GameData.generateSkillForElement(elem, yrs, idx, isBonus = false, excludeBaseNames = used)
                        }
                        used += s1.baseName
                        val rawRing = SpiritRing("apex_$idx", idx, yrs, elem, apexSoul.element, "神渊圣兽", s1, null)
                        GameEventsAndSkills.ensureDualSkillForRing(
                            ring = rawRing,
                            excludeBaseNames = used,
                            activeSoulElement = apexSoul.element,
                            activeSoulName = apexSoul.name
                        ).also { r ->
                            r.bonusSkill?.let { used += it.baseName }
                        }
                    }
                    starter.copy(
                        level = 100,
                        maxHp = 3_400,
                        hp = 3_400,
                        maxMp = 1_050,
                        mp = 1_050,
                        baseAtk = 310,
                        baseDef = 175,
                        baseSpd = 56,
                        baseCrit = 0.24f,
                        rings = nineRings,
                        ascendedGodKing = true,
                        hiddenWeapons = 2,
                        spiritTool = EndlessAndGodhoodEngine.generateSpiritTool(15, ToolRarity.LEGENDARY)
                    )
                }
                val apexPrepared = if (baseCarry.godhood.unlocked) {
                    baseCarry.copy(
                        rings = EndlessAndGodhoodEngine.ensureInnateGodRing(
                            baseCarry.rings,
                            baseCarry.godhood.primaryPosition,
                            baseCarry.godhood.secondaryPosition
                        )
                    )
                } else {
                    EndlessAndGodhoodEngine.activateGodhoodForPlayer(baseCarry, state.talents)
                }
                apexPrepared.copy(phoenixRebirthUsed = false)
            }
        }

        endlessPlayer = endlessPlayer.copy(
            phoenixRebirthUsed = false,
            endlessBestClimb = maxOf(storage.getEndlessBestClimb(), state.player.endlessBestClimb),
            endlessBestApex = maxOf(storage.getEndlessBestApex(), state.player.endlessBestApex)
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
                avatarTurns = 0,
                avatarRingTier = null,
                combatLogs = listOf("已开启【${modeType.displayName}】，踏入第 1 层深渊试炼！"),
                lastBannerNotice = "欢迎进入无尽深渊 · ${modeType.displayName}！",
                screen = GameScreen.ENDLESS_HUB
            )
        }
    }

    fun continueEndlessMode() {
        cancelEnemyTurnJob()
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
                avatarTurns = 0,
                avatarRingTier = null,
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
        cancelEnemyTurnJob()
        val resetP = p.copy(
            shield = 0,
            godhood = resetGodhoodCombatState(p.godhood)
        )
        val stats = CombatEngine.computeDerivedStats(resetP, _uiState.value.talents, endless = endless)
        val angelPct = if (resetP.activeSoulId == "six_winged_angel") 0.12f else 0f
        val seaArmorPct = if (hasDivineArmor(resetP, DivineArmor.SEA_GOD_ARMOR)) 0.18f else 0f
        val rawOpening = (stats.maxHp * (angelPct + seaArmorPct + stats.openingShieldPct) * (1f + stats.shieldBoostPct)).roundToInt()
        val (updatedP, openingShield) = if (rawOpening > 0) {
            grantPlayerShield(resetP, stats, rawOpening, endless)
        } else resetP to 0

        audio.setCombatTension(enraged = false, lowHp = updatedP.hp < (stats.maxHp * 0.30f))
        audio.playEncounterStart(isBoss = enemy.template.isBoss)
        val logs = buildList {
            add("踏入无尽深渊第 ${endless.currentFloor} 层，迎战【${enemy.template.name}】(Lv.${enemy.level})！")
            if (openingShield > 0) add("【护身罡气】开战自动凝结 $openingShield 点护盾！")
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
                shatterCooldown = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                avatarTurns = 0,
                avatarRingTier = null,
                armorCheatDeathUsed = false,
                pendingCombatBonusGold = bonusGold,
                isGodTrialCombat = false,
                isDualGodTrialCombat = false,
                activeEvent = null,
                eventOutcomeText = null,
                combatLogs = logs,
                floatingNumbers = emptyList(),
                screen = GameScreen.COMBAT
            )
        }
    }

    private fun handleEndlessCombatVictory(player0: PlayerState, enemy: CombatEnemy) {
        cancelEnemyTurnJob()
        audio.setCombatTension(false, false)
        audio.playVictory()
        val state = _uiState.value
        var p = normalizePlayerOnCombatExit(player0, state.talents, state.endlessRun, state.avatarTurns > 0)
        var e = state.endlessRun
        val tag = enemy.onVictoryTag
        val bonusGold = state.pendingCombatBonusGold

        val goldEarned = bonusGold + 65 + e.currentFloor * 22
        val expEarned = 180 + e.currentFloor * 95
        p = applyExpWithLevelLock(p.copy(gold = p.gold + goldEarned), expEarned, state.talents)
        var breakthroughNote = ""
        if (e.modeType == EndlessModeType.ROGUELIKE_CLIMB) {
            val (condensedPlayer, newRing) = EndlessAndGodhoodEngine.autoCondenseEndlessBreakthroughRing(p, e.currentFloor)
            p = condensedPlayer
            if (newRing != null) {
                breakthroughNote = " 破境自动凝聚第${newRing.slotIndex + 1}环【${newRing.skill.name}】(${CraftsmanAndGearEngine.formatYearsChinese(newRing.years)})！"
            }
        }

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
                    if (e.crystalDragonUsedCount < 2 && p.activeRings.isNotEmpty()) {
                        p = upgradeActiveRingsYears(p.copy(spiritTool = tool), flatYears = 10_000)
                        val stats = CombatEngine.computeDerivedStats(p, state.talents, endless = e)
                        p = p.copy(hp = stats.maxHp, mp = stats.maxMp)
                        e = e.copy(crystalDragonUsedCount = e.crystalDragonUsedCount + 1)
                        "击退血龙护宝古兽！所有魂环 +10,000 年并回满状态，重铸【${tool.name}】！"
                    } else {
                        p = p.copy(heritageYears = p.heritageYears + 2_200, spiritTool = tool)
                        "击退血龙护宝古兽！获 +2,200 底蕴并重铸【${tool.name}】！"
                    }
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
                    val (updatedBoneP, boneMsg) = equipBoneWithInheritance(p, bone)
                    p = updatedBoneP.copy(heritageYears = updatedBoneP.heritageYears + 1_200)
                    "斩破暗魔邪神虎！${boneMsg}，额外获 +1,200 底蕴！"
                }
                "xiaobai_escort" -> {
                    e = e.copy(xiaobaiAssistFloors = e.xiaobaiAssistFloors + 5)
                    "护送小白突围成功！小白携海魂兽群助战 5 层！"
                }
                "angel_trial" -> {
                    p = p.copy(heritageYears = p.heritageYears + 1_500)
                    val hadAffix = e.activeAffixes.isNotEmpty()
                    if (hadAffix) {
                        e = e.copy(
                            activeAffixes = e.activeAffixes.drop(1),
                            purifiedAffixCount = e.purifiedAffixCount + 1
                        )
                    }
                    "通过千仞雪圣殿试炼！净化 1 条深渊词缀并获圣光赐福 +1,500 底蕴！"
                }
                else -> "深渊奇遇捷报！获 +$goldEarned 金魂币与 +$expEarned 经验。"
            } + breakthroughNote
            storage.saveEndlessRun(p, e)
            _uiState.update {
                it.copy(
                    player = p,
                    endlessRun = e,
                    combatEnemy = null,
                    ringSkillCooldowns = emptyMap(),
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    isGodTrialCombat = false,
                    isDualGodTrialCombat = false,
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
        val nextAffixes = EndlessAndGodhoodEngine.rollAffixesForFloor(nextFloor, e.activeAffixes, e.purifiedAffixCount)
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

        val winMsg = "斩破第 $finishedFloor 层【${enemy.template.name}】！+$goldEarned 金币 · +$heritageGain 底蕴，进军第 $nextFloor 层！$breakthroughNote"
        _uiState.update {
            it.copy(
                player = p,
                endlessRun = e,
                combatEnemy = null,
                ringSkillCooldowns = emptyMap(),
                shatterCooldown = 0,
                avatarTurns = 0,
                avatarRingTier = null,
                armorCheatDeathUsed = false,
                isGodTrialCombat = false,
                isDualGodTrialCombat = false,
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
        val (healedP, gainedHp) = healPlayer(p, stats, (stats.maxHp * 0.65f).roundToInt(), e)
        p = healedP.copy(mp = (healedP.mp + (stats.maxMp * 0.65f).roundToInt()).coerceAtMost(stats.maxMp))
        val updatedE = e.copy(restHealedThisFloor = true)
        storage.saveEndlessRun(p, updatedE)
        _uiState.update {
            it.copy(
                player = p,
                endlessRun = updatedE,
                combatLogs = (it.combatLogs + "圣泉沐浴回复 $gainedHp 生命与 65% 魂力，并清除反噬暗伤！").takeLast(8)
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
        cancelEnemyTurnJob()
        val state = _uiState.value
        val e = state.endlessRun
        if (!e.active) return
        val floorCleared = e.bestFloorThisRun
        val bestP = when (e.modeType) {
            EndlessModeType.ROGUELIKE_CLIMB -> state.player.copy(endlessBestClimb = maxOf(state.player.endlessBestClimb, floorCleared))
            EndlessModeType.GOD_KING_APEX -> state.player.copy(endlessBestApex = maxOf(state.player.endlessBestApex, floorCleared))
        }
        storage.recordEndlessBestFloor(e.modeType, floorCleared)
        storage.clearEndlessRun()
        val targetBoard = e.modeType
        if (floorCleared < 1) {
            _uiState.update {
                it.copy(
                    player = bestP,
                    endlessRun = EndlessRunState(),
                    hasEndlessRun = false,
                    shatterCooldown = 0,
                    avatarTurns = 0,
                    avatarRingTier = null,
                    armorCheatDeathUsed = false,
                    leaderboardBoard = targetBoard,
                    leaderboardReturnScreen = GameScreen.TITLE,
                    leaderboardLoading = false,
                    leaderboardStatusNote = "尚未通关第 1 层，未计入榜单",
                    screen = GameScreen.LEADERBOARD
                )
            }
            refreshLeaderboard()
            return
        }
        _uiState.update {
            it.copy(
                player = bestP,
                endlessRun = EndlessRunState(),
                hasEndlessRun = false,
                shatterCooldown = 0,
                avatarTurns = 0,
                avatarRingTier = null,
                armorCheatDeathUsed = false,
                leaderboardBoard = targetBoard,
                leaderboardReturnScreen = GameScreen.TITLE,
                screen = GameScreen.LEADERBOARD,
                leaderboardLoading = true
            )
        }
        leaderboardSubmitJob?.cancel()
        leaderboardSubmitJob = viewModelScope.launch {
            val entry = buildLeaderboardEntry(bestP, e, floorCleared, state.leaderboardNickname)
            val subRes = leaderboardRepo.submitScore(entry)
            _uiState.update {
                if (it.leaderboardBoard != targetBoard) {
                    it.copy(leaderboardPendingCount = leaderboardRepo.pendingCount())
                } else {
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
        leaderboardFetchJob?.cancel()
        _uiState.update { it.copy(leaderboardLoading = true) }
        leaderboardFetchJob = viewModelScope.launch {
            val res = leaderboardRepo.fetchTop50(board)
            _uiState.update {
                if (it.leaderboardBoard != board) it else it.copy(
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
        val floorCleared = e.bestFloorThisRun
        if (floorCleared < 1) {
            _uiState.update { it.copy(leaderboardStatusNote = "通关第 1 层后方可上传无尽榜单") }
            return
        }
        val nick = if (customNickname != null) leaderboardRepo.saveNickname(customNickname) else st.leaderboardNickname
        _uiState.update { it.copy(leaderboardNickname = nick, leaderboardStatusNote = "正在提交战绩...") }
        leaderboardSubmitJob?.cancel()
        leaderboardSubmitJob = viewModelScope.launch {
            val entry = buildLeaderboardEntry(st.player, e, floorCleared, nick)
            val subRes = leaderboardRepo.submitScore(entry)
            _uiState.update {
                val base = it.copy(
                    leaderboardOnline = subRes.syncedOnline,
                    leaderboardStatusNote = subRes.message,
                    leaderboardPendingCount = leaderboardRepo.pendingCount(),
                    combatLogs = (it.combatLogs + subRes.message).takeLast(8)
                )
                if (it.leaderboardBoard == entry.boardType) {
                    base.copy(leaderboardEntries = subRes.entries)
                } else base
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
        if (floorCleared < 1) return
        val nick = _uiState.value.leaderboardNickname
        leaderboardSubmitJob?.cancel()
        leaderboardSubmitJob = viewModelScope.launch {
            val entry = buildLeaderboardEntry(player, endless, floorCleared, nick)
            leaderboardRepo.submitScore(entry)
            _uiState.update { it.copy(leaderboardPendingCount = leaderboardRepo.pendingCount()) }
        }
    }

    fun exportSaveCode(): String {
        val s = _uiState.value
        val exportPlayer = when {
            s.endlessRun.active -> if (s.hasSavedRun) storage.loadPlayer() else null
            s.hasSavedRun -> s.player
            else -> null
        }
        return storage.exportSaveCode(exportPlayer, s.talents)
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
                endlessRun = EndlessRunState(),
                dungeonNodes = if (safeP != null) GameData.generateDungeonFloor(safeP.currentStageIndex) else emptyList(),
                currentNodeId = null,
                combatEnemy = null,
                pendingRingDrop = null,
                activeEvent = null,
                eventOutcomeText = null,
                huntingTargets = emptyList(),
                shatterBuffTurns = 0,
                shatterCooldown = 0,
                shatteredRingSlots = emptySet(),
                signatureArtCooldown = 0,
                ringSkillCooldowns = emptyMap(),
                luanPiFengStacks = 0,
                evasionBoostTurns = 0,
                avatarTurns = 0,
                avatarRingTier = null,
                armorCheatDeathUsed = false,
                isGodTrialCombat = false,
                isDualGodTrialCombat = false,
                pendingCombatBonusGold = 0,
                screen = if (safeP == null) GameScreen.TITLE else it.screen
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
        skillLabel: String = "",
        godPosition: GodPosition? = null,
        superArtifact: SuperArtifact? = null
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
            skillLabel = skillLabel,
            godPosition = godPosition,
            superArtifact = superArtifact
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
