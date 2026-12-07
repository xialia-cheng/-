package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.CombatEngine
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.vfx.MiniSerratedGearBadge
import com.example.ui.vfx.SerratedGearShowcaseCanvas
import com.example.viewmodel.UiState

@Composable
fun DungeonHubScreen(
    state: UiState,
    reachableNodeIds: Set<String>,
    onSelectTab: (HubTab) -> Unit,
    onEnterNode: (String) -> Unit,
    onEnterGodTrials: () -> Unit,
    onToggleTwinSoul: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSaveDialog: () -> Unit,
    onReturnTitle: () -> Unit
) {
    val player = state.player
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val stats = remember(player, state.talents) { CombatEngine.computeDerivedStats(player, state.talents) }
    val stage = GameData.dungeonStages[player.currentStageIndex.coerceIn(0, 4)]

    Scaffold(
        containerColor = DungeonAbyss,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DungeonStoneDark)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .border(1.dp, DungeonBorderDim)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ElementTag(soul.element)
                            Text(
                                text = "${if (player.isEvolved) soul.evolvedName else soul.name} · ${player.realmTitle}",
                                style = MaterialTheme.typography.titleMedium,
                                color = DungeonGoldBright
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Lv.${player.level}${if (player.isLevelLocked) " [卡级待猎环!]" else ""}  |  金魂币:${player.gold}  |  香肠:${player.potions}",
                            color = if (player.isLevelLocked) DangerRed else ParchmentMuted,
                            fontSize = 11.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row {
                        IconButton(onClick = onOpenSaveDialog, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Save, contentDescription = "存档码", tint = DungeonGold)
                        }
                        IconButton(onClick = onToggleMute, modifier = Modifier.size(44.dp)) {
                            Icon(
                                if (state.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "切换音效",
                                tint = if (state.isMuted) ParchmentMuted else DungeonGold
                            )
                        }
                        IconButton(onClick = onReturnTitle, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Home, contentDescription = "返回标题", tint = ParchmentMuted)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelSegmentedBar(
                        current = player.hp,
                        max = stats.maxHp,
                        fillColor = HpGreen,
                        label = "HP",
                        height = 11.dp,
                        modifier = Modifier.weight(1f)
                    )
                    PixelSegmentedBar(
                        current = player.mp,
                        max = stats.maxMp,
                        fillColor = MpAzure,
                        label = "魂力",
                        height = 11.dp,
                        modifier = Modifier.weight(1f)
                    )
                    PixelSegmentedBar(
                        current = player.exp,
                        max = player.expToNextLevel,
                        fillColor = ExpViolet,
                        label = "EXP",
                        height = 11.dp,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DungeonStoneDark)
                    .border(1.dp, DungeonGoldDeep)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(vertical = 4.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                HubNavButton("地牢", Icons.Default.Explore, state.hubTab == HubTab.DUNGEON, "tab_dungeon") { onSelectTab(HubTab.DUNGEON) }
                HubNavButton("魂环殿(${player.activeRings.size})", Icons.Default.Settings, state.hubTab == HubTab.RINGS, "tab_rings") { onSelectTab(HubTab.RINGS) }
                HubNavButton("魂骨(${player.bones.size})", Icons.Default.Shield, state.hubTab == HubTab.BONES, "tab_bones") { onSelectTab(HubTab.BONES) }
                HubNavButton("共鸣(${stats.activeSynergies.size})", Icons.Default.AutoAwesome, state.hubTab == HubTab.CODEX, "tab_codex") { onSelectTab(HubTab.CODEX) }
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DungeonStoneMid)
                        .border(1.dp, DungeonGold)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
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
                    onEnterNode = onEnterNode,
                    onEnterGodTrials = onEnterGodTrials
                )
                HubTab.RINGS -> RingHallTab(
                    player = player,
                    onToggleTwinSoul = onToggleTwinSoul
                )
                HubTab.BONES -> SpiritBonesTab(player = player)
                HubTab.CODEX -> SynergyCodexTab(player = player, stats = stats)
            }
        }
    }
}

@Composable
private fun HubNavButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
            .testTag(tag)
            .background(if (selected) DungeonGoldDeep.copy(alpha = 0.55f) else Color.Transparent)
            .border(1.dp, if (selected) DungeonGold else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) DungeonGoldBright else ParchmentMuted, modifier = Modifier.size(18.dp))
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
    onEnterNode: (String) -> Unit,
    onEnterGodTrials: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneMid) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "第${stage.index + 1}阶段 · ${stage.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = DungeonGoldBright
                )
                Text(
                    text = stage.levelRange,
                    color = MpAzure,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(stage.ambientDesc, style = MaterialTheme.typography.bodyMedium, color = ParchmentMuted)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "守关Boss：${stage.bossName}  |  点击金色高亮节点推进探索",
                color = ElemFire,
                fontSize = 11.sp,
                fontFamily = PixelMonoFont,
                fontWeight = FontWeight.Bold
            )
        }

        // God Trial shortcut when reached Stage 5 or Level 90+
        if (player.currentStageIndex >= 4 || player.level >= 90 || player.godTrialPath != null) {
            PixelButton(
                text = if (player.godTrialPath != null) {
                    "继续【${player.godTrialPath.displayName}】(${player.godTrialStage}/9关)"
                } else {
                    "开启【四大神考九关试炼】 · 登顶神王"
                },
                onClick = onEnterGodTrials,
                modifier = Modifier.fillMaxWidth(),
                containerColor = Color(0xFF42215C),
                borderColor = DungeonGoldBright,
                testTag = "enter_god_trials_btn"
            )
        }

        // Branching 5-row Pixel Dungeon Map (Boss at top -> Start at bottom, classic spire dungeon feel!)
        val rows = (4 downTo 0).toList()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pixelFrame(backgroundColor = Color(0xFF0E0C18), borderColor = DungeonBorderDim)
                .padding(12.dp)
        ) {
            // Subtle pixel connector guide lines behind rows
            Canvas(modifier = Modifier.matchParentSize()) {
                val centerX = size.width / 2f
                drawLine(
                    color = DungeonBorderDim.copy(alpha = 0.55f),
                    start = Offset(centerX, 24.dp.toPx()),
                    end = Offset(centerX, size.height - 24.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                rows.forEach { rowIdx ->
                    val rowNodes = nodes.filter { it.row == rowIdx }.sortedBy { it.col }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowNodes.forEach { node ->
                            val isReachable = node.id in reachableIds
                            val nodeBorder = when {
                                node.cleared -> DungeonBorderDim
                                isReachable -> DungeonGoldBright
                                node.type == NodeType.BOSS -> DangerRed
                                else -> Color(0xFF342E4C)
                            }
                            val nodeBg = when {
                                node.cleared -> Color(0xFF151320)
                                isReachable -> Color(0xFF2E2447)
                                node.type == NodeType.BOSS -> Color(0xFF33141E)
                                else -> DungeonStoneDark
                            }
                            val typeColor = when (node.type) {
                                NodeType.BOSS -> DangerRed
                                NodeType.ELITE_BEAST -> ElemFire
                                NodeType.EVENT -> ElemThunder
                                NodeType.CAMPFIRE -> HpGreen
                                NodeType.MERCHANT -> DungeonGold
                                else -> MpAzure
                            }

                            Column(
                                modifier = Modifier
                                    .widthIn(min = 96.dp, max = 148.dp)
                                    .defaultMinSize(minHeight = 58.dp)
                                    .testTag("dungeon_node_${node.id}")
                                    .pixelFrame(backgroundColor = nodeBg, borderColor = nodeBorder)
                                    .clickable(enabled = isReachable) { onEnterNode(node.id) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (node.cleared) "✓ ${node.type.label}" else node.type.label,
                                    color = if (node.cleared) ParchmentMuted else typeColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = PixelMonoFont
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = node.title,
                                    color = if (isReachable) DungeonGoldBright else ParchmentWhite,
                                    fontSize = 11.sp,
                                    fontFamily = PixelMonoFont,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                                if (isReachable) {
                                    Text(
                                        text = "▶ 进入",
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

@Composable
private fun RingHallTab(
    player: PlayerState,
    onToggleTwinSoul: () -> Unit
) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    var concentricView by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // High-FPS Interactive Serrated Gear Spirit Ring Showcase!
        PixelPanel(borderColor = DungeonGold, backgroundColor = Color(0xFF0C0A15)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("魂环殿 · 锯齿符文环阵", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (concentricView) "[切换人物环绕]" else "[切换正视图腾]",
                        color = MpAzure,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        modifier = Modifier
                            .clickable { concentricView = !concentricView }
                            .padding(4.dp)
                    )
                }
            }

            val heroSoul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(225.dp),
                contentAlignment = Alignment.Center
            ) {
                SerratedGearShowcaseCanvas(
                    rings = player.activeRings,
                    modifier = Modifier.fillMaxSize(),
                    highlightIndex = selectedIdx.coerceIn(-1, player.activeRings.lastIndex),
                    concentricMode = concentricView,
                    showFlankSatellites = false,
                    heroElement = heroSoul.element,
                    heroSpriteKey = heroSoul.spriteKey,
                    isHeroEvolved = player.isEvolved
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "已装备 ${player.activeRings.size}/9 环  |  底蕴:${formatYears(player.heritageYears)}",
                    color = ParchmentMuted,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont
                )
                if (player.twinSoulId != null) {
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

        // Detailed Equipped Rings List (Tap any ring to flare & highlight its serrated gear!)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(player.activeRings.indices.toList()) { idx ->
                val ring = player.activeRings[idx]
                val isSelected = idx == selectedIdx
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFrame(
                            backgroundColor = if (isSelected) DungeonStoneLight else DungeonStoneDark,
                            borderColor = if (isSelected) ring.tier.primaryColor else DungeonBorderDim
                        )
                        .clickable { selectedIdx = idx }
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
                                text = "第${idx + 1}环 · ${ring.skill.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ring.tier.glowColor
                            )
                            ElementTag(ring.element)
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RingTierTag(ring.tier, ring.years)
                            Text("来源:${ring.sourceBeast}", color = ParchmentMuted, fontSize = 10.sp, fontFamily = PixelMonoFont)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(ring.skill.description, style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
                        ring.bonusSkill?.let { b ->
                            Text("★ 十万年双魂技：${b.name}", color = RingCrimsonGlow, fontSize = 11.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpiritBonesTab(player: PlayerState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            PixelPanel(borderColor = ElemPoison, backgroundColor = DungeonStoneMid) {
                Text("可成长外附魂骨", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Spacer(Modifier.height(4.dp))
                val eb = player.externalBone
                if (eb == null) {
                    Text(
                        "尚未融合外附魂骨。探索奇遇【外附魂骨秘窟】可获取八蛛矛或火龙翼！",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentMuted
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${eb.name} [${eb.gradeLabel}]", style = MaterialTheme.typography.titleMedium, color = ElemPoison)
                        Text(formatYears(eb.years), color = DungeonGoldBright, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(eb.passiveDesc, style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
                    Text(
                        "已击杀精英/Boss：${player.elitesSlain + player.bossesSlain}（每次+500年成长）",
                        color = HpGreen,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
                }
            }
        }

        items(BoneSlot.entries) { slot ->
            val bone = player.bones[slot]
            PixelPanel(
                borderColor = if (bone != null) bone.element.color else DungeonBorderDim,
                backgroundColor = DungeonStoneDark
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${slot.displayName} (${slot.statLabel})", style = MaterialTheme.typography.titleMedium, color = DungeonGold)
                    if (bone != null) {
                        ElementTag(bone.element)
                    } else {
                        Text("空槽位", color = ParchmentMuted, fontSize = 11.sp, fontFamily = PixelMonoFont)
                    }
                }
                if (bone != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("${bone.name} · ${formatYears(bone.years)}", color = ParchmentWhite, fontSize = 12.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                    Text(
                        "生命+${bone.hpBonus} 攻击+${bone.atkBonus} 防御+${bone.defBonus} 速度+${bone.spdBonus} 暴击+${(bone.critBonus * 100).toInt()}% 技伤+${(bone.skillDmgBonus * 100).toInt()}%",
                        color = ParchmentMuted,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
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
                Text("当前魂师总属性面板", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "攻击:${stats.atk}   防御:${stats.def}   速度:${stats.spd}\n暴击:${(stats.critChance * 100).toInt()}% (x${String.format("%.2f", stats.critMultiplier)})   闪避:${(stats.dodgeChance * 100).toInt()}%\n魂技增伤:+${(stats.skillDmgBonus * 100).toInt()}%   下一环安全上限:${formatYears(player.safeAbsorptionLimit(player.activeRings.size))}",
                    color = ParchmentWhite,
                    fontSize = 12.sp,
                    fontFamily = PixelMonoFont,
                    lineHeight = 19.sp
                )
            }
        }

        items(SynergyId.entries) { syn ->
            val isActive = syn in stats.activeSynergies
            PixelPanel(
                borderColor = when {
                    isActive && syn.isConflict -> DangerRed
                    isActive -> HpGreen
                    else -> DungeonBorderDim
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
