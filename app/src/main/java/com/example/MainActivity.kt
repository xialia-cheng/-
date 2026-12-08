package com.example

import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.EndlessAndGodhoodEngine
import com.example.model.EndlessModeType
import com.example.model.GameScreen
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AudioSettingsDialog
import com.example.ui.components.SaveCodeDialog
import com.example.ui.screens.*
import com.example.ui.theme.DouluoPixelTheme
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            DouluoPixelTheme {
                DouluoGodKingApp()
            }
        }
    }
}

@Composable
fun DouluoGodKingApp(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var showAudioDialog by rememberSaveable { mutableStateOf(false) }
    val mapScrollPositions = remember { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(state.hasSavedRun, state.endlessRun.active) {
        if (!state.hasSavedRun || state.endlessRun.active) {
            mapScrollPositions.clear()
        }
    }
    LaunchedEffect(state.player.currentStageIndex) {
        if (state.player.currentStageIndex == 0 && state.player.exp == 0 && state.player.rings.isEmpty()) {
            mapScrollPositions.clear()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (state.screen) {
        GameScreen.TITLE -> TitleScreen(
            hasSavedRun = state.hasSavedRun,
            talents = state.talents,
            isMuted = state.isMuted,
            isBgmEnabled = state.isBgmEnabled,
            updateState = state.updateState,
            hasEndlessRun = state.hasEndlessRun,
            notice = state.lastBannerNotice,
            onToggleMute = viewModel::toggleMute,
            onToggleBgm = viewModel::toggleBgm,
            onOpenAudioSettings = { showAudioDialog = true },
            onCheckUpdate = viewModel::openUpdateDialog,
            onPreviewRingSound = viewModel::playRingPreviewSound,
            onContinue = viewModel::continueSavedRun,
            onNewAwakening = { viewModel.goToScreen(GameScreen.AWAKENING) },
            onStartEndless = viewModel::startEndlessMode,
            onContinueEndless = viewModel::continueEndlessMode,
            onOpenLeaderboard = { viewModel.openLeaderboard(returnTo = GameScreen.TITLE) },
            onOpenReincarnation = { viewModel.goToScreen(GameScreen.REINCARNATION) },
            onQuickSave = viewModel::quickSave,
            onOpenSaveDialog = { showSaveDialog = true }
        )

        GameScreen.AWAKENING -> {
            BackHandler { viewModel.goToScreen(GameScreen.TITLE) }
            AwakeningScreen(
                talents = state.talents,
                onBack = { viewModel.goToScreen(GameScreen.TITLE) },
                onPreviewSoul = viewModel::playSoulPreviewSound,
                onPreviewDifficulty = viewModel::playDifficultyPreviewSound,
                onConfirmSoul = viewModel::startNewRun
            )
        }

        GameScreen.REINCARNATION -> {
            BackHandler { viewModel.goToScreen(GameScreen.TITLE) }
            ReincarnationScreen(
                talents = state.talents,
                onBack = { viewModel.goToScreen(GameScreen.TITLE) },
                onUpgrade = viewModel::upgradeReincarnationTalent
            )
        }

        GameScreen.DUNGEON_HUB -> {
            BackHandler { viewModel.goToScreen(GameScreen.TITLE) }
            DungeonHubScreen(
                state = state,
                reachableNodeIds = remember(state.dungeonNodes, state.currentNodeId) { viewModel.getReachableNodeIds() },
                onSelectTab = viewModel::selectHubTab,
                onEnterNode = viewModel::enterDungeonNode,
                onEnterGodTrials = { viewModel.goToScreen(GameScreen.GOD_TRIAL_SELECT) },
                onEnterDivineRealm = { viewModel.goToScreen(GameScreen.DIVINE_REALM) },
                onToggleTwinSoul = viewModel::toggleTwinMartialSoul,
                onNurtureRing = viewModel::nurtureRingWithHeritage,
                onEnhanceBone = viewModel::enhanceSpiritBone,
                onEnhanceSoulGuide = viewModel::enhanceSoulGuide,
                onForgeSoulGuide = viewModel::forgeSoulGuide,
                onToggleMute = viewModel::toggleMute,
                onToggleBgm = viewModel::toggleBgm,
                onOpenAudioSettings = { showAudioDialog = true },
                onPreviewRingSound = viewModel::playRingPreviewSound,
                onQuickSave = viewModel::quickSave,
                onOpenSaveDialog = { showSaveDialog = true },
                onStartStoryRival = viewModel::startStoryRivalDuel,
                initialMapScroll = EndlessAndGodhoodEngine.resolveStageScrollOffset(mapScrollPositions, state.player.currentStageIndex),
                onMapScrollChanged = { offset -> mapScrollPositions[state.player.currentStageIndex] = offset },
                onSublimateRing = viewModel::sublimateRingToMillion,
                onReturnTitle = { viewModel.goToScreen(GameScreen.TITLE) }
            )
        }

        GameScreen.COMBAT -> CombatScreen(
            state = state,
            onBasicAttack = viewModel::playerBasicAttack,
            onCastInnateSkill = viewModel::playerCastInnateSkill,
            onCastRingSkill = viewModel::playerCastRingSkill,
            onUseSignatureArt = viewModel::playerUseSignatureArt,
            onUsePotion = viewModel::playerUsePotion,
            onToggleMute = viewModel::toggleMute,
            onToggleBgm = viewModel::toggleBgm,
            onOpenAudioSettings = { showAudioDialog = true },
            onCastDivineSkill = viewModel::playerCastDivineSkill,
            onExpandDivineDomain = viewModel::playerExpandDivineDomain,
            onSwapGodPosition = viewModel::playerSwapGodPosition,
            onUseHiddenWeapon = viewModel::playerUseHiddenWeapon,
            onToggleCombatSpeed = viewModel::toggleCombatSpeed
        )

        GameScreen.RING_ABSORB -> {
            val drop = state.pendingRingDrop
            if (drop != null) {
                RingAbsorbScreen(
                    player = state.player,
                    talents = state.talents,
                    drop = drop,
                    onPreviewRingSound = viewModel::playRingPreviewSound,
                    onAbsorbIntoSlot = viewModel::absorbPendingRing,
                    onDiscard = viewModel::discardPendingRing
                )
            } else {
                LaunchedEffect(Unit) {
                    viewModel.goToScreen(if (state.endlessRun.active) GameScreen.ENDLESS_HUB else GameScreen.DUNGEON_HUB)
                }
            }
        }

        GameScreen.EVENT -> {
            val evt = state.activeEvent
            if (evt != null) {
                EventScreen(
                    player = state.player,
                    talents = state.talents,
                    event = evt,
                    outcomeText = state.eventOutcomeText,
                    outcomeIsNegative = state.eventOutcomeIsNegative,
                    onChoose = viewModel::chooseEventOption,
                    onContinue = viewModel::closeEventToHub
                )
            } else {
                LaunchedEffect(Unit) {
                    viewModel.goToScreen(if (state.endlessRun.active) GameScreen.ENDLESS_HUB else GameScreen.DUNGEON_HUB)
                }
            }
        }

        GameScreen.CAMPFIRE -> CampfireScreen(
            player = state.player,
            talents = state.talents,
            onSelectAction = viewModel::campfireAction
        )

        GameScreen.SPIRIT_SPRING -> SpiritSpringScreen(
            player = state.player,
            talents = state.talents,
            onSelectAction = viewModel::spiritSpringAction
        )

        GameScreen.HUNTING_GROUND -> {
            BackHandler { viewModel.leaveHuntingGround() }
            HuntingGroundScreen(
                player = state.player,
                targets = state.huntingTargets,
                onSelectTarget = viewModel::chooseHuntingTarget,
                onLeave = viewModel::leaveHuntingGround
            )
        }

        GameScreen.MERCHANT -> {
            BackHandler { viewModel.goToScreen(GameScreen.DUNGEON_HUB) }
            MerchantScreen(
                player = state.player,
                talents = state.talents,
                gold = state.player.gold,
                items = state.merchantItems,
                notice = state.lastBannerNotice,
                onBuy = viewModel::buyMerchantItem,
                onLeave = { viewModel.goToScreen(GameScreen.DUNGEON_HUB) }
            )
        }

        GameScreen.GOD_TRIAL_SELECT -> {
            BackHandler { viewModel.goToScreen(GameScreen.DUNGEON_HUB) }
            GodTrialSelectScreen(
                player = state.player,
                onBack = { viewModel.goToScreen(GameScreen.DUNGEON_HUB) },
                onStartTrial = viewModel::startGodTrialBattle
            )
        }

        GameScreen.DIVINE_REALM -> {
            BackHandler { viewModel.goToScreen(GameScreen.DUNGEON_HUB) }
            DivineRealmScreen(
                state = state,
                onSelectGodPositions = viewModel::selectGodPositions,
                onChallengeBoss = viewModel::challengeDivineBoss,
                onSublimateRing = viewModel::sublimateRingToMillion,
                onGodKingReincarnate = viewModel::finalizeGodKingReincarnation,
                onReturnHub = { viewModel.goToScreen(GameScreen.DUNGEON_HUB) }
            )
        }

        GameScreen.VICTORY_GOD_KING -> {
            BackHandler { viewModel.goToScreen(GameScreen.TITLE) }
            EndRunScreen(
                isVictory = true,
                player = state.player,
                notice = state.lastBannerNotice,
                onOpenReincarnation = { viewModel.goToScreen(GameScreen.REINCARNATION) },
                onEnterEndlessApex = { viewModel.startEndlessMode(EndlessModeType.GOD_KING_APEX) },
                onReturnTitle = { viewModel.goToScreen(GameScreen.TITLE) }
            )
        }

        GameScreen.DEFEAT -> {
            BackHandler { viewModel.goToScreen(GameScreen.TITLE) }
            EndRunScreen(
                isVictory = false,
                player = state.player,
                notice = state.lastBannerNotice,
                onOpenReincarnation = { viewModel.goToScreen(GameScreen.REINCARNATION) },
                onReturnTitle = { viewModel.goToScreen(GameScreen.TITLE) }
            )
        }

        GameScreen.ENDLESS_HUB -> {
            BackHandler { viewModel.goToScreen(GameScreen.TITLE) }
            EndlessHubScreen(
                player = state.player,
                endless = state.endlessRun,
                talents = state.talents,
                battleLog = state.combatLogs,
                savedNickname = state.leaderboardNickname,
                onExploreEvent = viewModel::exploreEndlessEvent,
                onChallengeFloor = viewModel::challengeEndlessFloor,
                onRestHeal = viewModel::endlessRestHeal,
                onReforgeTool = viewModel::endlessReforgeTool,
                onUpgradeRingYears = viewModel::endlessUpgradeRings,
                onOpenLeaderboard = { mode -> viewModel.openLeaderboard(board = mode, returnTo = GameScreen.ENDLESS_HUB) },
                onSaveNicknameAndSubmit = viewModel::submitCurrentEndlessToLeaderboard,
                onAbandonEndless = viewModel::abandonEndlessAndSubmit,
                onReturnTitle = { viewModel.goToScreen(GameScreen.TITLE) },
                onToggleTwinSoul = viewModel::toggleTwinMartialSoul,
                onSwapGodPosition = viewModel::playerSwapGodPosition,
                onSublimateRing = viewModel::sublimateRingToMillion
            )
        }

        GameScreen.ENDLESS_BLESSING -> EndlessBlessingScreen(
            currentFloor = state.endlessRun.currentFloor,
            choices = state.endlessRun.pendingBlessingChoices,
            onSelectBlessing = viewModel::selectEndlessBlessing
        )

        GameScreen.LEADERBOARD -> {
            BackHandler { viewModel.returnFromLeaderboard() }
            LeaderboardScreen(
                activeBoard = state.leaderboardBoard,
                entries = state.leaderboardEntries,
                localPlayerId = state.leaderboardLocalPlayerId,
                savedNickname = state.leaderboardNickname,
                isOnline = state.leaderboardOnline,
                isLoading = state.leaderboardLoading,
                statusNote = state.leaderboardStatusNote,
                pendingCount = state.leaderboardPendingCount,
                bestClimbFloor = state.player.endlessBestClimb,
                bestApexFloor = state.player.endlessBestApex,
                onSelectBoard = viewModel::selectLeaderboardBoard,
                onRefresh = viewModel::refreshLeaderboard,
                onUpdateNickname = viewModel::updateLeaderboardNickname,
                onBack = viewModel::returnFromLeaderboard
            )
        }
    }

    if (showSaveDialog) {
        val exportCode = remember(showSaveDialog, state.player, state.talents, state.hasSavedRun) {
            viewModel.exportSaveCode()
        }
        SaveCodeDialog(
            exportCode = exportCode,
            onDismiss = { showSaveDialog = false },
            onImportCode = viewModel::importSaveCode
        )
    }

    if (showAudioDialog) {
        AudioSettingsDialog(
            isMuted = state.isMuted,
            isBgmEnabled = state.isBgmEnabled,
            bgmVolume = state.bgmVolume,
            sfxVolume = state.sfxVolume,
            audioStyle = state.audioStyle,
            onToggleMute = viewModel::toggleMute,
            onToggleBgm = viewModel::toggleBgm,
            onBgmVolumeChange = viewModel::setBgmVolume,
            onSfxVolumeChange = viewModel::setSfxVolume,
            onAudioStyleChange = viewModel::setAudioStyle,
            onTestCue = viewModel::testAudioCue,
            onDismiss = { showAudioDialog = false }
        )
    }

    if (state.updateState.showDialog) {
        AppUpdateDialog(
            updateState = state.updateState,
            onCheckAgain = { viewModel.checkForAppUpdates(silent = false) },
            onStartDownload = viewModel::startUpdateDownload,
            onInstallNow = viewModel::installDownloadedUpdate,
            onOpenBrowser = viewModel::openUpdateInBrowser,
            onDismiss = viewModel::dismissUpdateDialog
        )
    }
}
