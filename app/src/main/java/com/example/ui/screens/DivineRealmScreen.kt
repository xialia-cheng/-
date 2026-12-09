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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.example.ui.vfx.SerratedGearShowcaseCanvas
import com.example.viewmodel.UiState
import kotlin.math.roundToInt

/**
 * Post-Godhood Mainline Screen: 五重神阶 · 神界征途
 * Enforces Single Primary God Lock, showcases the Hero wearing their Canon Pixel Divine Armor +
 * 10th God Ring + Super Artifact, and hosts the "双神同堂 · 终极对战考核" Dual-God Trial at TIER_1_MAIN_GOD.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DivineRealmScreen(
    state: UiState,
    onLockDualGodTarget: (GodPosition) -> Unit,
    onStartDualGodTrial: () -> Unit,
    onSwapGodPosition: () -> Unit = {},
    onChallengeBoss: (String) -> Unit,
    onSublimateRing: (Int) -> Unit,
    onGodKingReincarnate: () -> Unit,
    onReturnHub: () -> Unit
) {
    val player = state.player
    val godhood = player.godhood
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val stats = remember(player, state.talents) {
        CombatEngine.computeDerivedStats(player, state.talents)
    }
    val primaryArmor = godhood.divineArmor ?: DivineArmor.forPosition(godhood.primaryPosition)
    var confirmDualGodCandidate by remember { mutableStateOf<GodPosition?>(null) }
    var showReincarnateConfirm by remember { mutableStateOf(false) }

    confirmDualGodCandidate?.let { target ->
        val targetArmor = DivineArmor.forPosition(target)
        AlertDialog(
            onDismissRequest = { confirmDualGodCandidate = null },
            containerColor = DungeonStoneDark,
            titleContentColor = DungeonGoldBright,
            textContentColor = ParchmentWhite,
            title = { Text("锁定双神第二神位【${target.displayName}】？", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "确认将【${target.displayName}】锁定为本局唯一的双神考核目标吗？锁定后不可更改！\n\n" +
                        "• 考核内容：击败【${godhood.primaryPosition.displayName} × ${target.displayName}】双神合体二阶段神王虚影。\n" +
                        "• 通关奖赏：永久开启双神同堂、战斗2回合热切双神位、副神装【${targetArmor.displayName}】30%共鸣加成及第十神环双色辉光！",
                    color = ParchmentSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDualGodCandidate = null
                        onLockDualGodTarget(target)
                    }
                ) {
                    Text("永久锁定此神位", color = DungeonGoldBright, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDualGodCandidate = null }) {
                    Text("再斟酌一番", color = ParchmentSecondary, fontFamily = PixelMonoFont)
                }
            }
        )
    }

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

        // 3. Locked Primary God Position + Canon Pixel Divine Armor + Super Artifact Showcase
        item(key = "primary_god_armor_showcase") {
            val posColor = Color(godhood.primaryPosition.accentHex)
            PixelPanel(borderColor = posColor, backgroundColor = DungeonStoneDark) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = posColor, modifier = Modifier.size(18.dp))
                        Text(
                            text = "本命主神位 · 【${godhood.primaryPosition.displayName}】",
                            style = MaterialTheme.typography.titleMedium,
                            color = posColor
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF281D3A))
                            .border(1.dp, DungeonGold.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (godhood.primaryLocked) "神位已铸定" else "已继承",
                            color = DungeonGoldBright,
                            fontSize = 9.5.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Hero wearing Pixel Divine Armor + 10th God Ring live showcase
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, posColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                ) {
                    SerratedGearShowcaseCanvas(
                        rings = player.activeRings,
                        modifier = Modifier.fillMaxSize(),
                        highlightIndex = player.activeRings.indexOfFirst { it.isGodRing || it.tier == RingTier.GOD_RING },
                        concentricMode = false,
                        showFlankSatellites = false,
                        heroElement = soul.element,
                        heroSpriteKey = soul.spriteKey,
                        isHeroEvolved = player.isEvolved,
                        heroSoulId = soul.id,
                        divineArmor = primaryArmor
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xCC0A1024))
                            .border(1.dp, Color(primaryArmor.accentHex).copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "神装 · ${primaryArmor.displayName}",
                            color = Color(primaryArmor.accentHex),
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(7.dp))

                // Divine Armor stats & passive
                val armorStats = buildList {
                    if (primaryArmor.hpPct > 0f) add("生命+${(primaryArmor.hpPct * 100).roundToInt()}%")
                    if (primaryArmor.atkPct > 0f) add("攻击+${(primaryArmor.atkPct * 100).roundToInt()}%")
                    if (primaryArmor.defPct > 0f) add("防御+${(primaryArmor.defPct * 100).roundToInt()}%")
                    if (primaryArmor.mpPct > 0f) add("魂力+${(primaryArmor.mpPct * 100).roundToInt()}%")
                    if (primaryArmor.spdFlat > 0) add("速度+${primaryArmor.spdFlat}")
                    if (primaryArmor.critBonus > 0f) add("暴击+${(primaryArmor.critBonus * 100).roundToInt()}%")
                    if (primaryArmor.critDmgBonus > 0f) add("暴伤+${(primaryArmor.critDmgBonus * 100).roundToInt()}%")
                    if (primaryArmor.armorPenBonus > 0f) add("穿甲+${(primaryArmor.armorPenBonus * 100).roundToInt()}%")
                    if (primaryArmor.dmgReductionPct > 0f) add("减伤+${(primaryArmor.dmgReductionPct * 100).roundToInt()}%")
                    if (primaryArmor.shieldBoostPct > 0f) add("护盾+${(primaryArmor.shieldBoostPct * 100).roundToInt()}%")
                    if (primaryArmor.dotDmgBonus > 0f) add("毒灼+${(primaryArmor.dotDmgBonus * 100).roundToInt()}%")
                    if (primaryArmor.skillDmgBonus > 0f) add("技伤+${(primaryArmor.skillDmgBonus * 100).roundToInt()}%")
                    if (primaryArmor.vampPct > 0f) add("吸血+${(primaryArmor.vampPct * 100).roundToInt()}%")
                    if (primaryArmor.turnHpRegenPct > 0f) add("回血+${(primaryArmor.turnHpRegenPct * 100).roundToInt()}%/T")
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    armorStats.forEach { statText ->
                        NonBreakingStatPill(statText, Color(primaryArmor.accentHex))
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "神装被动【${primaryArmor.passiveName}】：${primaryArmor.passiveDesc}",
                    color = ParchmentWhite,
                    fontSize = 10.5.sp,
                    fontFamily = PixelMonoFont
                )
                godhood.superArtifact?.let { art ->
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF171E3B))
                            .border(1.dp, art.element.glowColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "超神器【${art.displayName}】 · 主动技【${art.activeSkillName}】(${art.activeDivineCost}神力 / CD${art.activeCooldown}T)",
                                color = art.element.glowColor,
                                fontSize = 10.5.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = art.activeSkillDesc,
                                color = ParchmentSecondary,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                    }
                }
            }
        }

        // 4. Dual-God Trial Section ("双神同堂 · 终极对战考核")
        item(key = "dual_god_trial_panel") {
            val sec = godhood.secondaryPosition
            val lockedTarget = godhood.pendingDualGodTarget
            val panelBorder = when {
                godhood.secondaryLocked && sec != null -> RingDivineGold
                godhood.canChallengeDualGodTrial -> Color(0xFFFF6B9E)
                else -> DungeonBorderDim
            }
            PixelPanel(borderColor = panelBorder, backgroundColor = DungeonStoneMid) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (godhood.secondaryLocked) Icons.Default.AutoAwesome else Icons.Default.Lock,
                            contentDescription = null,
                            tint = panelBorder,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "双神同堂 · 终极对战考核",
                            style = MaterialTheme.typography.titleMedium,
                            color = DungeonGoldBright
                        )
                    }
                    Text(
                        text = when {
                            godhood.secondaryLocked && sec != null -> "双神已成 ✦"
                            godhood.canChallengeDualGodTrial && lockedTarget != null -> "待战融合Boss"
                            godhood.canChallengeDualGodTrial -> "择定第二神位"
                            else -> "一级主神解锁"
                        },
                        color = if (godhood.secondaryLocked) HpGreen else DungeonGoldBright,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(6.dp))

                when {
                    godhood.secondaryLocked && sec != null -> {
                        val secArmor = godhood.secondaryDivineArmor ?: DivineArmor.forPosition(sec)
                        Text(
                            text = "双神共鸣已成：【${godhood.primaryPosition.displayName}】 × 【${sec.displayName}】",
                            color = RingDivineGold,
                            fontSize = 12.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "• 战斗中每2回合可无缝热切主副神位与超神器，第十神环绽放双神异色辉光！\n" +
                                "• 副神装【${secArmor.displayName}】常驻提供 30% 属性共鸣加成。",
                            color = ParchmentSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = PixelMonoFont
                        )
                        Spacer(Modifier.height(8.dp))
                        PixelButton(
                            text = "立即互换主副神位（主：${sec.displayName} / 副：${godhood.primaryPosition.displayName}）",
                            leadingIcon = Icons.Default.SwapHoriz,
                            onClick = onSwapGodPosition,
                            containerColor = Color(0xFF1F3854),
                            borderColor = MpAzure,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "divine_swap_positions_btn"
                        )
                    }

                    godhood.canChallengeDualGodTrial && lockedTarget != null -> {
                        val targetCol = Color(lockedTarget.accentHex)
                        val targetArmor = DivineArmor.forPosition(lockedTarget)
                        Text(
                            text = "已永久锁定第二神位目标：【${lockedTarget.displayName}】 · 副神装【${targetArmor.displayName}】",
                            color = targetCol,
                            fontSize = 11.5.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "考核强敌：【${godhood.primaryPosition.displayName} × ${lockedTarget.displayName} · 双神融合虚影】（二阶段狂暴Boss，50%血量切换神位并展开双神领域）。战败无惩罚可随时重战！",
                            color = ParchmentSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = PixelMonoFont
                        )
                        Spacer(Modifier.height(8.dp))
                        PixelButton(
                            text = "开启双神同堂 · 终极对战考核",
                            leadingIcon = Icons.Default.Whatshot,
                            onClick = onStartDualGodTrial,
                            containerColor = Color(0xFF611632),
                            borderColor = RingCrimsonGlow,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "start_dual_god_trial_btn"
                        )
                    }

                    godhood.canChallengeDualGodTrial -> {
                        Text(
                            text = "已达【一级主神】！从其余五大神位中择定唯一第二神位（永久锁定，不可更换），击败双神融合考核Boss后即可成就双神同堂：",
                            color = ParchmentSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = PixelMonoFont
                        )
                        Spacer(Modifier.height(7.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GodPosition.entries.filter { it != godhood.primaryPosition }.forEach { candidate ->
                                val col = Color(candidate.accentHex)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(lerp(DungeonAbyss, col, 0.22f))
                                        .border(1.2.dp, col.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                                        .testTag("dual_god_candidate_${candidate.name}")
                                        .clickable { confirmDualGodCandidate = candidate }
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "择定 · ${candidate.displayName}",
                                        color = col,
                                        fontSize = 10.5.sp,
                                        fontFamily = PixelMonoFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "神位铁律：单周目初始仅承单一本命主神位【${godhood.primaryPosition.displayName}】。讨伐下方神界强敌晋升至【一级主神】后，即可开启「双神同堂 · 终极对战考核」赢取第二神位！",
                            color = ParchmentMuted,
                            fontSize = 10.5.sp,
                            fontFamily = PixelMonoFont
                        )
                    }
                }
            }
        }

        // 5. Eight Divine Realm Bosses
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

        // 6. Million-Year Ring Sublimation Shortcut
        val eligibleRings = player.activeRings.withIndex().filter {
            !it.value.isGodRing && it.value.years in 100_000 until 1_000_000
        }
        if (eligibleRings.isNotEmpty()) {
            val subCost = if (godhood.divineRank.sublimationHalfCost) 2_500 else 5_000
            item(key = "divine_sublimate") {
                PixelPanel(borderColor = RingDivineGold, backgroundColor = DungeonStoneMid) {
                    Text(
                        text = "神赐百万年魂环升华（消耗 ${formatCombatNumber(subCost)} 年底蕴）",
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
                                text = "升华百万年",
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

        // 7. Voluntary God King Reincarnation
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
