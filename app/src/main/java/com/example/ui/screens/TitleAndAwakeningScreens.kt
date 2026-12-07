package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.vfx.SerratedGearShowcaseCanvas

@Composable
fun TitleScreen(
    hasSavedRun: Boolean,
    talents: ReincarnationTalents,
    isMuted: Boolean,
    isBgmEnabled: Boolean,
    updateState: com.example.update.AppUpdateUiState = com.example.update.AppUpdateUiState(),
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit,
    onOpenAudioSettings: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onPreviewRingSound: (RingTier) -> Unit,
    onContinue: () -> Unit,
    onNewAwakening: () -> Unit,
    onOpenReincarnation: () -> Unit,
    onOpenSaveDialog: () -> Unit
) {
    // Clean 3-ring Douluo showcase (5000yr Purple + 10000yr matte-ink Black + 5566yr Purple) encircling the hero
    val demoRings = remember {
        listOf(
            SpiritRing("d1", 0, 5000, ElementType.THUNDER, null, "千年", GameData.generateSkillForElement(ElementType.THUNDER, 5000, 0)),
            SpiritRing("d2", 1, 10000, ElementType.DARK, null, "万年", GameData.generateSkillForElement(ElementType.DARK, 10000, 1)),
            SpiritRing("d3", 2, 5566, ElementType.THUNDER, null, "千年", GameData.generateSkillForElement(ElementType.THUNDER, 5566, 2))
        )
    }
    var previewAuditionIdx by remember { mutableIntStateOf(0) }
    val auditionTiers = remember {
        listOf(
            RingTier.THOUSAND_YEAR,
            RingTier.TEN_THOUSAND_YEAR,
            RingTier.HUNDRED_THOUSAND_YEAR,
            RingTier.MILLION_YEAR
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top utility bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(DungeonStoneMid.copy(alpha = 0.85f))
                    .border(1.dp, DungeonGold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = DungeonGoldBright, modifier = Modifier.size(14.dp))
                Text(
                    text = "神格:${talents.divinityPoints}  ·  通关:${talents.totalGodAscensions}",
                    color = DungeonGoldBright,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                AudioControlCluster(
                    isMuted = isMuted,
                    isBgmEnabled = isBgmEnabled,
                    onToggleMute = onToggleMute,
                    onToggleBgm = onToggleBgm,
                    onOpenAudioSettings = onOpenAudioSettings
                )
                GlassIconButton(
                    icon = Icons.Default.Save,
                    contentDescription = "打开存档码窗口",
                    tint = DungeonGold,
                    onClick = onOpenSaveDialog,
                    modifier = Modifier.testTag("title_save_btn")
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 62.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Refined Celestial Title Crest
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "DOULUO ROGUELIKE RPG",
                    color = DungeonGold,
                    fontSize = 9.sp,
                    fontFamily = PixelDisplayFont,
                    letterSpacing = 1.5.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "逗罗大陆：神王之路",
                    color = ParchmentWhite,
                    fontSize = 27.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, DungeonGold, Color.Transparent)
                            )
                        )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "锯齿符文魂环 · 专属环鸣音效 · 纯单机肉鸽地牢",
                    color = ParchmentMuted,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    textAlign = TextAlign.Center
                )
            }

            // Centerpiece Live High-FPS Clean Serrated Rune Spirit Ring Showcase encircling the hero
            val showcaseShape = RoundedCornerShape(16.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(268.dp)
                    .clip(showcaseShape)
                    .border(
                        width = 1.4.dp,
                        brush = Brush.verticalGradient(
                            listOf(DungeonGold.copy(alpha = 0.85f), DungeonBorderDim.copy(alpha = 0.45f))
                        ),
                        shape = showcaseShape
                    )
                    .clickable {
                        val tier = auditionTiers[previewAuditionIdx % auditionTiers.size]
                        previewAuditionIdx++
                        onPreviewRingSound(tier)
                    },
                contentAlignment = Alignment.Center
            ) {
                SerratedGearShowcaseCanvas(
                    rings = demoRings,
                    modifier = Modifier.fillMaxSize(),
                    highlightIndex = -1,
                    concentricMode = false,
                    showFlankSatellites = false,
                    heroElement = ElementType.THUNDER,
                    heroSpriteKey = "thunder",
                    isHeroEvolved = false
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xB80E142B))
                        .border(1.dp, DungeonGold.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = DungeonGoldBright,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "轻触舞台聆听各阶魂环共鸣音效",
                        color = DungeonGoldBright,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Primary Action Stack
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasSavedRun) {
                    PixelButton(
                        text = "继续神王之路",
                        subtitle = "载入本地自动存档",
                        leadingIcon = Icons.Default.PlayArrow,
                        onClick = onContinue,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = Color(0xFF1E523A),
                        borderColor = HpGreen,
                        testTag = "continue_run_btn"
                    )
                }
                PixelButton(
                    text = "武魂觉醒 · 开启新旅途",
                    subtitle = "10大属性武魂 · 随机先天魂力",
                    leadingIcon = Icons.Default.AutoAwesome,
                    onClick = onNewAwakening,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = DungeonGoldDeep,
                    borderColor = DungeonGold,
                    testTag = "new_awakening_btn"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelButton(
                        text = "轮回神格天赋",
                        leadingIcon = Icons.Default.Stars,
                        onClick = onOpenReincarnation,
                        modifier = Modifier.weight(1f),
                        containerColor = DungeonStoneMid,
                        borderColor = ElemThunder,
                        testTag = "reincarnation_btn"
                    )
                    PixelButton(
                        text = "JSON存档码",
                        leadingIcon = Icons.Default.Save,
                        onClick = onOpenSaveDialog,
                        modifier = Modifier.weight(1f),
                        containerColor = DungeonStoneMid,
                        borderColor = DungeonBorderDim,
                        testTag = "save_code_btn"
                    )
                }

                // Version badge + one-tap in-app update trigger
                val hasNewUpdate = updateState.status == com.example.update.UpdateStatus.UPDATE_AVAILABLE ||
                    updateState.status == com.example.update.UpdateStatus.READY_TO_INSTALL
                val updatePillBorder = if (hasNewUpdate) HpGreen else DungeonBorderDim.copy(alpha = 0.7f)
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (hasNewUpdate) Color(0xFF1A4331) else DungeonStoneDark.copy(alpha = 0.85f))
                        .border(1.dp, updatePillBorder, RoundedCornerShape(999.dp))
                        .clickable(onClick = onCheckUpdate)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("check_update_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = if (hasNewUpdate) HpGreen else DungeonGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when {
                            hasNewUpdate -> "发现新版本 ${updateState.releaseInfo?.tagName ?: ""} · 点击立即更新"
                            updateState.status == com.example.update.UpdateStatus.CHECKING -> "v${updateState.currentVersion} · 正在检测更新..."
                            else -> "当前 v${updateState.currentVersion} · 检查更新"
                        },
                        color = if (hasNewUpdate) HpGreen else ParchmentMuted,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = if (hasNewUpdate) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun AwakeningScreen(
    talents: ReincarnationTalents,
    onBack: () -> Unit,
    onPreviewSoul: (ElementType) -> Unit,
    onPreviewDifficulty: (GameDifficulty) -> Unit,
    onConfirmSoul: (String, GameDifficulty) -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedSoulId by remember { mutableStateOf(GameData.martialSouls.first().id) }
    var selectedDifficulty by remember { mutableStateOf(GameDifficulty.NORMAL) }
    val selectedSoul = remember(selectedSoulId) { GameData.soulById(selectedSoulId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回标题",
                tint = DungeonGold,
                onClick = onBack,
                modifier = Modifier.testTag("awakening_back_btn")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("觉醒殿 · 选择初始武魂", style = MaterialTheme.typography.titleLarge, color = DungeonGoldBright)
                Text(
                    "开局随机先天魂力 ${(7 + talents.innateBoostLv).coerceAtMost(10)}~10 级，附带本源锯齿魂环",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentMuted
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Selected Soul Detail Preview with structured Stat Grid Chips
        PixelPanel(
            borderColor = selectedSoul.element.color,
            backgroundColor = DungeonStoneMid,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ElementTag(selectedSoul.element)
                    Text(
                        text = "${selectedSoul.name} → ${selectedSoul.evolvedName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DungeonGold.copy(alpha = 0.16f))
                        .border(1.dp, DungeonGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = selectedSoul.form.displayName,
                        color = DungeonGoldBright,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(selectedSoul.description, style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatMetricChip("生命", "${selectedSoul.baseHp}", HpGreen, Modifier.weight(1f))
                StatMetricChip("魂力", "${selectedSoul.baseMp}", MpAzure, Modifier.weight(1f))
                StatMetricChip("攻击", "${selectedSoul.baseAtk}", ElemFire, Modifier.weight(1f))
            }
            Spacer(Modifier.height(5.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatMetricChip("防御", "${selectedSoul.baseDef}", ShieldAmber, Modifier.weight(1f))
                StatMetricChip("速度", "${selectedSoul.baseSpd}", ElemWind, Modifier.weight(1f))
                StatMetricChip("暴击", "${(selectedSoul.baseCrit * 100).toInt()}%", DungeonGoldBright, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "✦ 形态特性：${selectedSoul.form.perkDesc}",
                color = selectedSoul.element.glowColor,
                fontSize = 11.sp,
                fontFamily = PixelMonoFont
            )
        }

        Spacer(Modifier.height(8.dp))

        // Game Difficulty Selector (Normal / Hard / Shura)
        PixelPanel(
            borderColor = selectedDifficulty.accentColor,
            backgroundColor = DungeonStoneDark,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GameDifficulty.entries.forEach { diff ->
                    val isSel = diff == selectedDifficulty
                    val chipShape = RoundedCornerShape(9.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("difficulty_opt_${diff.name}")
                            .clip(chipShape)
                            .background(if (isSel) diff.accentColor.copy(alpha = 0.22f) else DungeonStoneMid.copy(alpha = 0.7f))
                            .border(
                                width = if (isSel) 1.5.dp else 1.dp,
                                color = if (isSel) diff.accentColor else DungeonBorderDim.copy(alpha = 0.6f),
                                shape = chipShape
                            )
                            .clickable {
                                selectedDifficulty = diff
                                onPreviewDifficulty(diff)
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = diff.displayName,
                            color = if (isSel) diff.accentColor else ParchmentWhite,
                            fontSize = 10.sp,
                            fontFamily = PixelMonoFont,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "神格×${diff.divinityMult}",
                            color = if (isSel) DungeonGoldBright else ParchmentMuted,
                            fontSize = 9.sp,
                            fontFamily = PixelMonoFont,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = selectedDifficulty.description,
                color = ParchmentMuted,
                fontSize = 10.sp,
                fontFamily = PixelMonoFont
            )
        }

        Spacer(Modifier.height(8.dp))

        // List of all 10 Martial Souls (tapping plays each element's unique chime!)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GameData.martialSouls, key = { it.id }) { soul ->
                val isSelected = soul.id == selectedSoulId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("soul_option_${soul.id}")
                        .pixelFrame(
                            backgroundColor = if (isSelected) DungeonStoneLight else DungeonStoneDark,
                            borderColor = if (isSelected) soul.element.color else DungeonBorderDim.copy(alpha = 0.65f)
                        )
                        .clickable {
                            selectedSoulId = soul.id
                            onPreviewSoul(soul.element)
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ElementTag(soul.element)
                            Text(
                                text = soul.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) DungeonGoldBright else ParchmentWhite
                            )
                            Text(
                                text = "[${soul.form.badge}]",
                                color = ParchmentMuted,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = soul.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentMuted
                        )
                        if (soul.signatureArtName.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "特质:${soul.passiveTraitName} · 秘技:【${soul.signatureArtName}】",
                                color = if (soul.canShatterRings) RingCrimsonGlow else soul.element.color,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "已选中",
                            tint = DungeonGoldBright
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PixelButton(
            text = "确认觉醒【${selectedSoul.name}】· ${selectedDifficulty.badge}启程",
            leadingIcon = Icons.Default.AutoAwesome,
            onClick = { onConfirmSoul(selectedSoul.id, selectedDifficulty) },
            modifier = Modifier.fillMaxWidth(),
            containerColor = DungeonGoldDeep,
            borderColor = selectedDifficulty.accentColor,
            testTag = "confirm_awakening_btn"
        )
    }
}

@Composable
fun ReincarnationScreen(
    talents: ReincarnationTalents,
    onBack: () -> Unit,
    onUpgrade: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    data class TalentItem(val key: String, val title: String, val level: Int, val maxLv: Int, val desc: String)
    val entries = listOf(
        TalentItem("innate", "先天满魂力血脉", talents.innateBoostLv, 3, "开局先天魂力下限 +1 级（消耗3神格点）"),
        TalentItem("limit", "神体淬炼", talents.safeLimitLv, 5, "魂环安全吸收年限上限永久 +15%（消耗3神格点）"),
        TalentItem("gear", "锯齿符文共鸣", talents.gearResonanceLv, 5, "全体锯齿魂环主动技威力 +8%（消耗3神格点）"),
        TalentItem("crit", "修罗暴击法则", talents.critMasteryLv, 5, "暴击率 +4%，暴击倍率 +10%（消耗3神格点）"),
        TalentItem("gold", "七宝琉璃商脉", talents.startingGoldLv, 5, "开局初始金魂币 +120（消耗3神格点）")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TwilightScreenBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = DungeonGold,
                onClick = onBack
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("轮回神殿 · 永久神格天赋", style = MaterialTheme.typography.titleLarge, color = DungeonGoldBright)
                Text("当前可用轮回神格点：${talents.divinityPoints}", color = DungeonGold, fontFamily = PixelMonoFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(entries, key = { it.key }) { item ->
                val isMax = item.level >= item.maxLv
                PixelPanel(borderColor = if (isMax) DungeonGold else ElemThunder, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(item.maxLv) { pip ->
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (pip < item.level) DungeonGoldBright else DungeonBorderDim.copy(alpha = 0.45f))
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(item.desc, style = MaterialTheme.typography.bodyMedium, color = ParchmentMuted)
                        }
                        Spacer(Modifier.width(10.dp))
                        PixelButton(
                            text = if (isMax) "满级" else "强化",
                            onClick = { onUpgrade(item.key) },
                            enabled = !isMax && talents.divinityPoints >= 3,
                            testTag = "talent_upgrade_${item.key}"
                        )
                    }
                }
            }
        }
    }
}
