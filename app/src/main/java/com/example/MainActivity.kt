package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.GameScreen
import com.example.ui.components.SaveCodeDialog
import com.example.ui.screens.*
import com.example.ui.theme.DouluoPixelTheme
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    var showSaveDialog by remember { mutableStateOf(false) }

    when (state.screen) {
        GameScreen.TITLE -> TitleScreen(
            hasSavedRun = state.hasSavedRun,
            talents = state.talents,
            isMuted = state.isMuted,
            isBgmEnabled = state.isBgmEnabled,
            onToggleMute = viewModel::toggleMute,
            onToggleBgm = viewModel::toggleBgm,
            onPreviewRingSound = viewModel::playRingPreviewSound,
            onContinue = viewModel::continueSavedRun,
            onNewAwakening = { viewModel.goToScreen(GameScreen.AWAKENING) },
            onOpenReincarnation = { viewModel.goToScreen(GameScreen.REINCARNATION) },
            onOpenSaveDialog = { showSaveDialog = true }
        )

        GameScreen.AWAKENING -> AwakeningScreen(
            talents = state.talents,
            onBack = { viewModel.goToScreen(GameScreen.TITLE) },
            onPreviewSoul = viewModel::playSoulPreviewSound,
            onPreviewDifficulty = viewModel::playDifficultyPreviewSound,
            onConfirmSoul = viewModel::startNewRun
        )

        GameScreen.REINCARNATION -> ReincarnationScreen(
            talents = state.talents,
            onBack = { viewModel.goToScreen(GameScreen.TITLE) },
            onUpgrade = viewModel::upgradeReincarnationTalent
        )

        GameScreen.DUNGEON_HUB -> DungeonHubScreen(
            state = state,
            reachableNodeIds = viewModel.getReachableNodeIds(),
            onSelectTab = viewModel::selectHubTab,
            onEnterNode = viewModel::enterDungeonNode,
            onEnterGodTrials = { viewModel.goToScreen(GameScreen.GOD_TRIAL_SELECT) },
            onToggleTwinSoul = viewModel::toggleTwinMartialSoul,
            onToggleMute = viewModel::toggleMute,
            onToggleBgm = viewModel::toggleBgm,
            onPreviewRingSound = viewModel::playRingPreviewSound,
            onOpenSaveDialog = { showSaveDialog = true },
            onReturnTitle = { viewModel.goToScreen(GameScreen.TITLE) }
        )

        GameScreen.COMBAT -> CombatScreen(
            state = state,
            onBasicAttack = viewModel::playerBasicAttack,
            onCastRingSkill = viewModel::playerCastRingSkill,
            onShatterRing = viewModel::playerShatterRing,
            onUsePotion = viewModel::playerUsePotion,
            onToggleMute = viewModel::toggleMute,
            onToggleBgm = viewModel::toggleBgm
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
                viewModel.goToScreen(GameScreen.DUNGEON_HUB)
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
                viewModel.goToScreen(GameScreen.DUNGEON_HUB)
            }
        }

        GameScreen.CAMPFIRE -> CampfireScreen(
            player = state.player,
            talents = state.talents,
            onSelectAction = viewModel::campfireAction
        )

        GameScreen.MERCHANT -> MerchantScreen(
            player = state.player,
            talents = state.talents,
            gold = state.player.gold,
            items = state.merchantItems,
            notice = state.lastBannerNotice,
            onBuy = viewModel::buyMerchantItem,
            onLeave = { viewModel.goToScreen(GameScreen.DUNGEON_HUB) }
        )

        GameScreen.GOD_TRIAL_SELECT -> GodTrialSelectScreen(
            player = state.player,
            onBack = { viewModel.goToScreen(GameScreen.DUNGEON_HUB) },
            onStartTrial = viewModel::startGodTrialBattle
        )

        GameScreen.VICTORY_GOD_KING -> EndRunScreen(
            isVictory = true,
            player = state.player,
            notice = state.lastBannerNotice,
            onOpenReincarnation = { viewModel.goToScreen(GameScreen.REINCARNATION) },
            onReturnTitle = { viewModel.goToScreen(GameScreen.TITLE) }
        )

        GameScreen.DEFEAT -> EndRunScreen(
            isVictory = false,
            player = state.player,
            notice = state.lastBannerNotice,
            onOpenReincarnation = { viewModel.goToScreen(GameScreen.REINCARNATION) },
            onReturnTitle = { viewModel.goToScreen(GameScreen.TITLE) }
        )
    }

    if (showSaveDialog) {
        SaveCodeDialog(
            exportCode = viewModel.exportSaveCode(),
            onDismiss = { showSaveDialog = false },
            onImportCode = viewModel::importSaveCode
        )
    }
}
