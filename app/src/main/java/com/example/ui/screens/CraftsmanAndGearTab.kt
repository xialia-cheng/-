package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CraftsmanAndGearEngine
import com.example.model.*
import com.example.ui.components.ElementTag
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelSegmentedBar
import com.example.ui.components.formatYears
import com.example.ui.components.pixelFrame
import com.example.ui.theme.*
import com.example.ui.vfx.PixelSoulAndBoneArt

/**
 * Dedicated Soul Guide (魂导器) equipment & Craftsman (工匠) forging / enhancement workshop tab.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CraftsmanAndGearTab(
    player: PlayerState,
    onForgeSoulGuide: (SoulGuideSlot?) -> Unit,
    onEnhanceSoulGuide: (SoulGuideSlot) -> Unit,
    onEnhanceBone: (BoneSlot) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = 魂导器与打造, 1 = 魂骨强化
    var selectedForgeSlot by remember { mutableStateOf<SoulGuideSlot?>(null) }
    val forgeCost = CraftsmanAndGearEngine.forgeGoldCost(player.currentStageIndex)
    val canForge = player.gold >= forgeCost
    val epicLeft = (CraftsmanAndGearEngine.EPIC_PITY_THRESHOLD - player.craftForgePity).coerceAtLeast(1)
    val legLeft = (CraftsmanAndGearEngine.LEGENDARY_PITY_THRESHOLD - player.craftLegendaryPity).coerceAtLeast(1)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Sub-mode switcher
        item(key = "craftsman_header") {
            PixelPanel(borderColor = DungeonGold, backgroundColor = DungeonStoneMid) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null,
                            tint = DungeonGoldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "魂导工坊 · 锻造与强化",
                            style = MaterialTheme.typography.titleMedium,
                            color = DungeonGoldBright
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(DungeonAbyss)
                            .border(1.dp, DungeonGold.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = null,
                            tint = DungeonGoldBright,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${player.gold} 金魂币",
                            color = DungeonGoldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "强化上限 +${CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL}，收益与金魂币投入严格成正比；失败绝不碎装降级且累积祝福。更换更高+0基础装备时 100% 无损继承强化与祝福。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CraftSubTabChip(
                        label = "魂导器 (${player.soulGuides.size}/4)",
                        selected = mode == 0,
                        tag = "craft_sub_guides",
                        modifier = Modifier.weight(1f),
                        onClick = { mode = 0 }
                    )
                    CraftSubTabChip(
                        label = "魂骨强化 (${player.bones.size}/6)",
                        selected = mode == 1,
                        tag = "craft_sub_bones",
                        modifier = Modifier.weight(1f),
                        onClick = { mode = 1 }
                    )
                }
            }
        }

        if (mode == 0) {
            // Forge Soul Guide Card
            item(key = "forge_soul_guide_card") {
                PixelPanel(borderColor = ElemMetal, backgroundColor = DungeonStoneDark) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = DungeonGoldBright, modifier = Modifier.size(16.dp))
                            Text("工匠打造魂导器", style = MaterialTheme.typography.titleMedium, color = DungeonGoldBright)
                        }
                        Text(
                            text = "第${player.currentStageIndex + 1}章工艺 · ${(player.currentStageIndex + 1).coerceAtMost(8)}~${(player.currentStageIndex + 3).coerceAtMost(9)}级",
                            color = ElemIce,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        QualityProbBadge("普通 45%", Color(SoulGuideQuality.COMMON.colorHex))
                        QualityProbBadge("精良 33%", Color(SoulGuideQuality.RARE.colorHex))
                        QualityProbBadge("史诗 17%", Color(SoulGuideQuality.EPIC.colorHex))
                        QualityProbBadge("传说 5%", Color(SoulGuideQuality.LEGENDARY.colorHex))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "保底进度：再打造 $epicLeft 次必出【史诗+】 · 再打造 $legLeft 次必出【传说】",
                        color = DungeonGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SlotFilterPill(
                            label = "随机槽位",
                            selected = selectedForgeSlot == null,
                            onClick = { selectedForgeSlot = null }
                        )
                        SoulGuideSlot.entries.forEach { slot ->
                            SlotFilterPill(
                                label = slot.shortLabel,
                                selected = selectedForgeSlot == slot,
                                onClick = { selectedForgeSlot = slot }
                            )
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    PixelButton(
                        text = if (canForge) {
                            val targetName = selectedForgeSlot?.displayName ?: "随机魂导器"
                            "锻造$targetName · $forgeCost 金魂币"
                        } else {
                            "金魂币不足（需 $forgeCost 金）"
                        },
                        leadingIcon = Icons.Default.Build,
                        onClick = { onForgeSoulGuide(selectedForgeSlot) },
                        enabled = canForge,
                        containerColor = Color(0xFF3A2D12),
                        borderColor = DungeonGold,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "forge_soul_guide_btn"
                    )
                }
            }

            // 4 Soul Guide Slots
            items(SoulGuideSlot.entries, key = { it.name }) { slot ->
                val guide = player.soulGuides[slot]
                SoulGuideCraftCard(
                    slot = slot,
                    guide = guide,
                    playerGold = player.gold,
                    onEnhance = { onEnhanceSoulGuide(slot) }
                )
            }
        } else {
            // Spirit Bone Enhancement List
            val equippedBones = BoneSlot.entries.mapNotNull { slot -> player.bones[slot]?.let { slot to it } }
            if (equippedBones.isEmpty()) {
                item(key = "no_bones_hint") {
                    PixelPanel(borderColor = DungeonBorderDim, backgroundColor = DungeonStoneDark) {
                        Text(
                            text = "尚未融合魂骨。击败精英魂兽、守关 Boss 或探索黑市奇遇即可获取魂骨，随后可在此消耗金魂币强化升级！",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentSecondary
                        )
                    }
                }
            } else {
                items(equippedBones, key = { it.first.name }) { (slot, bone) ->
                    SpiritBoneCraftCard(
                        slot = slot,
                        bone = bone,
                        playerGold = player.gold,
                        onEnhance = { onEnhanceBone(slot) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoulGuideCraftCard(
    slot: SoulGuideSlot,
    guide: SoulGuide?,
    playerGold: Int,
    onEnhance: () -> Unit
) {
    val qualityCol = if (guide != null) Color(guide.quality.colorHex) else DungeonBorderDim
    PixelPanel(
        borderColor = qualityCol,
        backgroundColor = if (guide != null) DungeonStoneMid else DungeonStoneDark
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = DungeonGold
                )
                Text(
                    text = slot.roleHint,
                    color = ParchmentMuted,
                    fontSize = 11.sp
                )
            }
            if (guide != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(lerp(DungeonAbyss, qualityCol, 0.22f))
                        .border(1.dp, qualityCol, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${guide.quality.displayName} · +${guide.enhanceLevel}",
                        color = qualityCol,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Text("未装备", color = ParchmentMuted, fontSize = 11.sp)
            }
        }

        if (guide == null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "空槽位 · 可通过战斗掉落或上方【工匠打造】获取。",
                color = ParchmentSecondary,
                fontSize = 11.sp
            )
            return@PixelPanel
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = guide.name,
            color = ParchmentWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(5.dp))

        val pills = CraftsmanAndGearEngine.nonZeroSoulGuideStatPills(guide)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            pills.forEach { stat ->
                NonBreakingStatPill(stat, qualityCol)
            }
        }

        Spacer(Modifier.height(8.dp))
        if (guide.enhanceLevel >= CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL) {
            val isLegacy = guide.enhanceLevel > CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL
            Text(
                text = if (isLegacy) {
                    "✦ 典藏旧档神工 +${guide.enhanceLevel}（属性完整保留）"
                } else {
                    "✦ 已强化至最高阶 +${CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL}（满级神工）"
                },
                color = DungeonGoldBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            val cost = CraftsmanAndGearEngine.soulGuideEnhanceCost(guide)
            val rate = CraftsmanAndGearEngine.effectiveSuccessRatePct(guide.enhanceLevel, guide.blessing)
            val canAfford = playerGold >= cost
            val deltas = CraftsmanAndGearEngine.soulGuideEnhanceDeltaPreview(guide)

            EnhancePreviewBlock(
                currentLevel = guide.enhanceLevel,
                blessing = guide.blessing,
                ratePct = rate,
                cost = cost,
                canAfford = canAfford,
                deltas = deltas,
                buttonTag = "enhance_guide_${slot.name}",
                onEnhance = onEnhance
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpiritBoneCraftCard(
    slot: BoneSlot,
    bone: SpiritBone,
    playerGold: Int,
    onEnhance: () -> Unit
) {
    val tier = RingTier.fromYears(bone.years)
    val accent = if (tier == RingTier.TEN_THOUSAND_YEAR) Color(0xFFFFB020) else tier.glowColor

    PixelPanel(borderColor = accent, backgroundColor = DungeonStoneMid) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelSoulAndBoneArt.SpiritBonePixelIcon(
                slot = slot,
                element = bone.element,
                years = bone.years,
                modifier = Modifier.size(46.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${bone.name} · ${formatYears(bone.years)}",
                        color = ParchmentWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ElementTag(bone.element)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(lerp(DungeonAbyss, DungeonGold, 0.22f))
                                .border(1.dp, DungeonGold, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "+${bone.enhanceLevel}",
                                color = DungeonGoldBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CraftsmanAndGearEngine.nonZeroBoneStatPills(bone).forEach { stat ->
                        NonBreakingStatPill(stat, accent)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        if (bone.enhanceLevel >= CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL) {
            val isLegacy = bone.enhanceLevel > CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL
            Text(
                text = if (isLegacy) {
                    "✦ 典藏旧档魂骨 +${bone.enhanceLevel}（属性完整保留）"
                } else {
                    "✦ 魂骨已淬炼至满阶 +${CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL}"
                },
                color = DungeonGoldBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            val cost = CraftsmanAndGearEngine.boneEnhanceCost(bone)
            val rate = CraftsmanAndGearEngine.effectiveSuccessRatePct(bone.enhanceLevel, bone.blessing)
            val canAfford = playerGold >= cost
            val deltas = CraftsmanAndGearEngine.boneEnhanceDeltaPreview(bone)

            EnhancePreviewBlock(
                currentLevel = bone.enhanceLevel,
                blessing = bone.blessing,
                ratePct = rate,
                cost = cost,
                canAfford = canAfford,
                deltas = deltas,
                buttonTag = "enhance_bone_${slot.name}",
                onEnhance = onEnhance
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnhancePreviewBlock(
    currentLevel: Int,
    blessing: Int,
    ratePct: Int,
    cost: Int,
    canAfford: Boolean,
    deltas: List<String>,
    buttonTag: String,
    onEnhance: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pixelFrame(backgroundColor = Color(0xFF0C1228), borderColor = DungeonBorderDim.copy(alpha = 0.7f), cornerRadius = 8.dp)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "下阶强化预览 (+$currentLevel → +${currentLevel + 1})",
            color = DungeonGoldBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            deltas.forEach { d ->
                NonBreakingStatPill(d, HpGreen)
            }
        }
        PixelSegmentedBar(
            current = blessing,
            max = CraftsmanAndGearEngine.BLESSING_MAX,
            fillColor = if (blessing >= CraftsmanAndGearEngine.BLESSING_MAX) DungeonGoldBright else ExpViolet,
            label = if (blessing >= CraftsmanAndGearEngine.BLESSING_MAX) {
                "工匠祝福已满 · 下次强化必定成功！"
            } else {
                "工匠祝福（失败不碎不降 · 满100%必成）"
            },
            height = 8.dp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (blessing >= CraftsmanAndGearEngine.BLESSING_MAX) "当前成功率：100%（保底）" else "当前成功率：$ratePct%",
                color = when {
                    ratePct >= 85 -> HpGreen
                    ratePct >= 55 -> DungeonGoldBright
                    else -> AtkHighlight
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                text = "消耗 $cost 金魂币",
                color = if (canAfford) DungeonGoldBright else DangerRedBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
        }
        PixelButton(
            text = if (canAfford) {
                "强化至 +${currentLevel + 1}（成功率 $ratePct% · $cost 金）"
            } else {
                "金魂币不足（需 $cost 金）"
            },
            leadingIcon = Icons.Default.Shield,
            onClick = onEnhance,
            enabled = canAfford,
            containerColor = if (canAfford) Color(0xFF1F4B37) else DungeonStoneDark,
            borderColor = if (canAfford) HpGreen else DungeonBorderDim,
            modifier = Modifier.fillMaxWidth(),
            testTag = buttonTag
        )
    }
}

@Composable
fun NonBreakingStatPill(
    text: String,
    accentColor: Color
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(lerp(DungeonAbyss, accentColor, 0.16f))
            .border(1.dp, accentColor.copy(alpha = 0.65f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = ParchmentWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall,
            softWrap = false,
            maxLines = 1
        )
    }
}

@Composable
private fun CraftSubTabChip(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .testTag(tag)
            .clip(shape)
            .background(if (selected) DungeonGoldDeep else DungeonAbyss)
            .border(1.2.dp, if (selected) DungeonGold else DungeonBorderDim, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) DungeonGoldBright else ParchmentSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            softWrap = false,
            maxLines = 1
        )
    }
}

@Composable
private fun QualityProbBadge(label: String, color: Color) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(lerp(DungeonAbyss, color, 0.18f))
            .border(1.dp, color.copy(alpha = 0.7f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            softWrap = false,
            maxLines = 1
        )
    }
}

@Composable
private fun SlotFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Color(0xFF283A6E) else DungeonAbyss)
            .border(1.dp, if (selected) DungeonGoldBright else DungeonBorderDim, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) DungeonGoldBright else ParchmentSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            softWrap = false,
            maxLines = 1
        )
    }
}
