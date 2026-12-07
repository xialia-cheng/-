package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    onToggleMute: () -> Unit,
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF141A33), Color(0xFF1C2447), Color(0xFF11162B))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top utility bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(DungeonStoneMid)
                    .border(1.dp, DungeonGoldDeep)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "神格点: ${talents.divinityPoints} | 神王通关: ${talents.totalGodAscensions}",
                    color = DungeonGoldBright,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onOpenSaveDialog,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("title_save_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = "打开存档码窗口", tint = DungeonGold)
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("title_mute_btn")
                ) {
                    Icon(
                        if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "切换8-bit音效静音",
                        tint = if (isMuted) ParchmentMuted else DungeonGold
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "16-BIT PIXEL ROGUELIKE",
                    color = DungeonGold,
                    fontSize = 10.sp,
                    fontFamily = PixelDisplayFont
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "逗罗大陆：神王之路",
                    color = ParchmentWhite,
                    fontSize = 26.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "锯齿符文魂环 · 高帧率粒子特效 · 纯单机肉鸽地牢",
                    color = ParchmentMuted,
                    fontSize = 12.sp,
                    fontFamily = PixelMonoFont,
                    textAlign = TextAlign.Center
                )
            }

            // Centerpiece Live High-FPS Clean Serrated Rune Spirit Ring Showcase encircling the hero
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(265.dp)
                    .border(2.dp, DungeonGoldDeep),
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
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color(0xAA0D1329))
                        .border(1.dp, DungeonGoldDeep)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "符文锯齿魂环 · 60-120FPS",
                        color = DungeonGoldBright,
                        fontSize = 9.sp,
                        fontFamily = PixelMonoFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasSavedRun) {
                    PixelButton(
                        text = "继续神王之路",
                        subtitle = "载入本地自动存档",
                        onClick = onContinue,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = Color(0xFF1F4B34),
                        borderColor = HpGreen,
                        testTag = "continue_run_btn"
                    )
                }
                PixelButton(
                    text = "武魂觉醒 · 开启新旅途",
                    subtitle = "10大属性武魂 · 随机先天魂力",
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
                        onClick = onOpenReincarnation,
                        modifier = Modifier.weight(1f),
                        containerColor = DungeonStoneMid,
                        borderColor = ElemThunder,
                        testTag = "reincarnation_btn"
                    )
                    PixelButton(
                        text = "JSON存档码",
                        onClick = onOpenSaveDialog,
                        modifier = Modifier.weight(1f),
                        containerColor = DungeonStoneMid,
                        borderColor = DungeonBorderDim,
                        testTag = "save_code_btn"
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
    onConfirmSoul: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedSoulId by remember { mutableStateOf(GameData.martialSouls.first().id) }
    val selectedSoul = remember(selectedSoulId) { GameData.soulById(selectedSoulId) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DungeonAbyss)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("awakening_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回标题", tint = DungeonGold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("觉醒殿 · 选择初始武魂", style = MaterialTheme.typography.titleLarge, color = DungeonGold)
                Text(
                    "开局随机先天魂力 ${(7 + talents.innateBoostLv).coerceAtMost(10)}~10 级，附带本源锯齿魂环",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentMuted
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Selected Soul Detail Preview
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElementTag(selectedSoul.element)
                    Text(
                        text = "${selectedSoul.name}  →  ${selectedSoul.evolvedName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite
                    )
                }
                Text(
                    text = selectedSoul.form.displayName,
                    color = DungeonGold,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(selectedSoul.description, style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "生命:${selectedSoul.baseHp}  魂力:${selectedSoul.baseMp}  攻击:${selectedSoul.baseAtk}  防御:${selectedSoul.baseDef}  速度:${selectedSoul.baseSpd}  暴击:${(selectedSoul.baseCrit * 100).toInt()}%",
                color = DungeonGoldBright,
                fontSize = 11.sp,
                fontFamily = PixelMonoFont,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "形态特性：${selectedSoul.form.perkDesc}",
                color = selectedSoul.element.glowColor,
                fontSize = 11.sp,
                fontFamily = PixelMonoFont
            )
        }

        Spacer(Modifier.height(10.dp))

        // List of all 10 Martial Souls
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
                            borderColor = if (isSelected) soul.element.color else DungeonBorderDim
                        )
                        .clickable { selectedSoulId = soul.id }
                        .padding(12.dp),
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
                                fontSize = 11.sp,
                                fontFamily = PixelMonoFont
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = soul.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParchmentMuted
                        )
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
            text = "确认觉醒【${selectedSoul.name}】· 踏入猎魂森林",
            onClick = { onConfirmSoul(selectedSoul.id) },
            modifier = Modifier.fillMaxWidth(),
            containerColor = DungeonGoldDeep,
            borderColor = DungeonGold,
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

    val entries = listOf(
        Triple("innate", "先天满魂力血脉 (${talents.innateBoostLv}/3)", "开局先天魂力下限 +1 级（消耗3神格点）"),
        Triple("limit", "神体淬炼 (${talents.safeLimitLv}/5)", "魂环安全吸收年限上限永久 +15%（消耗3神格点）"),
        Triple("gear", "锯齿齿轮共鸣 (${talents.gearResonanceLv}/5)", "全体锯齿魂环主动技威力 +8%（消耗3神格点）"),
        Triple("crit", "修罗暴击法则 (${talents.critMasteryLv}/5)", "暴击率 +4%，暴击倍率 +10%（消耗3神格点）"),
        Triple("gold", "七宝琉璃商脉 (${talents.startingGoldLv}/5)", "开局初始金魂币 +120（消耗3神格点）")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DungeonAbyss)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = DungeonGold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("轮回神殿 · 永久神格天赋", style = MaterialTheme.typography.titleLarge, color = DungeonGold)
                Text("当前可用轮回神格点：${talents.divinityPoints}", color = DungeonGoldBright, fontFamily = PixelMonoFont, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(entries) { (key, title, desc) ->
                PixelPanel(borderColor = ElemThunder, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                            Spacer(Modifier.height(4.dp))
                            Text(desc, style = MaterialTheme.typography.bodyMedium, color = ParchmentMuted)
                        }
                        Spacer(Modifier.width(8.dp))
                        PixelButton(
                            text = "强化",
                            onClick = { onUpgrade(key) },
                            enabled = talents.divinityPoints >= 3,
                            testTag = "talent_upgrade_$key"
                        )
                    }
                }
            }
        }
    }
}
