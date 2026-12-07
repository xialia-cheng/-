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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val canAppendNew = player.activeRings.size < 9
    var selectedSlot by remember {
        mutableIntStateOf(if (canAppendNew) player.activeRings.size else 0)
    }

    val safeLimit = player.safeAbsorptionLimit(selectedSlot)
    val successRate = CombatEngine.calculateAbsorptionSuccessRate(player, drop.years, selectedSlot, drop.isSacrifice)
    val rateColor = when {
        successRate >= 85 -> HpGreen
        successRate >= 55 -> DungeonGoldBright
        else -> DangerRed
    }
    val tierBorder = if (tier == RingTier.TEN_THOUSAND_YEAR) tier.edgeColor else tier.primaryColor

    val previewRing = remember(drop) {
        SpiritRing(
            id = "preview_drop",
            slotIndex = 0,
            years = drop.years,
            element = drop.element,
            secondaryElement = drop.secondaryElement,
            sourceBeast = drop.sourceBeast,
            skill = drop.skill,
            bonusSkill = drop.bonusSkill
        )
    }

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
            text = if (drop.isSacrifice) "十万年魂兽献祭 · 无痛锯齿红环" else "猎魂成功 · 锯齿魂环凝结",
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
                rings = listOf(previewRing),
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
            Text(drop.skill.description, style = MaterialTheme.typography.bodyMedium, color = ParchmentMuted)
            drop.bonusSkill?.let { b ->
                Spacer(Modifier.height(5.dp))
                Text("★ 十万年双魂技附赠：${b.name} (${b.description})", color = RingCrimsonGlow, fontSize = 11.sp, fontFamily = PixelMonoFont)
            }
        }

        // Over-limit Absorption Calculator Panel with visual gauge
        PixelPanel(borderColor = rateColor, backgroundColor = DungeonStoneDark, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("目标槽位：第${selectedSlot + 1}魂环", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                Text("吸收成功率：$successRate%", style = MaterialTheme.typography.titleMedium, color = rateColor)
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
                text = "当前槽位安全上限：${formatYears(safeLimit)}  |  本环年限：${formatYears(drop.years)}",
                color = ParchmentWhite,
                fontSize = 11.sp,
                fontFamily = PixelMonoFont
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "✦ 等级体魄加成：Lv.${player.level} (×${String.format("%.2f", player.levelLimitMultiplier)}) · 魂师每升一级自动提升安全吸收上限",
                color = HpGreen.copy(alpha = 0.92f),
                fontSize = 10.sp,
                fontFamily = PixelMonoFont
            )
            if (drop.years > safeLimit && !drop.isSacrifice) {
                val backlashPct = (10f * player.difficulty.backlashMult).toInt()
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "⚠ 越级吸收警示：若吸收失败，魂环将碎裂消散并暂时扣除${backlashPct}%最大生命（可在营地疗伤恢复）！",
                    color = DangerRed,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont
                )
            }
        }

        // Slot Selector (Append new slot OR overwrite existing ring to gain 20% Heritage!)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("选择吸收 / 覆盖槽位（覆盖旧环将转化20%年限为永久底蕴）：", color = ParchmentMuted, fontSize = 11.sp, fontFamily = PixelMonoFont)
            if (canAppendNew) {
                val newIdx = player.activeRings.size
                val isSel = selectedSlot == newIdx
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFrame(
                            backgroundColor = if (isSel) Color(0xFF1D4433) else DungeonStoneDark,
                            borderColor = if (isSel) HpGreen else DungeonBorderDim.copy(alpha = 0.6f)
                        )
                        .clickable { selectedSlot = newIdx }
                        .padding(11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("+ 开启第${newIdx + 1}新魂环槽位（推荐）", color = HpGreen, fontWeight = FontWeight.Bold, fontFamily = PixelMonoFont, fontSize = 12.sp)
                    Text("新技能", color = DungeonGoldBright, fontSize = 11.sp, fontFamily = PixelMonoFont)
                }
            }
            player.activeRings.forEachIndexed { idx, oldRing ->
                val isSel = selectedSlot == idx
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pixelFrame(
                            backgroundColor = if (isSel) DungeonStoneLight else DungeonStoneDark,
                            borderColor = if (isSel) DungeonGold else DungeonBorderDim.copy(alpha = 0.6f)
                        )
                        .clickable { selectedSlot = idx }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "覆盖第${idx + 1}环：${oldRing.skill.name} (${formatYears(oldRing.years)})",
                        color = ParchmentWhite,
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
                    Text(
                        "+${(oldRing.years * 0.2f).toInt()}年底蕴",
                        color = DungeonGold,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton(
                text = "放弃(+10%底蕴)",
                onClick = onDiscard,
                modifier = Modifier.weight(0.95f),
                containerColor = DungeonStoneMid,
                borderColor = DungeonBorderDim,
                testTag = "discard_ring_btn"
            )
            PixelButton(
                text = "吸收 ($successRate%)",
                leadingIcon = Icons.Default.AutoAwesome,
                onClick = { onAbsorbIntoSlot(selectedSlot) },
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
        EventTone.AMBUSH -> DangerRed
    }
    val toneIcon = when (event.tone) {
        EventTone.FORTUNE -> Icons.Default.AutoAwesome
        EventTone.MYSTERY -> Icons.Default.HelpOutline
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
                            .background(DangerRed.copy(alpha = 0.22f))
                            .border(1.dp, DangerRed.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("突发随机遭遇", color = DangerRed, fontSize = 9.sp, fontFamily = PixelMonoFont, fontWeight = FontWeight.Bold)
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
                        color = toneColor.copy(alpha = 0.92f),
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(event.description, style = MaterialTheme.typography.bodyLarge, color = ParchmentMuted)
            Spacer(Modifier.height(16.dp))

            if (outcomeText == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    event.options.forEach { opt ->
                        PixelButton(
                            text = if (opt.isRisky) "⚠ ${opt.label}" else opt.label,
                            subtitle = opt.previewEffect,
                            onClick = { onChoose(opt.id) },
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = if (opt.isRisky) Color(0xFF3E1929) else DungeonStoneLight,
                            borderColor = if (opt.isRisky) DangerRed else toneColor,
                            testTag = "event_opt_${opt.id}"
                        )
                    }
                }
            } else {
                val resColor = if (outcomeIsNegative) DangerRed else HpGreen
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
                    text = "淬炼锯齿魂环 (+18%年限)",
                    subtitle = "提升当前所有已装备锯齿魂环年限",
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
            Text("神界大门 · 四大神考九关试炼", style = MaterialTheme.typography.titleLarge, color = DungeonGoldBright)
        }
        Text(
            text = "当前神考进度：${player.godTrialStage} / 9 关。通关第9考击败旧神即可晋升【至高神王】并结算轮回神格点！",
            style = MaterialTheme.typography.bodyMedium,
            color = ParchmentMuted
        )

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(GodTrialPath.entries) { path ->
                val lockedByOther = player.godTrialPath != null && player.godTrialPath != path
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
                            Text("继承神位：【${path.godTitle}】 · 掉落十万年至百万年神赐锯齿魂环", style = MaterialTheme.typography.bodyMedium, color = ParchmentMuted)
                        }
                        Spacer(Modifier.width(8.dp))
                        PixelButton(
                            text = "迎战第${(player.godTrialStage + 1).coerceAtMost(9)}考",
                            onClick = { onStartTrial(path) },
                            enabled = !lockedByOther,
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
    onReturnTitle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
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
