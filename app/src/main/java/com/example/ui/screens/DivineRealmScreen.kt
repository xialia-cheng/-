package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.CombatEngine
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.vfx.MiniSerratedGearBadge
import com.example.viewmodel.UiState
import kotlin.math.roundToInt

/**
 * Post-Godhood Mainline Screen: 五重神阶 · 神界征途
 * Preserves the full player run after passing God Trial 9, allowing 5-tier Divine Rank promotion,
 * 6-GodPosition primary/secondary loadout selection, 8 Divine Realm Boss challenges,
 * half-cost 1M Ring Sublimation, and voluntary God King Reincarnation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DivineRealmScreen(
    state: UiState,
    onSelectGodPositions: (GodPosition, GodPosition?) -> Unit,
    onChallengeBoss: (String) -> Unit,
    onSublimateRing: (Int) -> Unit,
    onGodKingReincarnate: () -> Unit,
    onReturnHub: () -> Unit
) {
    val player = state.player
    val godhood = player.godhood
    val stats = remember(player, state.talents) {
        CombatEngine.computeDerivedStats(player, state.talents)
    }
    var pendingPrimary by remember(godhood.primaryPosition) { mutableStateOf(godhood.primaryPosition) }
    var pendingSecondary by remember(godhood.secondaryPosition) { mutableStateOf(godhood.secondaryPosition) }
    var showReincarnateConfirm by remember { mutableStateOf(false) }

    if (showReincarnateConfirm) {
        AlertDialog(
            onDismissRequest = { showReincarnateConfirm = false },
            containerColor = DungeonStoneDark,
            titleContentColor = DungeonGoldBright,
            textContentColor = ParchmentWhite,
            title = { Text("神王轮回 · 结算本周目", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "确认开启神王转世并结算本周目吗？系统将保留你已累积的所有轮回神格点、永久天赋及深渊最高层纪录，并可选择新武魂重新登神。",
                    color = ParchmentSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReincarnateConfirm = false
                        onGodKingReincarnate()
                    }
                ) {
                    Text("确认轮回转世", color = DungeonGoldBright, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReincarnateConfirm = false }) {
                    Text("留在神界继续征战", color = ParchmentSecondary, fontFamily = PixelMonoFont)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Top Header Banner
        item(key = "divine_header") {
            PixelPanel(borderColor = DungeonGoldBright, backgroundColor = DungeonStoneDark) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "神界征途 · 五重神阶",
                            color = DungeonGoldBright,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${godhood.divineRank.displayName} · 神识 ${godhood.divineSense} · 神位经验 ${godhood.positionExp} · 征伐 ${godhood.clearedDivineBossIds.size}/8",
                            color = ParchmentSecondary,
                            fontSize = 11.sp,
                            fontFamily = PixelMonoFont
                        )
                    }
                    PixelButton(
                        text = "返回斗罗",
                        leadingIcon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onReturnHub,
                        compact = true,
                        containerColor = DungeonStoneMid,
                        borderColor = MpAzure,
                        testTag = "divine_return_hub_btn"
                    )
                }
                if (!state.lastBannerNotice.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFF1E294A))
                            .border(1.dp, DungeonGold.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = state.lastBannerNotice,
                            color = DungeonGoldBright,
                            fontSize = 11.sp,
                            fontFamily = PixelMonoFont
                        )
                    }
                }
            }
        }

        // 2. Five-Tier Divine Rank Ladder
        item(key = "divine_rank_ladder") {
            val rankTiers = DivineRank.entries.filter { it != DivineRank.MORTAL }
            PixelPanel(borderColor = ElemThunder, backgroundColor = DungeonStoneMid) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("五重神阶晋升之路", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                    Text(
                        text = "全属性 +${(godhood.divineRank.statBonusPct * 100).roundToInt()}% · 共鸣Lv.${godhood.divineResonanceLv}",
                        color = HpGreen,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rankTiers.forEach { rank ->
                        val reached = godhood.divineRank.ordinal >= rank.ordinal
                        val current = godhood.divineRank == rank
                        val border = when {
                            current -> DungeonGoldBright
                            reached -> HpGreen
                            else -> DungeonBorderDim.copy(alpha = 0.55f)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (current) Color(0xFF3E290A) else if (reached) Color(0xFF143528) else DungeonAbyss)
                                .border(1.dp, border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${rank.displayName}(+${(rank.statBonusPct * 100).roundToInt()}%)",
                                color = if (current) DungeonGoldBright else if (reached) HpGreen else ParchmentMuted,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "当前有效战力：HP ${formatCompactCombatNumber(stats.maxHp)} · 攻 ${formatCompactCombatNumber(stats.atk)} · 防 ${formatCompactCombatNumber(stats.def)} · 暴 ${(stats.critChance * 100).toInt()}%" +
                        if (godhood.divineRank.sublimationHalfCost) " · ✦ 已解锁半价2,500年百万年升华" else "",
                    color = ParchmentSecondary,
                    fontSize = 10.sp,
                    fontFamily = PixelMonoFont
                )
            }
        }

        // 3. Dual God Position Loadout Selector (6 God Positions)
        item(key = "god_position_selector") {
            PixelPanel(borderColor = Color(godhood.primaryPosition.accentHex), backgroundColor = DungeonStoneMid) {
                Text("神位战阵配置 · 主副双神位共鸣", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "主神位【${godhood.primaryPosition.displayName}】 · 副神位【${godhood.secondaryPosition?.displayName ?: "未配置"}】" +
                        (godhood.superArtifact?.let { " · 超神器【${it.displayName}】" } ?: ""),
                    color = ParchmentWhite,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont
                )
                Spacer(Modifier.height(7.dp))
                Text("选择主神位：", color = ParchmentSecondary, fontSize = 10.sp, fontFamily = PixelMonoFont)
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GodPosition.entries.forEach { pos ->
                        val unlocked = pos in godhood.unlockedPositions
                        val selected = pos == pendingPrimary
                        val posCol = Color(pos.accentHex)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) lerp(DungeonAbyss, posCol, 0.30f) else DungeonAbyss)
                                .border(1.2.dp, if (selected) posCol else if (unlocked) posCol.copy(alpha = 0.45f) else DungeonBorderDim.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .clickable(enabled = unlocked) {
                                    pendingPrimary = pos
                                    if (pendingSecondary == pos) {
                                        pendingSecondary = godhood.unlockedPositions.firstOrNull { it != pos }
                                    }
                                    onSelectGodPositions(pendingPrimary, pendingSecondary)
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (unlocked) pos.displayName else "${pos.displayName}(未解锁)",
                                color = if (selected) ParchmentWhite else if (unlocked) posCol else ParchmentMuted,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (godhood.unlockedPositions.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Text("选择副神位（战斗中可随时切换）：", color = ParchmentSecondary, fontSize = 10.sp, fontFamily = PixelMonoFont)
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GodPosition.entries.filter { it in godhood.unlockedPositions && it != pendingPrimary }.forEach { pos ->
                            val selected = pos == pendingSecondary
                            val posCol = Color(pos.accentHex)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) lerp(DungeonAbyss, posCol, 0.24f) else DungeonAbyss)
                                    .border(1.dp, if (selected) posCol else DungeonBorderDim.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        pendingSecondary = pos
                                        onSelectGodPositions(pendingPrimary, pendingSecondary)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "副·${pos.displayName}",
                                    color = if (selected) posCol else ParchmentSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = PixelMonoFont,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Eight Divine Realm Bosses
        item(key = "divine_bosses_header") {
            Text(
                text = "神界八大强敌镇守关（每阶双Boss齐破自动晋升神阶）",
                color = DungeonGoldBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = PixelMonoFont,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        items(GameData.divineRealmBosses, key = { it.id }) { boss ->
            val cleared = boss.id in godhood.clearedDivineBossIds
            val rankMet = godhood.divineRank.ordinal >= boss.tierRank.ordinal
            val borderCol = when {
                cleared -> HpGreen
                rankMet -> boss.template.element.color
                else -> DungeonBorderDim.copy(alpha = 0.55f)
            }
            PixelPanel(borderColor = borderCol, backgroundColor = DungeonStoneDark) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ElementTag(boss.template.element)
                        boss.template.secondaryElement?.let { ElementTag(it) }
                        Text(
                            text = boss.template.name,
                            color = if (cleared) HpGreen else ParchmentWhite,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (cleared) Color(0xFF143528) else Color(0xFF281D3A))
                            .border(1.dp, if (cleared) HpGreen else DungeonGold.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (cleared) "已首破" else "需求·${boss.tierRank.displayName}",
                            color = if (cleared) HpGreen else DungeonGoldBright,
                            fontSize = 9.5.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "神威机制【${boss.mechanicTitle}】：${boss.mechanicDesc}",
                    color = ElemFire,
                    fontSize = 10.5.sp,
                    fontFamily = PixelMonoFont
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "战利奖励：+${boss.goldReward} 金魂币 · +${boss.heritageReward} 年底蕴 · +${boss.positionExpReward} 神位经验 → 可助晋【${boss.promoteTo.displayName}】",
                    color = ParchmentSecondary,
                    fontSize = 10.sp,
                    fontFamily = PixelMonoFont
                )
                Spacer(Modifier.height(7.dp))
                PixelButton(
                    text = when {
                        !rankMet -> "需晋升【${boss.tierRank.displayName}】解锁"
                        cleared -> "再次切磋讨伐【${boss.template.name}】"
                        else -> "迎战神界强敌 · ${boss.template.name}"
                    },
                    leadingIcon = if (cleared) Icons.Default.CheckCircle else Icons.Default.Whatshot,
                    onClick = { onChallengeBoss(boss.id) },
                    enabled = rankMet,
                    containerColor = if (!rankMet) DungeonStoneMid else if (cleared) Color(0xFF193C2F) else Color(0xFF54182B),
                    borderColor = if (!rankMet) DungeonBorderDim else if (cleared) HpGreen else RingCrimsonGlow,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "divine_boss_${boss.id}"
                )
            }
        }

        // 5. Million-Year Ring Sublimation Shortcut
        val eligibleRings = player.activeRings.withIndex().filter { it.value.years in 100_000 until 1_000_000 }
        if (eligibleRings.isNotEmpty()) {
            val subCost = if (godhood.divineRank.sublimationHalfCost) 2_500 else 5_000
            item(key = "divine_sublimate") {
                PixelPanel(borderColor = RingDivineGold, backgroundColor = DungeonStoneMid) {
                    Text(
                        text = "神赐百万年神环升华（消耗 ${formatCombatNumber(subCost)} 年底蕴）",
                        color = RingDivineGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    eligibleRings.forEach { (idx, ring) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                MiniSerratedGearBadge(tier = ring.tier, element = ring.element, modifier = Modifier.size(28.dp))
                                Text(
                                    text = "第${idx + 1}环 ${ring.skill.name} (${formatYears(ring.years)})",
                                    color = ParchmentWhite,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            PixelButton(
                                text = "升华神环",
                                onClick = { onSublimateRing(idx) },
                                enabled = player.heritageYears >= subCost,
                                containerColor = Color(0xFF5D4211),
                                borderColor = RingDivineGold,
                                compact = true
                            )
                        }
                    }
                }
            }
        }

        // 6. Voluntary God King Reincarnation
        item(key = "divine_reincarnation") {
            PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneDark) {
                Text("神王转世归宗 · 自由结算", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "达成九考成神与五重神阶后，你的当前存档将被永久保留；可随时点击下方按钮主动结算本周目，开启全新轮回！",
                    color = ParchmentSecondary,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(8.dp))
                PixelButton(
                    text = "主动神王转世（保留神格点与无尽纪录）",
                    leadingIcon = Icons.Default.Stars,
                    onClick = { showReincarnateConfirm = true },
                    containerColor = DungeonGoldDeep,
                    borderColor = DungeonGoldBright,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "divine_reincarnate_btn"
                )
            }
        }
    }
}
