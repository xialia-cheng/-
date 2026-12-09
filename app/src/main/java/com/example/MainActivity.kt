package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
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
import com.example.ui.theme.*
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
    var showCombatExitDialog by rememberSaveable { mutableStateOf(false) }
    var showRingDiscardConfirm by rememberSaveable { mutableStateOf(false) }
    val mapScrollPositions = remember { mutableStateMapOf<Int, Int>() }
    val context = LocalContext.current

    LaunchedEffect(state.screen) {
        if (state.screen != GameScreen.COMBAT) showCombatExitDialog = false
        if (state.screen != GameScreen.RING_ABSORB) showRingDiscardConfirm = false
    }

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

    DisposableEffect(context, viewModel) {
        val noisyReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    viewModel.onAudioBecomingNoisy()
                }
            }
        }
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        runCatching {
            ContextCompat.registerReceiver(
                context,
                noisyReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(noisyReceiver) }
        }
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

        GameScreen.COMBAT -> {
            BackHandler { showCombatExitDialog = true }
            CombatScreen(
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
                onCastSuperArtifactSkill = viewModel::playerCastSuperArtifactSkill,
                onExpandDivineDomain = viewModel::playerExpandDivineDomain,
                onSwapGodPosition = viewModel::playerSwapGodPosition,
                onUseHiddenWeapon = viewModel::playerUseHiddenWeapon,
                onToggleCombatSpeed = viewModel::toggleCombatSpeed
            )
        }

        GameScreen.RING_ABSORB -> {
            BackHandler { showRingDiscardConfirm = true }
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
            BackHandler {
                if (state.eventOutcomeText != null) {
                    viewModel.closeEventToHub()
                }
            }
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

        GameScreen.CAMPFIRE -> {
            BackHandler { /* Require selecting a campfire rest action to avoid losing node reward */ }
            CampfireScreen(
                player = state.player,
                talents = state.talents,
                onSelectAction = viewModel::campfireAction
            )
        }

        GameScreen.SPIRIT_SPRING -> {
            BackHandler { /* Require selecting a spirit spring action to avoid losing node reward */ }
            SpiritSpringScreen(
                player = state.player,
                talents = state.talents,
                onSelectAction = viewModel::spiritSpringAction
            )
        }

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
                onLockDualGodTarget = viewModel::lockDualGodTarget,
                onStartDualGodTrial = viewModel::startDualGodTrialBattle,
                onSwapGodPosition = viewModel::playerSwapGodPosition,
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

        GameScreen.ENDLESS_BLESSING -> {
            BackHandler { /* Require selecting one Abyss Blessing before continuing */ }
            EndlessBlessingScreen(
                currentFloor = state.endlessRun.currentFloor,
                choices = state.endlessRun.pendingBlessingChoices,
                onSelectBlessing = viewModel::selectEndlessBlessing
            )
        }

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

    if (showCombatExitDialog) {
        AlertDialog(
            onDismissRequest = { showCombatExitDialog = false },
            containerColor = DungeonStoneDark,
            titleContentColor = DungeonGoldBright,
            textContentColor = ParchmentWhite,
            title = { Text("撤离当前战斗？", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "确认放弃本场战斗并返回主标题吗？当前战斗回合进度不会保留（本地自动存档仍保留在战前节点）。",
                    color = ParchmentSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCombatExitDialog = false
                        viewModel.goToScreen(GameScreen.TITLE)
                    }
                ) {
                    Text("返回主标题", color = DangerRedBright, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCombatExitDialog = false }) {
                    Text("继续战斗", color = HpGreen, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                }
            }
        )
    }

    if (showRingDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showRingDiscardConfirm = false },
            containerColor = DungeonStoneDark,
            titleContentColor = DungeonGoldBright,
            textContentColor = ParchmentWhite,
            title = { Text("放弃吸收当前魂环？", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "确认放弃本次凝结的魂环吗？放弃后将转化为 +8% 魂环底蕴并返回地牢。",
                    color = ParchmentSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRingDiscardConfirm = false
                        viewModel.discardPendingRing()
                    }
                ) {
                    Text("确认放弃", color = DangerRedBright, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRingDiscardConfirm = false }) {
                    Text("继续吸收", color = HpGreen, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                }
            }
        )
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
