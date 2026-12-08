package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EndlessModeType
import com.example.model.LeaderboardEntry
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelPanel
import com.example.ui.components.formatCombatNumber
import com.example.ui.components.pixelFrame
import com.example.ui.theme.*

@Composable
fun LeaderboardScreen(
    activeBoard: EndlessModeType,
    entries: List<LeaderboardEntry>,
    localPlayerId: String,
    savedNickname: String,
    isOnline: Boolean,
    isLoading: Boolean,
    statusNote: String,
    pendingCount: Int,
    bestClimbFloor: Int,
    bestApexFloor: Int,
    onSelectBoard: (EndlessModeType) -> Unit,
    onRefresh: () -> Unit,
    onUpdateNickname: (String) -> Unit,
    onBack: () -> Unit
) {
    var showNickDialog by remember { mutableStateOf(false) }
    var nickText by remember(savedNickname) { mutableStateOf(savedNickname) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header
        PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneDark) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "深渊双榜 · 全服风云录",
                        color = DungeonGoldBright,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isOnline) Color(0xFF153D2C) else Color(0xFF3E2B14))
                                .border(1.dp, if (isOnline) HpGreen else DungeonGold, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (isOnline) "云端实时同步" else "离线本地模式",
                                color = if (isOnline) HpGreen else DungeonGoldBright,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (pendingCount > 0) {
                            Text(
                                text = "待传 $pendingCount 条",
                                color = ElemFire,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                    }
                    if (statusNote.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = statusNote,
                            color = ParchmentSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelButton(
                        text = "改名",
                        onClick = { showNickDialog = true },
                        containerColor = DungeonStoneMid,
                        borderColor = DungeonBorderDim,
                        compact = true
                    )
                    PixelButton(
                        text = if (isLoading) "同步中" else "刷新",
                        onClick = onRefresh,
                        enabled = !isLoading,
                        containerColor = Color(0xFF1E375D),
                        borderColor = MpAzure,
                        compact = true
                    )
                }
            }
        }

        // Dual Board Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EndlessModeType.entries.forEach { mode ->
                val selected = mode == activeBoard
                PixelButton(
                    text = mode.displayName,
                    subtitle = if (mode == EndlessModeType.ROGUELIKE_CLIMB) {
                        "最高记录: 第 $bestClimbFloor 层"
                    } else {
                        "最高记录: 第 $bestApexFloor 层"
                    },
                    onClick = { onSelectBoard(mode) },
                    containerColor = if (selected) DungeonGoldDeep else DungeonStoneDark,
                    borderColor = if (selected) DungeonGoldBright else DungeonBorderDim,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text(
            text = activeBoard.subtitle + " · 当前昵称：$savedNickname",
            color = ParchmentMuted,
            fontSize = 11.sp
        )

        // Top-50 List
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (entries.isEmpty()) {
                item("empty") {
                    PixelPanel(borderColor = DungeonBorderDim, backgroundColor = DungeonStoneDark) {
                        Text(
                            text = "暂无上榜战绩",
                            color = DungeonGoldBright,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "进入「无尽深渊」挑战，系统将在破层或结算时自动保存本地成绩，并在网络可用时同步至云端。",
                            color = ParchmentSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            itemsIndexed(entries, key = { idx, e -> "${e.playerId}_${e.boardType.name}_$idx" }) { idx, item ->
                val rank = idx + 1
                val isSelf = item.playerId == localPlayerId
                val rankColor = when (rank) {
                    1 -> Color(0xFFFFD54F)
                    2 -> Color(0xFFD8E4FF)
                    3 -> Color(0xFFF2A663)
                    else -> ParchmentMuted
                }
                val borderCol = when {
                    isSelf -> HpGreen
                    rank == 1 -> DungeonGoldBright
                    rank <= 3 -> DungeonGold
                    else -> DungeonBorderDim.copy(alpha = 0.7f)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFrame(
                            backgroundColor = if (isSelf) Color(0xFF132D27) else DungeonStoneDark,
                            borderColor = borderCol
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(DungeonAbyss)
                            .border(1.dp, rankColor.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "#$rank",
                            color = rankColor,
                            fontSize = 13.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = item.nickname,
                                color = if (isSelf) HpGreen else ParchmentWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isSelf) {
                                Text(
                                    text = "[我]",
                                    color = HpGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (item.godTitle.isNotBlank()) {
                                Text(
                                    text = "· ${item.godTitle}",
                                    color = DungeonGoldBright,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "${item.martialSoul} Lv.${item.level}" +
                                if (item.ringSummary.isNotBlank()) " · ${item.ringSummary}" else "",
                            color = ParchmentSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "第 ${item.maxFloor} 层",
                            color = rankColor,
                            fontSize = 13.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${formatCombatNumber(item.score)} 分",
                            color = ParchmentSecondary,
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont
                        )
                    }
                }
            }
        }

        PixelButton(
            text = "返回",
            onClick = onBack,
            containerColor = DungeonStoneMid,
            borderColor = DungeonBorderDim,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showNickDialog) {
        AlertDialog(
            onDismissRequest = { showNickDialog = false },
            containerColor = DungeonStoneDark,
            title = { Text("修改榜单尊号", color = DungeonGoldBright, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nickText,
                    onValueChange = { if (it.length <= 16) nickText = it },
                    singleLine = true,
                    label = { Text("最多 16 字（自动过滤特殊脚本字符）") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showNickDialog = false
                    onUpdateNickname(nickText)
                }) {
                    Text("保存", color = HpGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNickDialog = false }) {
                    Text("取消", color = ParchmentMuted)
                }
            }
        )
    }
}
