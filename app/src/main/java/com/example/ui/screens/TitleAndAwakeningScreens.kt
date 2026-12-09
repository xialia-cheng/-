package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.vfx.PixelSoulAndBoneArt
import com.example.ui.vfx.SerratedGearShowcaseCanvas

@Composable
fun TitleScreen(
    hasSavedRun: Boolean,
    talents: ReincarnationTalents,
    isMuted: Boolean,
    isBgmEnabled: Boolean,
    updateState: com.example.update.AppUpdateUiState = com.example.update.AppUpdateUiState(),
    hasEndlessRun: Boolean = false,
    notice: String? = null,
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit,
    onOpenAudioSettings: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onPreviewRingSound: (RingTier) -> Unit,
    onContinue: () -> Unit,
    onNewAwakening: () -> Unit,
    onStartEndless: (EndlessModeType) -> Unit = {},
    onContinueEndless: () -> Unit = {},
    onOpenLeaderboard: () -> Unit = {},
    onOpenReincarnation: () -> Unit,
    onQuickSave: () -> Unit = {},
    onOpenSaveDialog: () -> Unit
) {
    // Showcase distinct proportional 7-tier rings: 0=常规四环, 1=百万年魂环, 2=第十神环+海神神装
    var showcaseStage by remember { mutableIntStateOf(0) }
    val demoRings = remember(showcaseStage) {
        buildList {
            add(SpiritRing("d1", 0, 400, ElementType.GRASS, null, "百年", GameData.generateSkillForElement(ElementType.GRASS, 400, 0)))
            add(SpiritRing("d2", 1, 5000, ElementType.THUNDER, null, "千年", GameData.generateSkillForElement(ElementType.THUNDER, 5000, 1)))
            add(SpiritRing("d3", 2, 30000, ElementType.DARK, null, "万年", GameData.generateSkillForElement(ElementType.DARK, 30000, 2)))
            add(SpiritRing("d4", 3, 120000, ElementType.FIRE, null, "十万年", GameData.generateSkillForElement(ElementType.FIRE, 120000, 3)))
            if (showcaseStage >= 1) {
                add(SpiritRing("d5", 4, 1_000_000, ElementType.LIGHT, null, "百万年", GameData.generateSkillForElement(ElementType.LIGHT, 1_000_000, 4)))
            }
            if (showcaseStage >= 2) {
                add(
                    SpiritRing(
                        id = "d6_god",
                        slotIndex = 9,
                        years = 1_500_000,
                        element = ElementType.ICE,
                        secondaryElement = ElementType.METAL,
                        sourceBeast = "海神神赐",
                        skill = GameData.generateSkillForElement(ElementType.ICE, 1_500_000, 9),
                        isGodRing = true,
                        godPosition = GodPosition.SEA_GOD,
                        secondaryGodPosition = GodPosition.ASURA_GOD
                    )
                )
            }
        }
    }
    var previewAuditionIdx by remember { mutableIntStateOf(0) }
    val auditionTiers = remember {
        listOf(
            RingTier.THOUSAND_YEAR,
            RingTier.TEN_THOUSAND_YEAR,
            RingTier.HUNDRED_THOUSAND_YEAR,
            RingTier.MILLION_YEAR,
            RingTier.GOD_RING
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
                    contentDescription = "快速本地存档",
                    tint = HpGreen,
                    onClick = onQuickSave,
                    modifier = Modifier.testTag("title_save_btn")
                )
            }
        }
        if (!notice.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp, start = 20.dp, end = 20.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE8132620))
                    .border(1.dp, HpGreen.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = notice,
                    color = HpGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(start = 20.dp, end = 20.dp, top = 66.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    color = ParchmentSecondary,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    textAlign = TextAlign.Center
                )
            }

            // Centerpiece Live High-FPS Tier-Scaled Serrated Rune Spirit Ring Showcase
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
                    isHeroEvolved = showcaseStage >= 1,
                    heroSoulId = "blue_lightning_dragon",
                    divineArmor = if (showcaseStage >= 2) DivineArmor.SEA_GOD_ARMOR else null
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xC80A0F24))
                        .border(1.dp, if (showcaseStage > 0) RingDivineGold else DungeonBorderDim, RoundedCornerShape(999.dp))
                        .clickable {
                            showcaseStage = (showcaseStage + 1) % 3
                            val previewTier = when (showcaseStage) {
                                2 -> RingTier.GOD_RING
                                1 -> RingTier.MILLION_YEAR
                                else -> RingTier.HUNDRED_THOUSAND_YEAR
                            }
                            onPreviewRingSound(previewTier)
                        }
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = when (showcaseStage) {
                            2 -> "✦ 第十神环 · 神装显圣"
                            1 -> "✦ 百万年魂环显化"
                            else -> "切换百万年/神环"
                        },
                        color = if (showcaseStage > 0) RingDivineGlow else ParchmentSecondary,
                        fontSize = 9.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xC80A0F24))
                        .border(1.dp, DungeonGold.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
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
            var showEndlessPicker by remember { mutableStateOf(false) }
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
                    subtitle = "10大经典武魂 · 先天魂力觉醒",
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
                        text = if (hasEndlessRun) "无尽深渊(可续战)" else "无尽深渊 · 试炼塔",
                        subtitle = "32重奇遇 · 双模式冲层",
                        onClick = { showEndlessPicker = true },
                        modifier = Modifier.weight(1.15f),
                        containerColor = Color(0xFF4C1930),
                        borderColor = RingCrimson,
                        testTag = "endless_abyss_btn"
                    )
                    PixelButton(
                        text = "深渊双榜",
                        subtitle = "全服风云录",
                        onClick = onOpenLeaderboard,
                        modifier = Modifier.weight(0.85f),
                        containerColor = Color(0xFF1A315A),
                        borderColor = MpAzure,
                        testTag = "leaderboard_btn"
                    )
                }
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

                if (showEndlessPicker) {
                    AlertDialog(
                        onDismissRequest = { showEndlessPicker = false },
                        containerColor = DungeonStoneDark,
                        title = {
                            Text(
                                text = "无尽深渊 · 选择试炼模式",
                                color = DungeonGoldBright,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (hasEndlessRun) {
                                    PixelButton(
                                        text = "继续上次无尽深渊进度",
                                        subtitle = "载入深渊自动存档",
                                        onClick = {
                                            showEndlessPicker = false
                                            onContinueEndless()
                                        },
                                        containerColor = Color(0xFF1A4B34),
                                        borderColor = HpGreen,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                PixelButton(
                                    text = "公平肉鸽爬塔（无尽爬塔榜）",
                                    subtitle = "Lv.30 标准三环公平起跑 · 纯深渊构筑",
                                    onClick = {
                                        showEndlessPicker = false
                                        onStartEndless(com.example.model.EndlessModeType.ROGUELIKE_CLIMB)
                                    },
                                    containerColor = Color(0xFF1A3A5A),
                                    borderColor = MpAzure,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                PixelButton(
                                    text = "神王巅峰直冲（神王巅峰榜）",
                                    subtitle = if (hasSavedRun) "继承当前主线存档 / 百级神位战力冲层" else "开启百级双神位直接挑战深渊高层",
                                    onClick = {
                                        showEndlessPicker = false
                                        onStartEndless(com.example.model.EndlessModeType.GOD_KING_APEX)
                                    },
                                    containerColor = DungeonGoldDeep,
                                    borderColor = DungeonGold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = { showEndlessPicker = false }) {
                                Text("取消", color = ParchmentMuted)
                            }
                        }
                    )
                }

                // Version badge + one-tap in-app update trigger with explicit status feedback (Item 11)
                val hasNewUpdate = updateState.status == com.example.update.UpdateStatus.UPDATE_AVAILABLE ||
                    updateState.status == com.example.update.UpdateStatus.READY_TO_INSTALL
                val isUpToDate = updateState.status == com.example.update.UpdateStatus.UP_TO_DATE
                val isError = updateState.status == com.example.update.UpdateStatus.ERROR
                val updatePillBorder = when {
                    hasNewUpdate -> HpGreen
                    isUpToDate -> DungeonGold.copy(alpha = 0.85f)
                    isError -> DangerRedBright.copy(alpha = 0.85f)
                    else -> DungeonBorderDim.copy(alpha = 0.7f)
                }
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
                        tint = when {
                            hasNewUpdate -> HpGreen
                            isError -> DangerRedBright
                            else -> DungeonGold
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when (updateState.status) {
                            com.example.update.UpdateStatus.UPDATE_AVAILABLE,
                            com.example.update.UpdateStatus.READY_TO_INSTALL -> "发现新版本 ${updateState.releaseInfo?.tagName ?: ""} · 点击立即更新"
                            com.example.update.UpdateStatus.DOWNLOADING -> "正在下载更新 ${(updateState.downloadProgress * 100f).toInt().coerceIn(0, 100)}%..."
                            com.example.update.UpdateStatus.CHECKING -> "v${updateState.currentVersion} · 正在检测新版本..."
                            com.example.update.UpdateStatus.UP_TO_DATE -> "当前 v${updateState.currentVersion} · 已是最新版本 ✓"
                            com.example.update.UpdateStatus.ERROR -> "v${updateState.currentVersion} · 检测失败，点击重试"
                            else -> "当前 v${updateState.currentVersion} · 检查更新"
                        },
                        color = when {
                            hasNewUpdate -> HpGreen
                            isUpToDate -> DungeonGoldBright
                            isError -> DangerRedBright
                            else -> ParchmentMuted
                        },
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = if (hasNewUpdate || isUpToDate) FontWeight.Bold else FontWeight.Normal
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
    var previewEvolved by remember { mutableStateOf(false) }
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
                    "10 大斗罗经典武魂 · 先天 ${(6 + talents.innateBoostLv).coerceAtMost(10)}~10 级开局",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentSecondary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Selected Soul Detail Preview with live MartialSoulPixelShowcase + Evolved toggle
        PixelPanel(
            borderColor = if (previewEvolved) RingDivineGold else selectedSoul.element.color,
            backgroundColor = DungeonStoneMid,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelSoulAndBoneArt.MartialSoulPixelShowcase(
                    soulId = selectedSoul.id,
                    isEvolved = previewEvolved,
                    modifier = Modifier
                        .size(66.dp)
                        .clickable { previewEvolved = !previewEvolved }
                )
                Column(modifier = Modifier.weight(1f)) {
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
                            ElementTag(selectedSoul.element)
                            Text(
                                text = if (previewEvolved) selectedSoul.evolvedName else selectedSoul.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (previewEvolved) RingDivineGlow else ParchmentWhite
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (previewEvolved) Color(0xFF3D2E10) else DungeonGold.copy(alpha = 0.16f))
                                .border(1.dp, if (previewEvolved) RingDivineGold else DungeonGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .clickable { previewEvolved = !previewEvolved }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (previewEvolved) "进化态 ✦" else "${selectedSoul.form.displayName} (点看进化)",
                                color = if (previewEvolved) RingDivineGlow else DungeonGoldBright,
                                fontSize = 9.sp,
                                fontFamily = PixelMonoFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "特质 · ${selectedSoul.passiveTraitName}：${selectedSoul.passiveTraitDesc}",
                        color = selectedSoul.element.glowColor,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "秘技 · ${selectedSoul.signatureArtName}：${selectedSoul.signatureArtDesc}",
                        color = ParchmentSecondary,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        maxLines = 2
                    )
                }
            }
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
                            color = if (isSel) DungeonGoldBright else ParchmentSecondary,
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
                color = ParchmentSecondary,
                fontSize = 10.sp,
                fontFamily = PixelMonoFont
            )
        }

        Spacer(Modifier.height(8.dp))

        // List of all 10 Martial Souls with 38dp Pixel Showcase Icons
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
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelSoulAndBoneArt.MartialSoulPixelShowcase(
                        soulId = soul.id,
                        isEvolved = false,
                        modifier = Modifier.size(38.dp),
                        showFrame = false
                    )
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
                                color = ParchmentSecondary,
                                fontSize = 10.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = soul.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentSecondary
                        )
                        if (soul.signatureArtName.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "特质:${soul.passiveTraitName} · 秘技:【${soul.signatureArtName}】",
                                color = if (soul.canShatterRings) RingCrimsonGlow else soul.element.glowColor,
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

    data class TalentItem(
        val key: String,
        val category: String,
        val title: String,
        val level: Int,
        val maxLv: Int,
        val accent: Color,
        val desc: String
    )
    val categories = remember { listOf("全部", "攻伐战魂", "玄天绝学", "机缘造化") }
    var selectedCategory by remember { mutableStateOf("全部") }

    val allEntries = listOf(
        // Path 1: 攻伐战魂 (Offensive Martial Path)
        TalentItem("gear", "攻伐战魂", "锯齿符文共鸣", talents.gearResonanceLv, 5, RingPurpleGlow, "全体锯齿魂环主动技威力 +6%/级"),
        TalentItem("crit", "攻伐战魂", "修罗暴击法则", talents.critMasteryLv, 5, DangerRedBright, "暴击率 +3.5%、暴击伤害 +8%/级"),
        TalentItem("elem", "攻伐战魂", "本源元素亲和", talents.elemAffinityLv, 5, ElemFire, "同属性魂技共鸣 +4%、灼烧/剧毒DoT +6%/级"),
        TalentItem("armor", "攻伐战魂", "破盾穿甲专精", talents.armorBreakLv, 5, ElemMetal, "全攻击额外无视防御 +3%、破盾伤害 +10%/级"),
        // Path 2: 玄天绝学 (Mystic Heaven Arts)
        TalentItem("soul_pool", "玄天绝学", "玄天魂海吐纳", talents.soulPoolLv, 5, MpAzure, "最大魂力上限 +6%、普攻回蓝额外 +1.5%上限/级"),
        TalentItem("cost_ctrl", "玄天绝学", "魂技凝练节流", talents.spiritCostCtrlLv, 4, ElemIce, "所有魂环/本命/绝技消耗 -4%/级（上限-16%）"),
        TalentItem("iron_body", "玄天绝学", "泰坦玄铁锻体", talents.ironBodyLv, 5, HpGreen, "最大生命 +6%、防御 +5%、开战护盾 +3%生命/级"),
        TalentItem("agility", "玄天绝学", "鬼影迷踪身法", talents.agilityStepLv, 5, ElemWind, "速度 +2、闪避率 +2%、先手暴击率 +2%/级"),
        // Path 3: 机缘造化 (Destiny & Fortune)
        TalentItem("innate", "机缘造化", "先天满魂力血脉", talents.innateBoostLv, 3, DungeonGoldBright, "开局先天魂力下限 +1 级"),
        TalentItem("limit", "机缘造化", "神体极限淬炼", talents.safeLimitLv, 5, ElemLight, "魂环安全吸收年限上限永久 +15%/级"),
        TalentItem("gold", "机缘造化", "七宝琉璃商脉", talents.startingGoldLv, 5, ShieldAmber, "开局金魂币 +120/级（每2级+1恢复香肠）"),
        TalentItem("fortune", "机缘造化", "斗罗气运眷顾", talents.fortuneHunterLv, 5, ElemPoison, "战斗经验/底蕴 +8%、精英爆骨率 +5%、魂骨年份 +6%/级")
    )
    val visibleEntries = remember(selectedCategory, allEntries) {
        if (selectedCategory == "全部") allEntries else allEntries.filter { it.category == selectedCategory }
    }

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
                Text("轮回神殿 · 十二神格天赋", style = MaterialTheme.typography.titleLarge, color = DungeonGoldBright)
                Text("当前可用轮回神格点：${talents.divinityPoints}", color = DungeonGold, fontFamily = PixelMonoFont, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))

        // 3 Talent Branch Category Filter Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                val isSel = cat == selectedCategory
                val shape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (isSel) DungeonGoldDeep else DungeonStoneDark)
                        .border(1.dp, if (isSel) DungeonGoldBright else DungeonBorderDim, shape)
                        .clickable { selectedCategory = cat }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat,
                        color = if (isSel) DungeonGoldBright else ParchmentSecondary,
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.weight(1f)) {
            items(visibleEntries, key = { it.key }) { item ->
                val isMax = item.level >= item.maxLv
                val upgradeCost = ReincarnationTalents.upgradeCost(item.level)
                val canAfford = !isMax && talents.divinityPoints >= upgradeCost
                PixelPanel(borderColor = if (isMax) DungeonGold else item.accent, modifier = Modifier.fillMaxWidth()) {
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
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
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
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "[${item.category}] ${item.desc}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentSecondary
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        PixelButton(
                            text = if (isMax) "满级" else "强化(${upgradeCost}点)",
                            onClick = { onUpgrade(item.key) },
                            enabled = canAfford,
                            containerColor = if (canAfford) DungeonGoldDeep else DungeonStoneDark,
                            borderColor = if (canAfford) DungeonGold else DungeonBorderDim,
                            testTag = "talent_upgrade_${item.key}"
                        )
                    }
                }
            }
        }
    }
}
