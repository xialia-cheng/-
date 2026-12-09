package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.CombatEngine
import com.example.engine.DerivedStats
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.vfx.MiniSerratedGearBadge
import com.example.ui.vfx.PixelSoulAndBoneArt
import com.example.ui.vfx.SerratedGearShowcaseCanvas
import com.example.viewmodel.UiState

@Composable
fun DungeonHubScreen(
    state: UiState,
    reachableNodeIds: Set<String>,
    onSelectTab: (HubTab) -> Unit,
    onEnterNode: (String) -> Unit,
    onEnterGodTrials: () -> Unit,
    onEnterDivineRealm: () -> Unit = {},
    onToggleTwinSoul: () -> Unit,
    onNurtureRing: (Int) -> Unit = {},
    onEnhanceBone: (BoneSlot) -> Unit = {},
    onEnhanceSoulGuide: (SoulGuideSlot) -> Unit = {},
    onForgeSoulGuide: (SoulGuideSlot?) -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit,
    onOpenAudioSettings: () -> Unit = {},
    onPreviewRingSound: (RingTier) -> Unit,
    onQuickSave: () -> Unit = {},
    onOpenSaveDialog: () -> Unit,
    onStartStoryRival: (String) -> Unit = {},
    initialMapScroll: Int = 0,
    onMapScrollChanged: (Int) -> Unit = {},
    onSublimateRing: (Int) -> Unit = {},
    onReturnTitle: () -> Unit
) {
    val player = state.player
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val stats = remember(player, state.talents) { CombatEngine.computeDerivedStats(player, state.talents) }
    val stage = GameData.dungeonStages[player.currentStageIndex.coerceIn(0, GameData.dungeonStages.lastIndex)]
    var showStoryArenaDialog by remember { mutableStateOf(false) }

    if (showStoryArenaDialog) {
        AlertDialog(
            onDismissRequest = { showStoryArenaDialog = false },
            containerColor = DungeonStoneDark,
            titleContentColor = DungeonGoldBright,
            textContentColor = ParchmentWhite,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MilitaryTech, contentDescription = null, tint = DungeonGoldBright, modifier = Modifier.size(22.dp))
                    Text("剧情演武场 · 魂师切磋", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "与斗罗原著魂师进行 1v1 AI 回合制切磋。对手拥有专属武魂、多魂环与独立魂技；首次击败获丰厚金魂币与底蕴！",
                        color = ParchmentSecondary,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
                    GameData.storyRivals.forEach { rival ->
                        val rivalId = rival.storyRivalId ?: rival.id
                        val unlocked = player.currentStageIndex >= rival.stageIndex
                        val cleared = rivalId in player.defeatedStoryRivals
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (unlocked) DungeonStoneMid else DungeonAbyss)
                                .border(
                                    1.dp,
                                    if (cleared) HpGreen.copy(alpha = 0.7f) else if (unlocked) DungeonGold.copy(alpha = 0.75f) else DungeonBorderDim,
                                    RoundedCornerShape(9.dp)
                                )
                                .padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rival.name,
                                    color = if (unlocked) DungeonGoldBright else ParchmentMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = PixelMonoFont
                                )
                                Text(
                                    text = "第${rival.stageIndex + 1}章解锁 · ${rival.presetRingYears.size}环 · ${if (cleared) "已首胜" else "首胜厚礼"}",
                                    color = if (cleared) HpGreen else ParchmentSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = PixelMonoFont
                                )
                            }
                            PixelButton(
                                text = if (!unlocked) "未解锁" else if (cleared) "复战" else "切磋",
                                onClick = {
                                    showStoryArenaDialog = false
                                    onStartStoryRival(rivalId)
                                },
                                enabled = unlocked,
                                compact = true,
                                containerColor = if (cleared) DungeonStoneLight else DungeonGoldDeep,
                                borderColor = if (unlocked) DungeonGoldBright else DungeonBorderDim
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStoryArenaDialog = false }) {
                    Text("关闭", color = DungeonGoldBright, fontFamily = PixelMonoFont)
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.background(TwilightScreenBrush),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF151D38), Color(0xEE121830))
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top-Left Real-Time Protagonist Status & Live Spirit Ring Config (showVitals=false removes duplicate HP/MP!)
                    HeroLiveStatusHud(
                        player = player,
                        talents = state.talents,
                        statsOverride = stats,
                        compact = true,
                        showVitals = false,
                        modifier = Modifier.weight(1f)
                    )

                    // Top-Right Compact Controls + Resources (never crowds the left HUD!)
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassIconButton(
                                icon = Icons.Default.MilitaryTech,
                                contentDescription = "剧情演武场",
                                tint = RingCrimsonGlow,
                                onClick = { showStoryArenaDialog = true },
                                buttonSize = 32.dp
                            )
                            AudioControlCluster(
                                isMuted = state.isMuted,
                                isBgmEnabled = state.isBgmEnabled,
                                onToggleMute = onToggleMute,
                                onToggleBgm = onToggleBgm,
                                onOpenAudioSettings = onOpenAudioSettings,
                                buttonSize = 30.dp
                            )
                            GlassIconButton(
                                icon = Icons.Default.Save,
                                contentDescription = "快速本地存档",
                                tint = HpGreen,
                                onClick = onQuickSave,
                                buttonSize = 30.dp
                            )
                            GlassIconButton(
                                icon = Icons.Default.QrCode2,
                                contentDescription = "JSON存档码",
                                tint = DungeonGold,
                                onClick = onOpenSaveDialog,
                                buttonSize = 30.dp
                            )
                            GlassIconButton(
                                icon = Icons.Default.Home,
                                contentDescription = "返回标题",
                                tint = ParchmentMuted,
                                onClick = onReturnTitle,
                                buttonSize = 30.dp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = DungeonGold, modifier = Modifier.size(12.dp))
                                Text("${player.gold}", color = DungeonGoldBright, fontSize = 10.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Default.Favorite, contentDescription = null, tint = HpGreen, modifier = Modifier.size(12.dp))
                                Text("${player.potions}", color = HpGreen, fontSize = 10.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelSegmentedBar(
                        current = player.hp,
                        max = stats.maxHp,
                        fillColor = HpGreen,
                        label = "HP",
                        height = 9.dp,
                        modifier = Modifier.weight(1f)
                    )
                    PixelSegmentedBar(
                        current = player.mp,
                        max = stats.maxMp,
                        fillColor = MpAzure,
                        label = "魂力",
                        height = 9.dp,
                        modifier = Modifier.weight(1f)
                    )
                    if (player.level >= 100) {
                        val shownVal = if (player.godhood.unlocked) player.godhood.positionExp else (player.heritageYears % 1000)
                        val shownMax = if (player.godhood.unlocked) 1000 else 1000
                        PixelSegmentedBar(
                            current = shownVal.coerceIn(0, shownMax),
                            max = shownMax,
                            fillColor = DungeonGoldBright,
                            label = if (player.godhood.unlocked) "神位" else "底蕴",
                            height = 9.dp,
                            modifier = Modifier.weight(0.9f)
                        )
                    } else {
                        PixelSegmentedBar(
                            current = player.exp,
                            max = player.expToNextLevel,
                            fillColor = ExpViolet,
                            label = "EXP",
                            height = 9.dp,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, DungeonGold.copy(alpha = 0.55f), Color.Transparent)
                            )
                        )
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xF2121830))
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(DungeonBorderDim.copy(alpha = 0.65f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HubNavButton("地牢", Icons.Default.Explore, state.hubTab == HubTab.DUNGEON, "tab_dungeon") { onSelectTab(HubTab.DUNGEON) }
                    HubNavButton("魂环(${player.activeRings.size})", Icons.Default.Settings, state.hubTab == HubTab.RINGS, "tab_rings") { onSelectTab(HubTab.RINGS) }
                    HubNavButton("魂骨(${player.bones.size})", Icons.Default.Shield, state.hubTab == HubTab.BONES, "tab_bones") { onSelectTab(HubTab.BONES) }
                    HubNavButton("工匠(${player.soulGuides.size})", Icons.Default.Build, state.hubTab == HubTab.CRAFTSMAN, "tab_craftsman") { onSelectTab(HubTab.CRAFTSMAN) }
                    HubNavButton("共鸣(${stats.activeSynergies.size})", Icons.Default.AutoAwesome, state.hubTab == HubTab.CODEX, "tab_codex") { onSelectTab(HubTab.CODEX) }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (!state.lastBannerNotice.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFrame(backgroundColor = DungeonStoneMid, borderColor = DungeonGold, cornerRadius = 10.dp)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = DungeonGoldBright, modifier = Modifier.size(16.dp))
                    Text(
                        text = state.lastBannerNotice,
                        color = DungeonGoldBright,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            when (state.hubTab) {
                HubTab.DUNGEON -> DungeonMapTab(
                    stage = stage,
                    player = player,
                    nodes = state.dungeonNodes,
                    reachableIds = reachableNodeIds,
                    initialScroll = initialMapScroll,
                    onScrollChanged = onMapScrollChanged,
                    onEnterNode = onEnterNode,
                    onEnterGodTrials = onEnterGodTrials,
                    onEnterDivineRealm = onEnterDivineRealm
                )
                HubTab.RINGS -> RingHallTab(
                    player = player,
                    stats = stats,
                    onToggleTwinSoul = onToggleTwinSoul,
                    onNurtureRing = onNurtureRing,
                    onPreviewRingSound = onPreviewRingSound,
                    onSublimateRing = onSublimateRing
                )
                HubTab.BONES -> SpiritBonesTab(
                    player = player,
                    onOpenCraftsman = { onSelectTab(HubTab.CRAFTSMAN) }
                )
                HubTab.CRAFTSMAN -> CraftsmanAndGearTab(
                    player = player,
                    onForgeSoulGuide = onForgeSoulGuide,
                    onEnhanceSoulGuide = onEnhanceSoulGuide,
                    onEnhanceBone = onEnhanceBone
                )
                HubTab.CODEX -> SynergyCodexTab(player = player, stats = stats)
            }
        }
    }
}

@Composable
private fun HubNavButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 60.dp, minHeight = 48.dp)
            .testTag(tag)
            .clip(pillShape)
            .background(
                if (selected) Brush.verticalGradient(listOf(DungeonGoldDeep.copy(alpha = 0.65f), DungeonGoldDeep.copy(alpha = 0.25f)))
                else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .border(1.dp, if (selected) DungeonGold.copy(alpha = 0.85f) else Color.Transparent, pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) DungeonGoldBright else ParchmentMuted, modifier = Modifier.size(19.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) DungeonGoldBright else ParchmentMuted,
            fontSize = 10.sp,
            fontFamily = PixelMonoFont,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DungeonMapTab(
    stage: DungeonStage,
    player: PlayerState,
    nodes: List<DungeonNode>,
    reachableIds: Set<String>,
    initialScroll: Int = 0,
    onScrollChanged: (Int) -> Unit = {},
    onEnterNode: (String) -> Unit,
    onEnterGodTrials: () -> Unit,
    onEnterDivineRealm: () -> Unit = {}
) {
    key(stage.index) {
        val scrollState = rememberScrollState(initial = initialScroll)
        LaunchedEffect(scrollState) {
            snapshotFlow { scrollState.value }.collect { offset ->
                onScrollChanged(offset)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneMid) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "第${stage.index + 1}/${GameData.dungeonStages.size}章 · ${stage.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = DungeonGoldBright
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MpAzure.copy(alpha = 0.16f))
                        .border(1.dp, MpAzure.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stage.levelRange,
                        color = MpAzure,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (stage.chapterPrologue.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stage.chapterPrologue,
                    color = DungeonGold.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(stage.ambientDesc, style = MaterialTheme.typography.bodyMedium, color = ParchmentMuted)
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Default.Whatshot, contentDescription = null, tint = ElemFire, modifier = Modifier.size(14.dp))
                Text(
                    text = "守关Boss：${stage.bossName}  |  沿途暗藏突发随机事件与迷雾险境",
                    color = ElemFire,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Post-Godhood Divine Realm shortcut when Godhood unlocked
        if (player.godhood.unlocked) {
            PixelButton(
                text = "进入【神界征途】· ${player.godhood.divineRank.displayName} (${player.godhood.clearedDivineBossIds.size}/8)",
                subtitle = "五重神阶 · 8大神界强敌 · 主副神位配置",
                leadingIcon = Icons.Default.AutoAwesome,
                onClick = onEnterDivineRealm,
                modifier = Modifier.fillMaxWidth(),
                containerColor = Color(0xFF472B08),
                borderColor = RingDivineGold,
                testTag = "enter_divine_realm_btn"
            )
        }

        // God Trial shortcut when reached Chapter 7 (Sea God Island) or Level 90+
        if (player.currentStageIndex >= GameData.dungeonStages.lastIndex || player.level >= 90 || player.godTrialPath != null) {
            PixelButton(
                text = if (player.godTrialPath != null) {
                    "继续【${player.godTrialPath.displayName}】(${player.godTrialStage}/9关)"
                } else {
                    "开启【六大神考九关试炼】 · 登顶神王"
                },
                leadingIcon = Icons.Default.EmojiEvents,
                onClick = onEnterGodTrials,
                modifier = Modifier.fillMaxWidth(),
                containerColor = Color(0xFF42216B),
                borderColor = DungeonGoldBright,
                testTag = "enter_god_trials_btn"
            )
        }

        // Chapter Breakthrough & Route Pacing Status Banner
        val maxRow = remember(nodes) { nodes.maxOfOrNull { it.row } ?: 13 }
        val clearedMaxRow = remember(nodes) { nodes.filter { it.cleared }.maxOfOrNull { it.row } ?: -1 }
        val currentStep = (clearedMaxRow + 2).coerceIn(1, maxRow + 1)
        val nextRingTargetLv = ((player.activeRings.size + 1) * 10).coerceAtMost(90)
        val canHuntNow = player.canUnlockNextRingSlot
        val bottleneckBannerColor = if (canHuntNow) DungeonGoldBright else MpAzure

        PixelPanel(
            borderColor = bottleneckBannerColor.copy(alpha = 0.75f),
            backgroundColor = DungeonStoneDark,
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "本章历练进度：第 $currentStep/${maxRow + 1} 层",
                    color = ParchmentWhite,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        player.activeRings.size >= 9 -> "✦ 九环圆满 · 准备神考"
                        canHuntNow -> "✦ 已达瓶颈！击败魂兽凝结第${player.activeRings.size + 1}环"
                        else -> "距第${player.activeRings.size + 1}环还差 ${(nextRingTargetLv - player.level).coerceAtLeast(1)} 级"
                    },
                    color = bottleneckBannerColor,
                    fontSize = 10.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("◀ 左路·血战猎环（高经验/速破境）", color = ElemFire.copy(alpha = 0.90f), fontSize = 9.sp, fontFamily = PixelMonoFont)
                Text("右路·奇遇灵脉（续航/仙草黑市）▶", color = ElemIce.copy(alpha = 0.90f), fontSize = 9.sp, fontFamily = PixelMonoFont)
            }
        }

        // Dynamic 14-row Structured Route Map (Top = Boss, Bottom = Entry) with real DAG branch lines
        val rows = remember(maxRow) { (maxRow downTo 0).toList() }
        val nodeById = remember(nodes) { nodes.associateBy { it.id } }
        val rowsByRow = remember(nodes, maxRow) {
            (0..maxRow).associateWith { r -> nodes.filter { it.row == r }.sortedBy { it.col } }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pixelFrame(backgroundColor = Color(0xFF0D1329), borderColor = DungeonBorderDim.copy(alpha = 0.78f), cornerRadius = 14.dp)
                .padding(12.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val labelPadPx = 22.dp.toPx()
                val usableW = (size.width - labelPadPx).coerceAtLeast(1f)
                val rowCount = rows.size.coerceAtLeast(1)
                fun nodeCenter(node: DungeonNode): Offset {
                    val rowList = rowsByRow[node.row].orEmpty()
                    val colCount = rowList.size.coerceAtLeast(1)
                    val idxInRow = rowList.indexOfFirst { it.id == node.id }.coerceAtLeast(0)
                    val visualRowIdx = (maxRow - node.row).coerceIn(0, rowCount - 1)
                    val cx = labelPadPx + usableW * ((idxInRow + 0.5f) / colCount.toFloat())
                    val cy = size.height * ((visualRowIdx + 0.5f) / rowCount.toFloat())
                    return Offset(cx, cy)
                }

                nodes.forEach { src ->
                    val p0 = nodeCenter(src)
                    src.nextIds.forEach { tgtId ->
                        val tgt = nodeById[tgtId] ?: return@forEach
                        val p1 = nodeCenter(tgt)
                        val isActivePath = (src.cleared && (tgt.id in reachableIds || tgt.cleared))
                        val isPreviewPath = src.id in reachableIds
                        val lineCol = when {
                            isActivePath -> DungeonGoldBright.copy(alpha = 0.80f)
                            isPreviewPath -> HpGreen.copy(alpha = 0.65f)
                            else -> DungeonBorderDim.copy(alpha = 0.42f)
                        }
                        val strokeW = when {
                            isActivePath -> 2.4.dp.toPx()
                            isPreviewPath -> 1.8.dp.toPx()
                            else -> 1.2.dp.toPx()
                        }
                        drawLine(
                            color = lineCol,
                            start = p0,
                            end = p1,
                            strokeWidth = strokeW,
                            pathEffect = if (isActivePath) null else PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rows.forEach { rowIdx ->
                    val rowNodes = nodes.filter { it.row == rowIdx }.sortedBy { it.col }
                    val rowIsReachable = rowNodes.any { it.id in reachableIds }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Crisp step index pill on the left
                        Text(
                            text = "${rowIdx + 1}",
                            color = if (rowIsReachable) DungeonGoldBright else ParchmentMuted.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = if (rowIsReachable) FontWeight.ExtraBold else FontWeight.Normal,
                            modifier = Modifier.width(18.dp)
                        )
                        rowNodes.forEach { node ->
                            val isReachable = node.id in reachableIds
                            val nodeBorder = when {
                                node.cleared -> DungeonBorderDim.copy(alpha = 0.38f)
                                isReachable -> DungeonGoldBright
                                node.type == NodeType.BOSS -> DangerRed
                                else -> DungeonBorderDim.copy(alpha = 0.65f)
                            }
                            val nodeBg = when {
                                node.cleared -> Color(0xFF131930)
                                isReachable -> Color(0xFF2B3566)
                                node.type == NodeType.BOSS -> Color(0xFF3A1628)
                                else -> DungeonStoneDark
                            }
                            val typeColor = when (node.type) {
                                NodeType.BOSS -> DangerRed
                                NodeType.ELITE_BEAST -> ElemFire
                                NodeType.HUNTING_GROUND -> DungeonGoldBright
                                NodeType.SPIRIT_SPRING -> ElemIce
                                NodeType.EVENT -> ElemThunder
                                NodeType.MYSTERY_FOG -> ElemPoison
                                NodeType.CAMPFIRE -> HpGreen
                                NodeType.MERCHANT -> DungeonGold
                                else -> MpAzure
                            }
                            val nodeIcon = when (node.type) {
                                NodeType.BOSS -> Icons.Default.Whatshot
                                NodeType.ELITE_BEAST -> Icons.Default.Star
                                NodeType.HUNTING_GROUND -> Icons.Default.GpsFixed
                                NodeType.SPIRIT_SPRING -> Icons.Default.Spa
                                NodeType.EVENT -> Icons.Default.AutoAwesome
                                NodeType.MYSTERY_FOG -> Icons.AutoMirrored.Filled.HelpOutline
                                NodeType.CAMPFIRE -> Icons.Default.LocalFireDepartment
                                NodeType.MERCHANT -> Icons.Default.Storefront
                                else -> Icons.Default.Pets
                            }

                            val nodeWidthMod = if (rowNodes.size == 1) {
                                Modifier.weight(1f).padding(horizontal = 24.dp)
                            } else {
                                Modifier.weight(1f)
                            }
                            Column(
                                modifier = nodeWidthMod
                                    .defaultMinSize(minHeight = 58.dp)
                                    .testTag("dungeon_node_${node.id}")
                                    .pixelFrame(backgroundColor = nodeBg, borderColor = nodeBorder, cornerRadius = 11.dp)
                                    .clickable(enabled = isReachable) { onEnterNode(node.id) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (node.cleared) Icons.Default.CheckCircle else nodeIcon,
                                        contentDescription = null,
                                        tint = if (node.cleared) ParchmentMuted else typeColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = node.type.label,
                                        color = if (node.cleared) ParchmentMuted else typeColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = PixelMonoFont
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = node.title,
                                    color = if (isReachable) DungeonGoldBright else ParchmentWhite,
                                    fontSize = 11.sp,
                                    fontFamily = PixelMonoFont,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isReachable) {
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        text = "▶ 进入探索",
                                        color = HpGreen,
                                        fontSize = 9.sp,
                                        fontFamily = PixelMonoFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun RingHallTab(
    player: PlayerState,
    stats: DerivedStats,
    onToggleTwinSoul: () -> Unit,
    onNurtureRing: (Int) -> Unit,
    onPreviewRingSound: (RingTier) -> Unit,
    onSublimateRing: (Int) -> Unit = {}
) {
    var selectedIdx by remember(player.activeSoulId) { mutableIntStateOf(0) }
    var concentricView by remember { mutableStateOf(false) }
    val heroSoul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val clashActive = SynergyId.ICE_FIRE_CLASH in stats.activeSynergies

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // High-FPS Interactive Serrated Rune Spirit Ring + Martial Soul Showcase!
        PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneDark) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    PixelSoulAndBoneArt.MartialSoulPixelShowcase(
                        soulId = heroSoul.id,
                        isEvolved = player.isEvolved,
                        modifier = Modifier.size(46.dp)
                    )
                    Column {
                        Text(
                            text = if (player.isEvolved) "${heroSoul.evolvedName} · 觉醒态" else "${heroSoul.name} · 魂环殿",
                            style = MaterialTheme.typography.titleMedium,
                            color = DungeonGoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${heroSoul.form.displayName} · 战力攻${stats.atk}/魂${stats.maxMp}",
                            color = ParchmentSecondary,
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MpAzure.copy(alpha = 0.16f))
                        .border(1.dp, MpAzure.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        .clickable { concentricView = !concentricView }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (concentricView) "切换人物环绕" else "切换正视图腾",
                        color = MpAzure,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            val safeHighlight = selectedIdx.coerceIn(-1, player.activeRings.lastIndex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, DungeonBorderDim.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .clickable {
                        player.activeRings.getOrNull(safeHighlight)?.let { onPreviewRingSound(it.tier) }
                    },
                contentAlignment = Alignment.Center
            ) {
                SerratedGearShowcaseCanvas(
                    rings = player.activeRings,
                    modifier = Modifier.fillMaxSize(),
                    highlightIndex = safeHighlight,
                    concentricMode = concentricView,
                    showFlankSatellites = false,
                    heroElement = heroSoul.element,
                    heroSpriteKey = heroSoul.spriteKey,
                    isHeroEvolved = player.isEvolved,
                    heroSoulId = heroSoul.id,
                    divineArmor = if (player.godhood.unlocked) {
                        player.godhood.divineArmor ?: DivineArmor.forPosition(player.godhood.primaryPosition)
                    } else null
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val capStr = if (player.godhood.unlocked || player.activeRings.size > 9) "10(含神环)" else "9"
                Text(
                    text = "魂环 ${player.activeRings.size}/${player.maxUnlockedRingSlots}(上限$capStr) | 底蕴:${formatYears(player.heritageYears)}",
                    color = ParchmentSecondary,
                    fontSize = 10.sp,
                    fontFamily = PixelMonoFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (player.twinSoulId != null) {
                    Spacer(Modifier.width(6.dp))
                    PixelButton(
                        text = "切换双生武魂",
                        onClick = onToggleTwinSoul,
                        containerColor = Color(0xFF382057),
                        borderColor = ElemThunder,
                        testTag = "toggle_twin_soul_btn"
                    )
                }
            }
        }

        // Detailed Equipped Rings List (Tap to preview sound; tap "温养" to spend heritageYears!)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (player.activeRings.isEmpty()) {
                item(key = "empty_rings_hint") {
                    PixelPanel(borderColor = DungeonGold.copy(alpha = 0.7f), backgroundColor = DungeonStoneDark) {
                        Text(
                            text = "尚未凝聚魂环（0环魂士）",
                            style = MaterialTheme.typography.titleMedium,
                            color = DungeonGoldBright
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "按斗罗大陆铁律：修炼至 10 级瓶颈后，前往猎魂森林击杀魂兽即可吸收第 1 枚魂环并晋升魂师！",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentSecondary
                        )
                    }
                }
            }
            items(player.activeRings.indices.toList(), key = { idx -> player.activeRings[idx].id }) { idx ->
                val ring = player.activeRings[idx]
                val isSelected = idx == selectedIdx
                val isGodRing = ring.isGodRing || ring.tier == RingTier.GOD_RING
                val nurtureCost = (ring.years * 0.25f).toInt().coerceIn(200, 15_000)
                val canNurture = !isGodRing && player.heritageYears >= nurtureCost && ring.years < 1_500_000
                val liveMp = CombatEngine.effectiveMpCost(
                    ring = ring,
                    skill = ring.skill,
                    maxMp = stats.maxMp,
                    iceFireClashActive = clashActive,
                    isBonusSkill = false,
                    costReductionPct = stats.mpCostReduction
                )
                val cdTurns = ring.tier.skillCooldown
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFrame(
                            backgroundColor = if (isSelected) DungeonStoneLight else DungeonStoneDark,
                            borderColor = if (isSelected) {
                                if (ring.tier == RingTier.TEN_THOUSAND_YEAR) ring.tier.edgeColor else ring.tier.primaryColor
                            } else DungeonBorderDim.copy(alpha = 0.65f)
                        )
                        .clickable {
                            selectedIdx = idx
                            onPreviewRingSound(ring.tier)
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniSerratedGearBadge(
                        tier = ring.tier,
                        element = ring.element,
                        modifier = Modifier.size(44.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isGodRing) "第十神环 · ${ring.skill.name}" else "第${idx + 1}环 · ${ring.skill.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ring.tier.glowColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            ElementTag(ring.element)
                        }
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RingTierTag(ring.tier, ring.years)
                            Text(
                                text = "${liveMp}MP · ${if (cdTurns > 0) "CD${cdTurns}T" else "无CD"} · 环径${(ring.tier.visualScale * 100).toInt()}%",
                                color = ParchmentSecondary,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(ring.skill.description, style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
                        ring.bonusSkill?.let { b ->
                            val bonusMp = CombatEngine.effectiveMpCost(ring, b, stats.maxMp, clashActive, true, stats.mpCostReduction)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    "★ 技二 · ${b.name} (${bonusMp}MP · CD3T)",
                                    color = RingCrimsonGlow,
                                    fontSize = 11.sp,
                                    fontFamily = PixelMonoFont,
                                    fontWeight = FontWeight.Bold
                                )
                                ElementTag(b.element)
                            }
                            Text(b.description, color = ParchmentSecondary, fontSize = 10.sp, fontFamily = PixelMonoFont)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        val nurtureLabel = when {
                            isGodRing -> "神环自升"
                            ring.years >= 1_500_000 -> "已满阶"
                            else -> "温养"
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (canNurture) Color(0xFF214A35) else DungeonStoneMid)
                                .border(1.dp, if (canNurture) HpGreen else DungeonBorderDim, RoundedCornerShape(7.dp))
                                .clickable(enabled = canNurture) { onNurtureRing(idx) }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = nurtureLabel,
                                color = if (canNurture) HpGreen else ParchmentMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = PixelMonoFont
                            )
                        }
                        if (player.godhood.unlocked && !isGodRing && ring.years in 100_000 until 1_000_000) {
                            val subCost = if (player.godhood.divineRank.sublimationHalfCost) 2_500 else 5_000
                            PixelButton(
                                text = "升华百万",
                                onClick = { onSublimateRing(idx) },
                                enabled = player.heritageYears >= subCost,
                                containerColor = Color(0xFF5D4211),
                                borderColor = DungeonGoldBright,
                                compact = true
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (isSelected) Color(0xFF283258) else DungeonStoneMid)
                                .border(1.dp, if (isSelected) DungeonGold else DungeonBorderDim.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                                .clickable {
                                    selectedIdx = idx
                                    onPreviewRingSound(ring.tier)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "试听魂环音效",
                                tint = if (isSelected) DungeonGoldBright else ParchmentSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "试听",
                                color = if (isSelected) DungeonGoldBright else ParchmentSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = PixelMonoFont
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpiritBonesTab(
    player: PlayerState,
    onOpenCraftsman: () -> Unit
) {
    var selectedSlot by remember { mutableStateOf<BoneSlot?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "anatomy_showcase") {
            PixelSoulAndBoneArt.SpiritBoneAnatomyShowcase(
                bones = player.bones,
                externalBone = player.externalBone,
                selectedSlot = selectedSlot,
                onSelectSlot = { slot -> selectedSlot = if (selectedSlot == slot) null else slot }
            )
        }

        if (player.bones.isNotEmpty()) {
            item(key = "bones_craft_shortcut") {
                PixelButton(
                    text = "前往工坊强化魂骨与锻造魂导器（${player.gold}金）",
                    leadingIcon = Icons.Default.Build,
                    onClick = onOpenCraftsman,
                    containerColor = Color(0xFF2E274A),
                    borderColor = DungeonGold,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item(key = "external_bone_card") {
            PixelPanel(borderColor = ElemPoison, backgroundColor = DungeonStoneMid) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    player.externalBone?.let { eb ->
                        PixelSoulAndBoneArt.ExternalBonePixelIcon(
                            bone = eb,
                            modifier = Modifier.size(48.dp)
                        )
                    } ?: Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElemPoison, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("可成长外附魂骨", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                            player.externalBone?.let { eb ->
                                Text(formatYears(eb.years), color = DungeonGoldBright, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        val eb = player.externalBone
                        if (eb == null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "尚未融合外附魂骨。探索奇遇【外附魂骨秘窟】可获取八蛛矛或火龙翼！",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentSecondary
                            )
                        } else {
                            Spacer(Modifier.height(3.dp))
                            Text("${eb.name} [${eb.gradeLabel}]", color = ElemPoison, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(eb.passiveDesc, style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
                            Text(
                                "已击杀精英/Boss：${player.elitesSlain + player.bossesSlain}（每次+500年成长）",
                                color = HpGreen,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                    }
                }
            }
        }

        items(BoneSlot.entries) { slot ->
            val bone = player.bones[slot]
            val isHighlighted = selectedSlot == slot
            val boneTier = bone?.let { RingTier.fromYears(it.years) }
            val boneAccent = when {
                isHighlighted -> DungeonGoldBright
                boneTier == RingTier.TEN_THOUSAND_YEAR -> Color(0xFFFFB020)
                bone != null -> bone.element.color
                else -> DungeonBorderDim.copy(alpha = 0.65f)
            }
            PixelPanel(
                borderColor = boneAccent,
                backgroundColor = if (isHighlighted) DungeonStoneLight else DungeonStoneDark
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (bone != null) {
                        PixelSoulAndBoneArt.SpiritBonePixelIcon(
                            slot = slot,
                            element = bone.element,
                            years = bone.years,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${slot.displayName} (${slot.statLabel})", style = MaterialTheme.typography.titleMedium, color = DungeonGold)
                            if (bone != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (bone.enhanceLevel > 0) {
                                        NonBreakingStatPill("+${bone.enhanceLevel}", DungeonGoldBright)
                                    }
                                    ElementTag(bone.element)
                                }
                            } else {
                                Text("空槽位", color = ParchmentMuted, fontSize = 11.sp, fontFamily = PixelMonoFont)
                            }
                        }
                        if (bone != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${bone.name} · ${formatYears(bone.years)}",
                                color = ParchmentWhite,
                                fontSize = 12.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(5.dp))
                            // Item 3 & 11: strictly hide 0-value stats and prevent mid-pill line wraps!
                            val statPills = com.example.engine.CraftsmanAndGearEngine.nonZeroBoneStatPills(bone)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                statPills.forEach { pill ->
                                    NonBreakingStatPill(pill, boneAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SynergyCodexTab(
    player: PlayerState,
    stats: com.example.engine.DerivedStats
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneMid) {
                Text("魂师总属性面板", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatMetricChip("攻击", "${stats.atk}", AtkHighlight, Modifier.weight(1f).fillMaxHeight())
                    StatMetricChip("防御", "${stats.def}", ShieldAmber, Modifier.weight(1f).fillMaxHeight())
                    StatMetricChip("速度", "${stats.spd}", ElemWind, Modifier.weight(1f).fillMaxHeight())
                }
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatMetricChip("暴击", "${(stats.critChance * 100).toInt()}% (x${String.format(java.util.Locale.US, "%.1f", stats.critMultiplier)})", DungeonGoldBright, Modifier.weight(1.3f).fillMaxHeight())
                    StatMetricChip("闪避", "${(stats.dodgeChance * 100).toInt()}%", ElemIce, Modifier.weight(0.9f).fillMaxHeight())
                }
                Spacer(Modifier.height(5.dp))
                // Item 11: Uniform height alignment between 魂技增伤 and 安全年限 cards!
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatMetricChip("魂技增伤", "+${(stats.skillDmgBonus * 100).toInt()}%", ExpViolet, Modifier.weight(0.95f).fillMaxHeight())
                    StatMetricChip(
                        "安全年限(Lv.${player.level})",
                        "${formatYears(player.safeAbsorptionLimit(player.activeRings.size))} (x${String.format(java.util.Locale.US, "%.2f", player.levelLimitMultiplier)})",
                        HpGreen,
                        Modifier.weight(1.35f).fillMaxHeight()
                    )
                }
                if (stats.extraArmorPen > 0f || stats.shieldBoostPct > 0f || stats.turnMpRegenBonus > 0) {
                    Spacer(Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatMetricChip("穿甲", "+${(stats.extraArmorPen * 100).toInt()}%", AtkHighlight, Modifier.weight(1f).fillMaxHeight())
                        StatMetricChip("护盾增幅", "+${(stats.shieldBoostPct * 100).toInt()}%", ShieldAmber, Modifier.weight(1f).fillMaxHeight())
                        StatMetricChip("回合回蓝", "+${stats.turnMpRegenBonus}", MpAzure, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }

        items(SynergyId.entries) { syn ->
            val isActive = syn in stats.activeSynergies
            PixelPanel(
                borderColor = when {
                    isActive && syn.isConflict -> DangerRed
                    isActive -> HpGreen
                    else -> DungeonBorderDim.copy(alpha = 0.6f)
                },
                backgroundColor = if (isActive) DungeonStoneLight else DungeonStoneDark
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        ElementTag(syn.reqA)
                        Text("+", color = ParchmentMuted, fontFamily = PixelMonoFont)
                        ElementTag(syn.reqB)
                        Text(syn.title, style = MaterialTheme.typography.titleMedium, color = if (isActive) DungeonGoldBright else ParchmentMuted)
                    }
                    Text(
                        text = if (isActive) (if (syn.isConflict) "排斥生效!" else "已激活") else "未激活",
                        color = if (isActive) (if (syn.isConflict) DangerRed else HpGreen) else ParchmentMuted,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(syn.description, style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
            }
        }
    }
}
