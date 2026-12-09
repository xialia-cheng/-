package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.CombatEngine
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.vfx.SerratedGearShowcaseCanvas

@Composable
fun RingAbsorbScreen(
    player: PlayerState,
    talents: ReincarnationTalents = ReincarnationTalents(),
    drop: PendingRingDrop,
    onPreviewRingSound: (RingTier) -> Unit,
    onAbsorbIntoSlot: (Int) -> Unit,
    onDiscard: () -> Unit
) {
    val tier = RingTier.fromYears(drop.years)
    val slotIdx = player.activeRings.size.coerceIn(0, 8)
    val canAbsorb = player.canUnlockNextRingSlot

    val derived = remember(player, talents) { CombatEngine.computeDerivedStats(player, talents) }
    val clashActive = SynergyId.ICE_FIRE_CLASH in derived.activeSynergies
    val safeLimit = player.safeAbsorptionLimit(slotIdx)
    val successRate = CombatEngine.calculateAbsorptionSuccessRate(player, drop.years, slotIdx, drop.isSacrifice)
    val rateColor = when {
        successRate >= 85 -> HpGreen
        successRate >= 55 -> DungeonGoldBright
        else -> DangerRedBright
    }
    val tierBorder = if (tier == RingTier.TEN_THOUSAND_YEAR) tier.edgeColor else tier.primaryColor

    val previewRing = remember(drop) {
        SpiritRing(
            id = "preview_drop",
            slotIndex = slotIdx,
            years = drop.years,
            element = drop.element,
            secondaryElement = drop.secondaryElement,
            sourceBeast = drop.sourceBeast,
            skill = drop.skill,
            bonusSkill = drop.bonusSkill
        )
    }
    val liveSkillMp = CombatEngine.effectiveMpCost(
        ring = previewRing,
        skill = drop.skill,
        maxMp = derived.maxMp,
        iceFireClashActive = clashActive,
        isBonusSkill = false,
        costReductionPct = derived.mpCostReduction
    )
    val powerMult = CombatEngine.ringYearPowerMultiplier(drop.years)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top-Left Synchronized Protagonist Live Status & Ring Configuration
        Box(modifier = Modifier.fillMaxWidth()) {
            HeroLiveStatusHud(
                player = player,
                talents = talents,
                compact = true,
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }

        Text(
            text = if (drop.isSacrifice) "十万年魂兽献祭 · 无痛锯齿红环" else "破境猎魂成功 · 第${slotIdx + 1}魂环凝结",
            style = MaterialTheme.typography.titleLarge,
            color = tier.glowColor
        )

        // Large interactive spinning Serrated Rune-Gear Preview (unobstructed center!)
        Box(
            modifier = Modifier
                .size(220.dp)
                .pixelFrame(backgroundColor = Color(0xFF151E3C), borderColor = tierBorder, cornerRadius = 18.dp)
                .clickable { onPreviewRingSound(tier) },
            contentAlignment = Alignment.Center
        ) {
            SerratedGearShowcaseCanvas(
                rings = remember(previewRing) { listOf(previewRing) },
                modifier = Modifier.fillMaxSize(),
                highlightIndex = -1,
                concentricMode = true
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xC80E142B))
                    .border(1.dp, tierBorder.copy(alpha = 0.78f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(tier.displayName, color = tier.glowColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, fontFamily = PixelMonoFont)
                Text(formatYears(drop.years), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xA80C1226))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = DungeonGoldBright, modifier = Modifier.size(12.dp))
                Text("点击聆听环鸣", color = DungeonGoldBright, fontSize = 9.sp, fontFamily = PixelMonoFont)
            }
        }

        PixelPanel(borderColor = drop.element.color, backgroundColor = DungeonStoneMid, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ElementTag(drop.element)
                    drop.secondaryElement?.let { ElementTag(it) }
                    Text("附带魂技：${drop.skill.name}", style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "${drop.skill.description}（现需 $liveSkillMp MP · ${if (tier.skillCooldown > 0) "冷却 ${tier.skillCooldown}T" else "无CD"} · 威力 ×${String.format(java.util.Locale.US, "%.2f", powerMult)} · 环径 ${(tier.visualScale * 100).toInt()}%）",
                style = MaterialTheme.typography.bodyMedium,
                color = ParchmentSecondary
            )
            drop.bonusSkill?.let { b ->
                val bonusMp = CombatEngine.effectiveMpCost(previewRing, b, derived.maxMp, clashActive, true, derived.mpCostReduction)
                Spacer(Modifier.height(5.dp))
                Text("★ 十万年双魂技附赠：${b.name} (${bonusMp}MP · CD3T · ${b.description})", color = RingCrimsonGlow, fontSize = 11.sp, fontFamily = PixelMonoFont)
            }
            if (slotIdx == 6) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF3A280A))
                        .border(1.dp, RingDivineGold, RoundedCornerShape(7.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "✦ 第七魂环契合定律：吸收时自动同调为当前武魂属性，并觉醒唯一真身技【武魂真身】（两回合全属性+50% · 同系魂技耗蓝-15%）",
                        color = RingDivineGold,
                        fontSize = 10.5.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Grandmaster Theory Over-limit Absorption Calculator Panel
        PixelPanel(borderColor = rateColor, backgroundColor = DungeonStoneDark, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("破境槽位：第${slotIdx + 1}魂环（永久绑定）", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Text("成功率：$successRate%", style = MaterialTheme.typography.titleMedium, color = rateColor)
            }
            Spacer(Modifier.height(6.dp))
            PixelSegmentedBar(
                current = successRate,
                max = 100,
                fillColor = rateColor,
                height = 10.dp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "大师理论安全上限：${formatYears(safeLimit)}  |  本环年限：${formatYears(drop.years)}",
                color = ParchmentWhite,
                fontSize = 11.sp,
                fontFamily = PixelMonoFont
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "✦ 斗罗铁律：魂环吸收后永久绑定不可替换，后续可在魂环殿/灵泉以底蕴温养提升年限。",
                color = HpGreen.copy(alpha = 0.92f),
                fontSize = 10.sp,
                fontFamily = PixelMonoFont
            )
            if (drop.years > safeLimit && !drop.isSacrifice) {
                val backlashPct = (10f * player.difficulty.backlashMult).toInt()
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "⚠ 越级吸收警示：若吸收失败，魂环将碎裂消散并暂时扣除${backlashPct}%最大生命（营地/灵泉疗伤可愈）！",
                    color = DangerRedBright,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton(
                text = "放弃 (+8%底蕴)",
                onClick = onDiscard,
                modifier = Modifier.weight(0.95f),
                containerColor = DungeonStoneMid,
                borderColor = DungeonBorderDim,
                testTag = "discard_ring_btn"
            )
            PixelButton(
                text = "盘膝破境 ($successRate%)",
                leadingIcon = Icons.Default.AutoAwesome,
                onClick = { onAbsorbIntoSlot(slotIdx) },
                enabled = canAbsorb,
                modifier = Modifier.weight(1.05f),
                containerColor = DungeonGoldDeep,
                borderColor = tierBorder,
                testTag = "confirm_absorb_ring_btn"
            )
        }
    }
}

@Composable
fun EventScreen(
    player: PlayerState,
    talents: ReincarnationTalents = ReincarnationTalents(),
    event: DungeonEvent,
    outcomeText: String?,
    outcomeIsNegative: Boolean = false,
    onChoose: (String) -> Unit,
    onContinue: () -> Unit
) {
    val toneColor = when (event.tone) {
        EventTone.FORTUNE -> DungeonGoldBright
        EventTone.MYSTERY -> ElemPoison
        EventTone.CALAMITY -> ElemFire
        EventTone.AMBUSH -> DangerRedBright
    }
    val toneIcon = when (event.tone) {
        EventTone.FORTUNE -> Icons.Default.AutoAwesome
        EventTone.MYSTERY -> Icons.AutoMirrored.Filled.HelpOutline
        EventTone.CALAMITY -> Icons.Default.Warning
        EventTone.AMBUSH -> Icons.Default.Whatshot
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HeroLiveStatusHud(
            player = player,
            talents = talents,
            compact = true
        )
        PixelPanel(borderColor = toneColor, backgroundColor = DungeonStoneMid, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(toneIcon, contentDescription = null, tint = toneColor, modifier = Modifier.size(17.dp))
                    Text("[${event.badge}]", color = toneColor, fontSize = 11.sp, fontFamily = PixelDisplayFont)
                }
                if (event.isForcedFate) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF33111E))
                            .border(1.dp, DangerRedBright.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("突发随机遭遇", color = DangerRedBright, fontSize = 9.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(event.title, style = MaterialTheme.typography.headlineMedium, color = ParchmentWhite)

            if (event.flavorQuote.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0E1428))
                        .border(1.dp, toneColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = event.flavorQuote,
                        color = toneColor.copy(alpha = 0.94f),
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(event.description, style = MaterialTheme.typography.bodyLarge, color = ParchmentSecondary)
            Spacer(Modifier.height(16.dp))

            if (outcomeText == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    event.options.forEach { opt ->
                        PixelButton(
                            text = if (opt.isRisky) "⚠ ${opt.label}" else opt.label,
                            subtitle = opt.previewEffect,
                            onClick = { onChoose(opt.id) },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = if (opt.isRisky) Color(0xFF421727) else DungeonStoneLight,
                            borderColor = if (opt.isRisky) DangerRedBright else toneColor,
                            testTag = "event_opt_${opt.id}"
                        )
                    }
                }
            } else {
                val resColor = if (outcomeIsNegative) DangerRedBright else HpGreen
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (outcomeIsNegative) Color(0xFF28101A) else Color(0xFF0E1728))
                        .border(1.2.dp, resColor, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(outcomeText, color = resColor, style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(14.dp))
                PixelButton(
                    text = "继续探索地牢",
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = toneColor,
                    testTag = "event_continue_btn"
                )
            }
        }
    }
}

@Composable
fun CampfireScreen(
    player: PlayerState,
    talents: ReincarnationTalents = ReincarnationTalents(),
    onSelectAction: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HeroLiveStatusHud(
            player = player,
            talents = talents,
            compact = true
        )
        PixelPanel(borderColor = HpGreen, backgroundColor = DungeonStoneMid, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = HpGreen, modifier = Modifier.size(22.dp))
                Text("篝火营地 · 休整淬炼", style = MaterialTheme.typography.headlineMedium, color = HpGreen)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "温暖的营地篝火驱散了地牢的杀气。选择一项休整行动：",
                style = MaterialTheme.typography.bodyLarge,
                color = ParchmentMuted
            )
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton(
                    text = "深度疗伤与调息",
                    subtitle = if (player.backlashPenaltyPct > 0f) "回复生命魂力 + 彻底清除越级反噬暗伤！" else "恢复生命与满额魂力",
                    leadingIcon = Icons.Default.Favorite,
                    onClick = { onSelectAction("HEAL") },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color(0xFF1D4F37),
                    borderColor = HpGreen,
                    testTag = "camp_heal_btn"
                )
                PixelButton(
                    text = "淬炼最低魂环 (+6%年限)",
                    subtitle = "温养最低年限单环（单次上限+1,200年）",
                    leadingIcon = Icons.Default.Whatshot,
                    onClick = { onSelectAction("FORGE_RING") },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DungeonGoldDeep,
                    borderColor = DungeonGold,
                    testTag = "camp_forge_btn"
                )
                PixelButton(
                    text = "盘膝冥想苦修",
                    subtitle = "获得大量经验值并回满魂力",
                    leadingIcon = Icons.Default.AutoAwesome,
                    onClick = { onSelectAction("MEDITATE") },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DungeonStoneLight,
                    borderColor = MpAzure,
                    testTag = "camp_meditate_btn"
                )
            }
        }
    }
}

@Composable
fun MerchantScreen(
    player: PlayerState,
    talents: ReincarnationTalents = ReincarnationTalents(),
    gold: Int,
    items: List<MerchantItem>,
    notice: String?,
    onBuy: (String) -> Unit,
    onLeave: () -> Unit
) {
    BackHandler(onBack = onLeave)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HeroLiveStatusHud(
            player = player,
            talents = talents,
            compact = true
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Storefront, contentDescription = null, tint = DungeonGold, modifier = Modifier.size(22.dp))
                Text("地牢黑市 · 秘宝行商", style = MaterialTheme.typography.titleLarge, color = DungeonGoldBright)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(DungeonStoneMid)
                    .border(1.dp, DungeonGold.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = DungeonGoldBright, modifier = Modifier.size(14.dp))
                Text("$gold", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
            }
        }
        if (!notice.isNullOrBlank()) {
            Text(notice, color = HpGreen, fontSize = 12.sp, fontFamily = PixelMonoFont)
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.id }) { item ->
                PixelPanel(borderColor = if (item.purchased) DungeonBorderDim.copy(alpha = 0.55f) else DungeonGold, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                            Spacer(Modifier.height(3.dp))
                            Text(item.description, style = MaterialTheme.typography.bodyMedium, color = ParchmentMuted)
                        }
                        Spacer(Modifier.width(8.dp))
                        PixelButton(
                            text = if (item.purchased) "已购" else "${item.cost}金",
                            onClick = { onBuy(item.id) },
                            enabled = !item.purchased && gold >= item.cost,
                            testTag = "buy_${item.id}"
                        )
                    }
                }
            }
        }
        PixelButton(
            text = "离开黑市 · 返回地牢",
            onClick = onLeave,
            modifier = Modifier.fillMaxWidth(),
            testTag = "leave_merchant_btn"
        )
    }
}

@Composable
fun GodTrialSelectScreen(
    player: PlayerState,
    onBack: () -> Unit,
    onStartTrial: (GodTrialPath) -> Unit
) {
    BackHandler(onBack = onBack)
    var pendingLockPath by remember { mutableStateOf<GodTrialPath?>(null) }
    val trialCompleted = player.godTrialStage >= 9 || player.ascendedGodKing

    pendingLockPath?.let { chosen ->
        val pos = chosen.toGodPosition()
        val armor = DivineArmor.forPosition(pos)
        AlertDialog(
            onDismissRequest = { pendingLockPath = null },
            containerColor = DungeonStoneDark,
            titleContentColor = DungeonGoldBright,
            textContentColor = ParchmentWhite,
            title = { Text("开启【${chosen.displayName}】· 永久绑定主神位", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "确认以【${pos.displayName}】作为本局唯一初始主神位开启第1考吗？\n\n" +
                        "• 锁定规则：开启第1考后，本局本命主神位将永久绑定为【${pos.displayName}】不可更改！\n" +
                        "• 成神赐福：通关第9考后自动觉醒神装【${armor.displayName}】、专属超神器与第十神环。\n" +
                        "• 双神之路：飞升神界晋升【一级主神】后，可通过「双神同堂 · 终极对战考核」再赢取第二神位！",
                    color = ParchmentSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingLockPath = null
                        onStartTrial(chosen)
                    }
                ) {
                    Text("确认承接神考", color = DungeonGoldBright, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLockPath = null }) {
                    Text("重新选择", color = ParchmentSecondary, fontFamily = PixelMonoFont)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = DungeonGoldBright, modifier = Modifier.size(22.dp))
            Text("神界大门 · 六大神考九关试炼", style = MaterialTheme.typography.titleLarge, color = DungeonGoldBright)
        }
        Text(
            text = if (trialCompleted) {
                "✦ 你已圆满通过神考九关并继承神位！请前往【神界征途】讨伐神界八大强敌与双神同堂考核。"
            } else {
                "当前神考进度：${player.godTrialStage} / 9 关。开启第1考将永久绑定本命主神位，通关第9考觉醒神装与第十神环！"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (trialCompleted) HpGreen else ParchmentMuted
        )

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(GodTrialPath.entries) { path ->
                val lockedByOther = player.godTrialPath != null && player.godTrialPath != path
                val armor = DivineArmor.forPosition(path.toGodPosition())
                val enabled = !lockedByOther && !trialCompleted
                PixelPanel(borderColor = if (lockedByOther) DungeonBorderDim.copy(alpha = 0.5f) else path.element.color) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                ElementTag(path.element)
                                Text(path.displayName, style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "继承【${path.godTitle}】 · 神装【${armor.displayName}】",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "神域：${path.toGodPosition().domainName} · 掉落十万年至百万年神赐锯齿环",
                                color = ParchmentMuted,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PixelButton(
                            text = when {
                                trialCompleted && !lockedByOther -> "已证神位"
                                lockedByOther -> "已锁他神"
                                else -> "迎战第${(player.godTrialStage + 1).coerceAtMost(9)}考"
                            },
                            onClick = {
                                if (player.godTrialStage == 0 && player.godTrialPath == null) {
                                    pendingLockPath = path
                                } else {
                                    onStartTrial(path)
                                }
                            },
                            enabled = enabled,
                            containerColor = DungeonGoldDeep,
                            borderColor = path.element.color,
                            testTag = "god_trial_${path.name}"
                        )
                    }
                }
            }
        }

        PixelButton(text = "返回地牢整备", onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun EndRunScreen(
    isVictory: Boolean,
    player: PlayerState,
    notice: String?,
    onOpenReincarnation: () -> Unit,
    onEnterEndlessApex: (() -> Unit)? = null,
    onReturnTitle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PixelPanel(
            borderColor = if (isVictory) DungeonGoldBright else DangerRed,
            backgroundColor = DungeonStoneMid,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isVictory) "神王登基 · 万环朝宗！" else "魂力耗尽 · 轮回重修",
                style = MaterialTheme.typography.headlineMedium,
                color = if (isVictory) DungeonGoldBright else DangerRed,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = notice ?: "",
                style = MaterialTheme.typography.bodyLarge,
                color = ParchmentWhite,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatMetricChip("难度", "${player.difficulty.badge}(×${player.difficulty.divinityMult})", player.difficulty.accentColor, Modifier.weight(0.9f))
                StatMetricChip("境界", "${player.realmTitle} Lv.${player.level}", DungeonGoldBright, Modifier.weight(1.2f))
                StatMetricChip("魂环/Boss", "${player.activeRings.size}环/${player.bossesSlain}", ElemFire, Modifier.weight(0.95f))
            }
            Spacer(Modifier.height(18.dp))
            if (isVictory && onEnterEndlessApex != null) {
                PixelButton(
                    text = "踏入无尽深渊 · 神王巅峰榜",
                    subtitle = "携百级双神位直冲深渊高层",
                    onClick = onEnterEndlessApex,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Color(0xFF4C1930),
                    borderColor = RingCrimson
                )
                Spacer(Modifier.height(8.dp))
            }
            PixelButton(
                text = "前往轮回神殿强化永久天赋",
                leadingIcon = Icons.Default.Stars,
                onClick = onOpenReincarnation,
                modifier = Modifier.fillMaxWidth(),
                containerColor = DungeonGoldDeep,
                borderColor = DungeonGold
            )
            Spacer(Modifier.height(8.dp))
            PixelButton(
                text = "返回主标题",
                onClick = onReturnTitle,
                modifier = Modifier.fillMaxWidth(),
                containerColor = DungeonStoneLight,
                borderColor = DungeonBorderDim
            )
        }
    }
}

@Composable
fun SpiritSpringScreen(
    player: PlayerState,
    talents: ReincarnationTalents = ReincarnationTalents(),
    onSelectAction: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Spa, contentDescription = null, tint = ElemIce, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(10.dp))
        Text("拟态修炼灵泉", style = MaterialTheme.typography.headlineMedium, color = ElemIce)
        Spacer(Modifier.height(6.dp))
        val targetTip = if (player.isLevelLocked) {
            "当前已达 Lv.${player.level} 瓶颈！灵泉可助你淬炼吸收上限或温养已有魂环，随后猎魂破境。"
        } else {
            val nextCap = player.nextBreakthroughLevel
            if (nextCap != null) "当前 Lv.${player.level}，距下一十级瓶颈（Lv.$nextCap）还差 ${(nextCap - player.level).coerceAtLeast(0)} 级。"
            else "已齐聚九环，灵泉可进一步夯实修为与魂环年限！"
        }
        Text(
            text = targetTip,
            style = MaterialTheme.typography.bodyMedium,
            color = ParchmentSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))

        val expGain = CombatEngine.spiritSpringCultivateExp(player.currentStageIndex, player.difficulty, talents)
        PixelButton(
            text = "深度冥想冲级 (+$expGain 经验 & 回满魂力)",
            leadingIcon = Icons.Default.AutoAwesome,
            onClick = { onSelectAction("CULTIVATE") },
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF1A3A5C),
            borderColor = MpAzure,
            testTag = "spring_cultivate_btn"
        )
        Spacer(Modifier.height(10.dp))
        PixelButton(
            text = "灵泉洗髓淬体 (安全吸环上限+8% & 清反噬)",
            leadingIcon = Icons.Default.Favorite,
            onClick = { onSelectAction("TEMPER") },
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF1D4D38),
            borderColor = HpGreen,
            testTag = "spring_temper_btn"
        )
        Spacer(Modifier.height(10.dp))
        PixelButton(
            text = if (player.activeRings.isEmpty()) "凝练灵泉精气 (+魂环底蕴)" else "灵泉温养最低环 (+6% · 上限1500年)",
            leadingIcon = Icons.Default.Whatshot,
            onClick = { onSelectAction("NURTURE") },
            modifier = Modifier.fillMaxWidth(),
            containerColor = Color(0xFF4A2552),
            borderColor = RingPurpleGlow,
            testTag = "spring_nurture_btn"
        )
    }
}

@Composable
fun HuntingGroundScreen(
    player: PlayerState,
    targets: List<EnemyTemplate>,
    onSelectTarget: (String) -> Unit,
    onLeave: () -> Unit
) {
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val slotIdx = player.activeRings.size.coerceIn(0, 8)
    val safeLimit = player.safeAbsorptionLimit(slotIdx)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("猎魂秘林 · 择兽猎环", style = MaterialTheme.typography.headlineMedium, color = DungeonGoldBright)
        Text(
            text = if (player.canUnlockNextRingSlot) {
                "✦ 已解锁第${slotIdx + 1}魂环槽！大师理论安全上限约 ${formatYears(safeLimit)}，击杀下方任意魂兽即可凝结破境魂环。"
            } else {
                "当前处于非瓶颈期（Lv.${player.level} · 已装备 ${player.activeRings.size}/${player.maxUnlockedRingSlots} 环），猎杀魂兽将自动炼化为高额经验与魂环底蕴！"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (player.canUnlockNextRingSlot) HpGreen else ParchmentSecondary
        )

        targets.forEach { tpl ->
            val tier = RingTier.fromYears(tpl.baseYears)
            val isAffinity = tpl.element == soul.element || tpl.secondaryElement == soul.element
            val isOverLimit = tpl.baseYears > safeLimit
            val borderCol = when {
                isAffinity -> HpGreen
                tpl.isElite -> ElemFire
                else -> tier.primaryColor
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pixelFrame(backgroundColor = DungeonStoneMid, borderColor = borderCol, cornerRadius = 12.dp)
                    .clickable { onSelectTarget(tpl.id) }
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        ElementTag(tpl.element)
                        tpl.secondaryElement?.let { ElementTag(it) }
                        Text(
                            text = tpl.name + if (tpl.isElite) " [精英]" else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (tpl.isElite) ElemFire else ParchmentWhite
                        )
                    }
                    RingTierTag(tier, tpl.baseYears)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isAffinity) {
                        Text("★ 同源共鸣 +25%", color = HpGreen, fontSize = 10.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
                    }
                    if (player.canUnlockNextRingSlot) {
                        Text(
                            text = if (isOverLimit) "⚠ 越级高危（超过安全上限）" else "✓ 安全吸收区间",
                            color = if (isOverLimit) DangerRedBright else DungeonGoldBright,
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont
                        )
                    }
                }
                if (tpl.introQuote.isNotBlank()) {
                    Text(tpl.introQuote, color = ParchmentSecondary, fontSize = 11.sp, fontFamily = PixelMonoFont)
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        PixelButton(
            text = "暂不猎杀，返回地图",
            onClick = onLeave,
            modifier = Modifier.fillMaxWidth(),
            containerColor = DungeonStoneDark,
            borderColor = DungeonBorderDim
        )
    }
}

