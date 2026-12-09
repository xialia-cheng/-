package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.CombatEngine
import com.example.engine.EndlessAndGodhoodEngine
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.vfx.MiniSerratedGearBadge
import java.util.Locale

@Composable
fun EndlessHubScreen(
    player: PlayerState,
    endless: EndlessRunState,
    talents: ReincarnationTalents,
    battleLog: List<String>,
    savedNickname: String,
    onExploreEvent: () -> Unit,
    onChallengeFloor: () -> Unit,
    onRestHeal: () -> Unit,
    onReforgeTool: () -> Unit,
    onUpgradeRingYears: () -> Unit,
    onOpenLeaderboard: (EndlessModeType) -> Unit,
    onSaveNicknameAndSubmit: (String) -> Unit,
    onAbandonEndless: () -> Unit,
    onReturnTitle: () -> Unit,
    onToggleTwinSoul: () -> Unit = {},
    onSwapGodPosition: () -> Unit = {},
    onSublimateRing: (Int) -> Unit = {}
) {
    val stats = remember(player, talents, endless) {
        CombatEngine.computeDerivedStats(player, talents, endless = endless)
    }
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val scale = EndlessAndGodhoodEngine.floorScale(endless.currentFloor)
    val isBoss = EndlessAndGodhoodEngine.isBossFloor(endless.currentFloor)
    val isElite = EndlessAndGodhoodEngine.isEliteFloor(endless.currentFloor)

    var showSubmitDialog by remember { mutableStateOf(false) }
    var showAbandonConfirm by remember { mutableStateOf(false) }
    var nickInput by remember(savedNickname) { mutableStateOf(savedNickname) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Banner
        PixelPanel(
            borderColor = if (isBoss) RingCrimson else if (isElite) RingPurple else DungeonGold,
            backgroundColor = DungeonStoneDark,
            contentPadding = PaddingValues(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (endless.modeType == EndlessModeType.GOD_KING_APEX) {
                                        Color(0xFF472512)
                                    } else {
                                        Color(0xFF1A3A5A)
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (endless.modeType == EndlessModeType.GOD_KING_APEX) DungeonGold else MpAzure,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = endless.modeType.displayName,
                                color = if (endless.modeType == EndlessModeType.GOD_KING_APEX) DungeonGoldBright else MpAzure,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "第 ${endless.currentFloor} 层",
                            color = ParchmentWhite,
                            fontSize = 18.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (isBoss || isElite) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isBoss) Color(0xFF4D1020) else Color(0xFF341857))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (isBoss) "神王BOSS" else "精英护法",
                                    color = if (isBoss) DangerRedBright else ElemThunder,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${soul.name} · 难度系数 x${String.format(Locale.US, "%.2f", scale)} · 积分 ${formatCombatNumber(endless.abyssScore)}",
                        color = ParchmentSecondary,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelButton(
                        text = "榜单",
                        onClick = { onOpenLeaderboard(endless.modeType) },
                        containerColor = Color(0xFF213058),
                        borderColor = MpAzure,
                        compact = true
                    )
                    PixelButton(
                        text = "上传",
                        onClick = { showSubmitDialog = true },
                        containerColor = DungeonGoldDeep,
                        borderColor = DungeonGold,
                        compact = true
                    )
                }
            }
        }

        // Live Hero Telemetry & Ring Strip
        HeroLiveStatusHud(
            player = player,
            talents = talents,
            statsOverride = stats
        )

        // Scrollable Endless Workspace
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Spirit Tool / Hidden Weapons / Godhood Summary Card
            PixelPanel(borderColor = DungeonBorderDim, backgroundColor = DungeonStoneDark) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val tool = player.spiritTool
                        if (tool != null) {
                            val rarityColor = Color(tool.rarity.colorHex)
                            Text(
                                text = "魂导器：[${tool.rarity.displayName}] ${tool.name} +${tool.enhanceLv}",
                                color = rarityColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "攻+${(tool.atkPct * tool.effectiveMult * 100).toInt()}% 防+${(tool.defPct * tool.effectiveMult * 100).toInt()}% 暴+${(tool.critBonus * 100).toInt()}% 技+${(tool.skillDmgPct * tool.effectiveMult * 100).toInt()}%",
                                color = ParchmentSecondary,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        } else {
                            Text(
                                text = "魂导器：尚未佩戴（奇遇或深渊休整锻造获取）",
                                color = ParchmentMuted,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val godText = if (player.godhood.unlocked) {
                            "${player.godhood.divineRank.displayName} · 主神位：${player.godhood.primaryPosition.displayName}" +
                                (player.godhood.secondaryPosition?.let { " / 副：${it.displayName}" } ?: "") +
                                (player.godhood.superArtifact?.let { " · ${it.displayName}" } ?: "")
                        } else {
                            "神祇战阵：百级成就或十层赐福晋升神位 · 主神启双神考核 · 暗器×${player.hiddenWeapons}"
                        }
                        Text(
                            text = godText,
                            color = if (player.godhood.unlocked) Color(player.godhood.primaryPosition.accentHex) else ParchmentSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (player.godhood.unlocked) FontWeight.Bold else FontWeight.Normal
                        )
                        if (player.godhood.unlocked) {
                            Text(
                                text = "唐门暗器：${player.hiddenWeapons} · 有效战力 攻${formatCombatNumber(stats.atk)} 防${formatCombatNumber(stats.def)} 暴${(stats.critChance * 100).toInt()}%",
                                color = ParchmentMuted,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (player.twinSoulId != null) {
                            PixelButton(
                                text = "切换双武魂",
                                onClick = onToggleTwinSoul,
                                containerColor = Color(0xFF341E54),
                                borderColor = ElemThunder,
                                compact = true
                            )
                        }
                        if (player.godhood.unlocked && player.godhood.secondaryPosition != null) {
                            PixelButton(
                                text = "切换神位",
                                onClick = onSwapGodPosition,
                                containerColor = Color(0xFF423012),
                                borderColor = DungeonGold,
                                compact = true
                            )
                        }
                    }
                }
            }

            // Active Abyss Affixes & Blessings
            if (endless.activeAffixes.isNotEmpty() || endless.blessings.isNotEmpty() ||
                endless.purifiedAffixCount > 0 ||
                endless.xiaobaiAssistFloors > 0 || endless.bijiRegenFloors > 0 || endless.reviveTalismanActive
            ) {
                PixelPanel(borderColor = RingPurple.copy(alpha = 0.72f), backgroundColor = DungeonStoneDark) {
                    Text(
                        text = "深渊词缀与赐福状态",
                        color = DungeonGoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (endless.purifiedAffixCount > 0) {
                        Text(
                            text = "✧ 神界净魔：本局已永久净化 ${endless.purifiedAffixCount} 项深渊负面词缀",
                            color = RingDivineGold,
                            fontSize = 11.sp
                        )
                    }
                    if (endless.affixImmuneFloors > 0) {
                        Text(
                            text = "★ 碧磷七绝花免疫词缀：剩余 ${endless.affixImmuneFloors} 层",
                            color = HpGreen,
                            fontSize = 11.sp
                        )
                    } else if (endless.activeAffixes.isNotEmpty()) {
                        Spacer(Modifier.height(3.dp))
                        endless.activeAffixes.forEach { affix ->
                            Text(
                                text = "• [${affix.title}] ${affix.desc}",
                                color = DangerRedBright,
                                fontSize = 11.sp
                            )
                        }
                    }
                    if (endless.blessings.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "已获深渊赐福(${endless.blessings.size})：" +
                                endless.blessings.joinToString("、") { it.name },
                            color = HpGreen,
                            fontSize = 11.sp
                        )
                    }
                    val tempFlags = buildList {
                        if (endless.xiaobaiAssistFloors > 0) add("小白协战(${endless.xiaobaiAssistFloors}层)")
                        if (endless.bijiRegenFloors > 0) add("翡翠回春(${endless.bijiRegenFloors}层)")
                        if (endless.reviveTalismanActive) add("相思断肠红护命")
                        if (endless.goldenTridentPassive) add("海神三叉戟+12%攻")
                        if (endless.asuraTempSwordFloors > 0) add("修罗幻剑(${endless.asuraTempSwordFloors}层)")
                    }
                    if (tempFlags.isNotEmpty()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "奇遇加持：" + tempFlags.joinToString(" · "),
                            color = MpAzure,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // 10F Boss Post-Victory Rest Shop
            if (endless.restShopAvailable) {
                PixelPanel(borderColor = HpGreen, backgroundColor = Color(0xFF102A22)) {
                    Text(
                        text = "深渊圣泉休整驿站（每十层Boss后开放）",
                        color = HpGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelButton(
                            text = if (endless.restHealedThisFloor) "已泉浴" else "圣泉回复",
                            subtitle = "回血回蓝 65%",
                            onClick = onRestHeal,
                            enabled = !endless.restHealedThisFloor,
                            containerColor = Color(0xFF1A4B34),
                            borderColor = HpGreen,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                        PixelButton(
                            text = if (endless.restForgedThisFloor) "已重铸" else "神匠锻造",
                            subtitle = if (player.spiritTool == null) "获取精良+" else "强化/重铸魂导器",
                            onClick = onReforgeTool,
                            enabled = !endless.restForgedThisFloor,
                            containerColor = Color(0xFF4B3516),
                            borderColor = DungeonGold,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (player.heritageYears >= 300 && player.activeRings.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        PixelButton(
                            text = "消耗 300 年底蕴强化全体魂环年限（现有 ${formatCombatNumber(player.heritageYears)}）",
                            onClick = onUpgradeRingYears,
                            containerColor = Color(0xFF28204A),
                            borderColor = ElemThunder,
                            compact = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Floor Exploration & Battle Action Card
            PixelPanel(
                borderColor = if (isBoss) RingCrimson else DungeonGold,
                backgroundColor = DungeonStoneDark
            ) {
                Text(
                    text = when {
                        isBoss -> "第 ${endless.currentFloor} 层 · 深渊神王镇守战"
                        isElite -> "第 ${endless.currentFloor} 层 · 精英猎杀阵"
                        else -> "第 ${endless.currentFloor} 层 · 深渊回廊"
                    },
                    color = if (isBoss) DangerRedBright else DungeonGoldBright,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isBoss) {
                        "⚠ Boss层警示：第 15 回合起Boss触发「神威狂暴」（每回合攻防穿透 +15%），请把握输出节奏！"
                    } else {
                        "可先探索「深渊奇遇」触发32种原著斗罗事件（灵泉、神兽、暗器、魂导器与神明博弈），再进军本层守卫。"
                    },
                    color = ParchmentSecondary,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelButton(
                        text = if (endless.eventExploredThisFloor) "本层已奇遇" else "探索奇遇事件",
                        subtitle = if (endless.eventExploredThisFloor) "先击败守卫进入下层" else "32重斗罗深渊奇遇",
                        onClick = onExploreEvent,
                        enabled = !endless.eventExploredThisFloor,
                        containerColor = Color(0xFF20345E),
                        borderColor = MpAzure,
                        modifier = Modifier.weight(1f)
                    )
                    PixelButton(
                        text = if (isBoss) "挑战神王Boss" else "迎战第${endless.currentFloor}层",
                        subtitle = "胜利晋级下一层",
                        onClick = onChallengeFloor,
                        containerColor = if (isBoss) Color(0xFF6B182C) else Color(0xFF6E4B14),
                        borderColor = if (isBoss) RingCrimson else DungeonGold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Ring Sublimation Section (when Godhood unlocked and 100k+ rings present)
            val eligibleRings = player.activeRings.withIndex().filter {
                !it.value.isGodRing && it.value.years in 100_000 until 1_000_000
            }
            if (player.godhood.unlocked && eligibleRings.isNotEmpty()) {
                PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneDark) {
                    Text(
                        text = "神王升华 · 十万年魂环晋阶百万年（每枚限升一次）",
                        color = DungeonGoldBright,
                        fontSize = 12.sp,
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
                                MiniSerratedGearBadge(
                                    tier = ring.tier,
                                    element = ring.element,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "第${idx + 1}环 ${ring.skill.name} (${formatCombatNumber(ring.years)}年)",
                                    color = ParchmentWhite,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val subCost = if (player.godhood.divineRank.sublimationHalfCost) 2_500 else 5_000
                            PixelButton(
                                text = "升华百万年",
                                onClick = { onSublimateRing(idx) },
                                enabled = player.heritageYears >= subCost,
                                containerColor = Color(0xFF5D4211),
                                borderColor = DungeonGoldBright,
                                compact = true
                            )
                        }
                    }
                }
            }

            // Recent Battle/Event Log
            if (battleLog.isNotEmpty()) {
                PixelPanel(borderColor = DungeonBorderDim.copy(alpha = 0.7f), backgroundColor = DungeonAbyss) {
                    Text("深渊近况", color = ParchmentMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    battleLog.takeLast(5).forEach { line ->
                        Text(text = "• $line", color = ParchmentSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

        // Bottom Footer Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelButton(
                text = "放弃并结算上榜",
                onClick = { showAbandonConfirm = true },
                containerColor = Color(0xFF421A26),
                borderColor = DangerRed,
                compact = true,
                modifier = Modifier.weight(1f)
            )
            PixelButton(
                text = "保存返回标题",
                onClick = onReturnTitle,
                containerColor = DungeonStoneMid,
                borderColor = DungeonBorderDim,
                compact = true,
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showSubmitDialog) {
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            containerColor = DungeonStoneDark,
            title = { Text("上传当前深渊战绩", color = DungeonGoldBright, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "当前第 ${endless.currentFloor} 层 · 积分 ${formatCombatNumber(endless.abyssScore)} · 写入「${endless.modeType.displayName}」",
                        color = ParchmentSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = nickInput,
                        onValueChange = { if (it.length <= 16) nickInput = it },
                        singleLine = true,
                        label = { Text("魂师尊号（1-16字）") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSubmitDialog = false
                    onSaveNicknameAndSubmit(nickInput)
                }) {
                    Text("确认上传", color = HpGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitDialog = false }) {
                    Text("取消", color = ParchmentMuted)
                }
            }
        )
    }

    if (showAbandonConfirm) {
        AlertDialog(
            onDismissRequest = { showAbandonConfirm = false },
            containerColor = DungeonStoneDark,
            title = { Text("确认结束本次深渊挑战？", color = DangerRedBright, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "结束挑战后将自动保存并上传你的最高层数记录至「${endless.modeType.displayName}」。",
                    color = ParchmentSecondary,
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showAbandonConfirm = false
                    onAbandonEndless()
                }) {
                    Text("结算并上传", color = DangerRedBright, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonConfirm = false }) {
                    Text("继续挑战", color = HpGreen)
                }
            }
        )
    }
}

@Composable
fun EndlessBlessingScreen(
    currentFloor: Int,
    choices: List<AbyssBlessing>,
    onSelectBlessing: (AbyssBlessing) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PixelPanel(borderColor = DungeonGoldBright, backgroundColor = DungeonStoneDark) {
            Text(
                text = "神王阶梯赐福 · 已斩破第 $currentFloor 层Boss",
                color = DungeonGoldBright,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "从以下三项深渊神赐中择一领悟，并自动开启本层圣泉休整：",
                color = ParchmentSecondary,
                fontSize = 12.sp
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            choices.forEach { b ->
                PixelPanel(
                    borderColor = DungeonGold,
                    backgroundColor = lerp(DungeonStoneDark, Color(0xFF281F4A), 0.35f)
                ) {
                    Text(
                        text = "✦ ${b.name}",
                        color = DungeonGoldBright,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = b.desc,
                        color = ParchmentWhite,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    PixelButton(
                        text = "领悟此赐福",
                        onClick = { onSelectBlessing(b) },
                        containerColor = DungeonGoldDeep,
                        borderColor = DungeonGold,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
