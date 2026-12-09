package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioStyle
import com.example.data.GameData
import com.example.engine.CombatEngine
import com.example.engine.DerivedStats
import com.example.model.ElementType
import com.example.model.PlayerState
import com.example.model.ReincarnationTalents
import com.example.model.RingTier
import com.example.model.SpiritRing
import com.example.ui.theme.*

/**
 * High-contrast Xianxia Twilight Glass-Card frame with crisp gradient border
 * and deepened obsidian inner backdrop for WCAG AA+ readability.
 */
fun Modifier.pixelFrame(
    backgroundColor: Color = DungeonStoneDark,
    borderColor: Color = DungeonBorderDim,
    cornerRadius: Dp = 12.dp
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val topBg = lerp(backgroundColor, Color(0xFF283666), 0.14f)
    val botBg = lerp(backgroundColor, DungeonAbyss, 0.34f)
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            borderColor.copy(alpha = 0.96f),
            borderColor.copy(alpha = 0.56f)
        )
    )
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(topBg, botBg)), shape)
        .border(width = 1.3.dp, brush = borderBrush, shape = shape)
        .drawBehind {
            val r = cornerRadius.toPx()
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.24f),
                        Color.Transparent
                    )
                ),
                start = Offset(r * 0.7f, 1.5.dp.toPx()),
                end = Offset(size.width - r * 0.7f, 1.5.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
}

@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    backgroundColor: Color = DungeonStoneDark,
    borderColor: Color = DungeonBorderDim,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .pixelFrame(backgroundColor = backgroundColor, borderColor = borderColor)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = DungeonGoldDeep,
    borderColor: Color = DungeonGold,
    contentColor: Color = ParchmentWhite,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    compact: Boolean = false,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(10.dp)
    val bgTop = if (enabled) lerp(containerColor, Color.White, 0.08f) else Color(0xFF151C36)
    val bgBot = if (enabled) lerp(containerColor, Color.Black, 0.28f) else Color(0xFF0B1024)
    val bd = if (enabled) borderColor else DungeonBorderDim.copy(alpha = 0.60f)
    val fg = if (enabled) contentColor else ParchmentMuted.copy(alpha = 0.78f)
    val textShadow = Shadow(color = Color(0xE0040712), offset = Offset(1f, 1.5f), blurRadius = 2f)

    val baseMod = modifier
        .defaultMinSize(minHeight = if (compact) 46.dp else 48.dp)
        .let { if (testTag != null) it.testTag(testTag) else it }
        .clip(shape)
        .background(Brush.verticalGradient(listOf(bgTop, bgBot)), shape)
        .border(
            width = 1.3.dp,
            brush = Brush.verticalGradient(listOf(bd, bd.copy(alpha = 0.55f))),
            shape = shape
        )
        .clickable(enabled = enabled, onClick = onClick)
        .padding(
            horizontal = if (compact) 6.dp else 12.dp,
            vertical = if (compact) 7.dp else 10.dp
        )

    Column(
        modifier = baseMod,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                )
            }
            Text(
                text = text,
                color = fg,
                style = if (compact) {
                    TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PixelMonoFont,
                        shadow = textShadow
                    )
                } else {
                    MaterialTheme.typography.labelLarge.merge(TextStyle(shadow = textShadow))
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(if (compact) 1.dp else 2.dp))
            Text(
                text = subtitle,
                color = fg.copy(alpha = 0.90f),
                style = TextStyle(
                    fontSize = if (compact) 9.5.sp else 10.sp,
                    fontFamily = PixelMonoFont,
                    shadow = textShadow
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact circular translucent twilight icon button for Audio / BGM / Save / Home controls.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeBorder: Color = DungeonBorderDim.copy(alpha = 0.7f),
    buttonSize: Dp = 40.dp
) {
    Box(
        modifier = modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(DungeonStoneMid.copy(alpha = 0.88f))
            .border(1.dp, activeBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size((buttonSize.value * 0.48f).dp.coerceIn(16.dp, 21.dp))
        )
    }
}

@Composable
fun AudioControlCluster(
    isMuted: Boolean,
    isBgmEnabled: Boolean,
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit,
    onOpenAudioSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 38.dp
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onOpenAudioSettings != null) {
            GlassIconButton(
                icon = Icons.Default.Tune,
                contentDescription = "音效与配乐设置",
                tint = DungeonGoldBright,
                activeBorder = DungeonGold.copy(alpha = 0.65f),
                onClick = onOpenAudioSettings,
                buttonSize = buttonSize,
                modifier = Modifier.testTag("open_audio_settings_btn")
            )
        }
        GlassIconButton(
            icon = if (isBgmEnabled && !isMuted) Icons.Default.MusicNote else Icons.Default.MusicOff,
            contentDescription = "切换背景古风音乐",
            tint = if (isBgmEnabled && !isMuted) DungeonGoldBright else ParchmentMuted,
            activeBorder = if (isBgmEnabled && !isMuted) DungeonGold.copy(alpha = 0.65f) else DungeonBorderDim,
            onClick = onToggleBgm,
            buttonSize = buttonSize,
            modifier = Modifier.testTag("toggle_bgm_btn")
        )
        GlassIconButton(
            icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = "切换全局静音",
            tint = if (isMuted) ParchmentMuted else DungeonGold,
            activeBorder = if (isMuted) DungeonBorderDim else DungeonGold.copy(alpha = 0.65f),
            onClick = onToggleMute,
            buttonSize = buttonSize,
            modifier = Modifier.testTag("toggle_mute_btn")
        )
    }
}

/**
 * Synchronized Top-Left Protagonist Real-Time Status & Live Spirit Ring Configuration HUD.
 * Shared across Combat Stage, Dungeon Hub, Event, Campfire, Merchant, and Ring Absorb screens
 * so the player's real-time HP/MP/Shield/ATK/Buffs and active Spirit Ring lineup are always visible!
 */
@Composable
fun HeroLiveStatusHud(
    player: PlayerState,
    talents: ReincarnationTalents = ReincarnationTalents(),
    statsOverride: DerivedStats? = null,
    shatteredSlots: Set<Int> = emptySet(),
    shatterBuffTurns: Int = 0,
    compact: Boolean = false,
    showVitals: Boolean = true,
    modifier: Modifier = Modifier
) {
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val stats = statsOverride ?: remember(player, talents, shatterBuffTurns) {
        CombatEngine.computeDerivedStats(player, talents, shatterBuffTurns)
    }
    val soulDisplay = if (player.isEvolved) soul.evolvedName else soul.name
    val cardShape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(Color(0xE80A0F24))
            .border(
                width = 1.dp,
                color = if (shatterBuffTurns > 0) RingCrimson.copy(alpha = 0.92f) else DungeonGold.copy(alpha = 0.65f),
                shape = cardShape
            )
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
    ) {
        // Line 1: Soul Identity + Level + Difficulty Badge (+ ATK & status flag when showVitals = false)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ElementTag(soul.element)
            Text(
                text = soulDisplay,
                color = DungeonGoldBright,
                fontSize = if (compact) 11.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = PixelMonoFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = "Lv.${player.level}",
                color = if (player.isLevelLocked) DangerRedBright else ParchmentWhite,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = PixelMonoFont,
                style = MaterialTheme.typography.labelSmall
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(lerp(DungeonAbyss, player.difficulty.accentColor, 0.24f))
                    .border(1.dp, player.difficulty.accentColor.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = player.difficulty.badge,
                    color = player.difficulty.accentColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PixelMonoFont
                )
            }
            if (!showVitals) {
                Text(
                    text = "攻${formatCombatNumber(stats.atk)}",
                    color = AtkHighlight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = PixelMonoFont,
                    style = TextStyle(shadow = Shadow(color = Color(0xEA03050D), offset = Offset(1f, 1f), blurRadius = 2.5f)),
                    maxLines = 1
                )
                if (shatterBuffTurns > 0) {
                    Text(
                        text = "炸环${shatterBuffTurns}T",
                        color = RingCrimsonGlow,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = PixelMonoFont,
                        maxLines = 1
                    )
                } else if (player.backlashPenaltyPct > 0f) {
                    Text(
                        text = "反噬-${(player.backlashPenaltyPct * 100).toInt()}%",
                        color = DangerRedBright,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PixelMonoFont,
                        maxLines = 1
                    )
                } else if (player.isLevelLocked) {
                    Text(
                        text = "待猎环",
                        color = DungeonGoldBright,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PixelMonoFont,
                        maxLines = 1
                    )
                }
            }
        }

        // Line 2 (only shown on screens without dedicated HP/MP bars below)
        if (showVitals) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val hpText = if (player.shield > 0) {
                    "HP ${formatCombatNumber(player.hp)}/${formatCombatNumber(stats.maxHp)}(+${formatCombatNumber(player.shield)})"
                } else {
                    "HP ${formatCombatNumber(player.hp)}/${formatCombatNumber(stats.maxHp)}"
                }
                Text(
                    text = hpText,
                    color = if (player.hp < stats.maxHp * 0.30f) DangerRedBright else HpGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = PixelMonoFont,
                    style = TextStyle(shadow = Shadow(color = Color(0xEA03050D), offset = Offset(1f, 1f), blurRadius = 2.5f)),
                    maxLines = 1
                )
                Text(
                    text = "魂 ${formatCombatNumber(player.mp)}/${formatCombatNumber(stats.maxMp)}",
                    color = MpAzure,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = PixelMonoFont,
                    style = TextStyle(shadow = Shadow(color = Color(0xEA03050D), offset = Offset(1f, 1f), blurRadius = 2.5f)),
                    maxLines = 1
                )
                Text(
                    text = "攻${formatCombatNumber(stats.atk)} 防${formatCombatNumber(stats.def)} 暴${(stats.critChance * 100).toInt()}%",
                    color = ElemFire,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PixelMonoFont,
                    style = TextStyle(shadow = Shadow(color = Color(0xEA03050D), offset = Offset(1f, 1f), blurRadius = 2.5f)),
                    maxLines = 1
                )
                if (shatterBuffTurns > 0) {
                    Text(
                        text = "炸环${shatterBuffTurns}T",
                        color = RingCrimsonGlow,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = PixelMonoFont
                    )
                } else if (player.backlashPenaltyPct > 0f) {
                    Text(
                        text = "反噬-${(player.backlashPenaltyPct * 100).toInt()}%",
                        color = DangerRedBright,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PixelMonoFont
                    )
                } else if (player.isLevelLocked) {
                    Text(
                        text = "待猎环",
                        color = DungeonGoldBright,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = PixelMonoFont
                    )
                }
            }
        }

        // Live Spirit Ring Configuration Strip (all 9 rings displayed completely in one crisp row!)
        LiveRingConfigStrip(
            rings = player.activeRings,
            shatteredSlots = shatteredSlots,
            compact = compact
        )
    }
}

/**
 * Compact live Spirit Ring configuration badge strip showing every equipped ring's
 * tier color (白/黄/紫/黑/红/金) and live shattered status during combat without right-edge clipping.
 */
@Composable
fun LiveRingConfigStrip(
    rings: List<SpiritRing>,
    shatteredSlots: Set<Int> = emptySet(),
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ultraDense = rings.size >= 10
    val dense = rings.size >= 8
    val pipSize = when {
        ultraDense -> 13.5.dp
        compact && dense -> 15.dp
        compact -> 16.dp
        dense -> 16.dp
        else -> 18.dp
    }
    val gap = when {
        ultraDense -> 2.dp
        dense -> 2.5.dp
        compact -> 3.dp
        else -> 4.dp
    }
    val maxCap = if (rings.size > 9 || rings.any { it.isGodRing || it.tier == RingTier.GOD_RING }) 10 else 9

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap)
    ) {
        Text(
            text = "环阵(${rings.size}/$maxCap)",
            color = ParchmentMuted,
            fontSize = 9.sp,
            fontFamily = PixelMonoFont,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            softWrap = false,
            maxLines = 1
        )
        if (rings.isEmpty()) {
            Text(
                text = "未凝环",
                color = ParchmentMuted,
                fontSize = 9.sp,
                fontFamily = PixelMonoFont
            )
        } else {
            rings.forEach { ring ->
                val isShattered = ring.slotIndex in shatteredSlots
                val tier = ring.tier
                val isGod = tier == RingTier.GOD_RING || ring.isGodRing
                val borderCol = when {
                    isShattered -> Color(0xFF6E3342)
                    isGod -> RingDivineGold
                    tier == RingTier.TEN_THOUSAND_YEAR -> Color(0xFFFFB020)
                    else -> tier.primaryColor
                }
                val fillCol = when {
                    isShattered -> Color(0xFF1F1118)
                    isGod -> Color(0xFF4A2E0A)
                    tier == RingTier.TEN_THOUSAND_YEAR -> Color(0xFF151228)
                    else -> tier.primaryColor.copy(alpha = 0.28f)
                }
                val textCol = when {
                    isShattered -> DangerRed.copy(alpha = 0.7f)
                    isGod -> Color(0xFFFFF4C2)
                    tier == RingTier.TEN_THOUSAND_YEAR -> Color(0xFFFFD67A)
                    else -> tier.glowColor
                }
                Box(
                    modifier = Modifier
                        .size(pipSize)
                        .clip(CircleShape)
                        .background(fillCol)
                        .border(if ((tier.isDoubleGear || isGod) && !isShattered) 1.5.dp else 1.1.dp, borderCol, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isShattered) "×" else tier.shortName,
                        color = textCol,
                        fontSize = if (ultraDense) 7.5.sp else if (dense) 8.sp else 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = PixelMonoFont,
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Smooth animated luminous RPG progress bar for HP / MP / EXP / Shield.
 */
@Composable
fun PixelSegmentedBar(
    current: Int,
    max: Int,
    fillColor: Color,
    modifier: Modifier = Modifier,
    label: String? = null,
    height: Dp = 12.dp,
    segments: Int = 10,
    shieldValue: Int = 0
) {
    val targetFrac = if (max <= 0) 0f else (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    val animatedFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "barFill"
    )
    val shieldFrac = if (max <= 0 || shieldValue <= 0) 0f else (shieldValue.toFloat() / max.toFloat()).coerceIn(0f, 0.5f)
    val barShape = RoundedCornerShape(6.dp)
    val highlightFill = lerp(fillColor, Color.White, 0.35f)

    val isLowVital = max > 0 && targetFrac < 0.25f && (fillColor == HpGreen || fillColor == HpCrimson)

    Column(modifier = modifier) {
        if (label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = ParchmentSecondary,
                    fontSize = 10.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.width(4.dp))
                val fmt = { v: Int -> if (max >= 10_000 || v >= 10_000) formatCompactCombatNumber(v) else formatCombatNumber(v) }
                val labelText = if (shieldValue > 0) {
                    "${fmt(current)}/${fmt(max)} (+${fmt(shieldValue)})"
                } else {
                    "${fmt(current)}/${fmt(max)}"
                }
                Text(
                    text = labelText,
                    color = if (isLowVital) DangerRedBright else ParchmentWhite,
                    fontSize = 11.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .wrapContentWidth(Alignment.End),
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color(0xF003050D),
                            offset = Offset(1.2f, 1.4f),
                            blurRadius = 3f
                        )
                    )
                )
            }
            Spacer(Modifier.height(3.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(barShape)
                .background(Color(0xFF070B19))
                .border(
                    width = if (isLowVital) 1.3.dp else 1.dp,
                    color = if (isLowVital) DangerRedBright.copy(alpha = 0.88f) else DungeonBorderDim.copy(alpha = 0.72f),
                    shape = barShape
                )
                .padding(1.5.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val fillW = size.width * animatedFrac
                if (fillW > 1f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(fillColor, highlightFill)),
                        size = Size(fillW, size.height),
                        cornerRadius = r
                    )
                    // Glossy top light strip
                    drawRoundRect(
                        color = Color(0x45FFFFFF),
                        topLeft = Offset.Zero,
                        size = Size(fillW, (size.height * 0.36f).coerceAtLeast(2f)),
                        cornerRadius = r
                    )
                }
                if (shieldFrac > 0f) {
                    val sw = size.width * shieldFrac
                    drawRoundRect(
                        color = ShieldAmber,
                        topLeft = Offset((size.width - sw).coerceAtLeast(0f), 0f),
                        size = Size(sw, size.height),
                        cornerRadius = r
                    )
                }
                // Delicate tick markers
                val step = size.width / segments
                for (i in 1 until segments) {
                    val x = i * step
                    drawLine(
                        color = Color(0x40050814),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
        }
    }
}

/**
 * Clean stat metric pill tile for character attribute grids.
 */
@Composable
fun StatMetricChip(
    label: String,
    value: String,
    valueColor: Color = DungeonGoldBright,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0C1228))
            .border(1.dp, DungeonBorderDim.copy(alpha = 0.65f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = ParchmentSecondary,
            fontSize = 10.sp,
            fontFamily = PixelMonoFont,
            softWrap = false
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = PixelMonoFont,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun ElementTag(
    element: ElementType,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(lerp(DungeonAbyss, element.color, 0.22f))
            .border(1.dp, element.color.copy(alpha = 0.88f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = element.shortLabel,
            color = element.glowColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = PixelMonoFont
        )
    }
}

@Composable
fun RingTierTag(
    tier: RingTier,
    years: Int,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    val label = formatYears(years)
    val borderCol = if (tier == RingTier.TEN_THOUSAND_YEAR) tier.edgeColor else tier.primaryColor
    val bgCol = if (tier == RingTier.TEN_THOUSAND_YEAR) Color(0xFF100D22) else lerp(DungeonAbyss, tier.primaryColor, 0.20f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgCol)
            .border(1.dp, borderCol.copy(alpha = 0.90f), shape)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = "${tier.shortName}·$label",
            color = tier.glowColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = PixelMonoFont
        )
    }
}

fun formatYears(years: Int): String =
    com.example.engine.CraftsmanAndGearEngine.formatYearsChinese(years)

@Composable
fun SaveCodeDialog(
    exportCode: String,
    onDismiss: () -> Unit,
    onImportCode: (String) -> Boolean
) {
    val clipboard = LocalClipboardManager.current
    var inputCode by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DungeonStoneDark,
        titleContentColor = DungeonGold,
        textContentColor = ParchmentWhite,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "本地存档码 (JSON)",
                style = MaterialTheme.typography.titleLarge,
                color = DungeonGold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "纯单机本地自动保存。可复制下方存档码备份，或粘贴存档码恢复进度：",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentSecondary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(DungeonAbyss)
                        .border(1.dp, DungeonBorderDim, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Text(
                        text = exportCode.take(96) + if (exportCode.length > 96) "..." else "",
                        fontSize = 10.sp,
                        fontFamily = PixelMonoFont,
                        color = DungeonGoldBright,
                        maxLines = 3
                    )
                }
                PixelButton(
                    text = "复制当前存档码",
                    onClick = {
                        clipboard.setText(AnnotatedString(exportCode))
                        feedback = "已复制完整存档码到剪贴板！"
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "copy_save_code_btn"
                )
                OutlinedTextField(
                    value = inputCode,
                    onValueChange = { inputCode = it },
                    label = { Text("粘贴存档码导入", color = ParchmentMuted) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_save_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DungeonGold,
                        unfocusedBorderColor = DungeonBorderDim,
                        focusedTextColor = ParchmentWhite,
                        unfocusedTextColor = ParchmentWhite
                    )
                )
                if (feedback != null) {
                    Text(
                        text = feedback!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (feedback!!.contains("失败")) DangerRed else HpGreen
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val ok = onImportCode(inputCode)
                    feedback = if (ok) "导入成功！进度已同步。" else "导入失败：存档码格式无效。"
                    if (ok) onDismiss()
                },
                modifier = Modifier.testTag("confirm_import_btn")
            ) {
                Text("导入存档", color = DungeonGold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = ParchmentMuted)
            }
        }
    )
}

@Composable
fun AudioSettingsDialog(
    isMuted: Boolean,
    isBgmEnabled: Boolean,
    bgmVolume: Float,
    sfxVolume: Float,
    audioStyle: AudioStyle,
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit,
    onBgmVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onAudioStyleChange: (AudioStyle) -> Unit,
    onTestCue: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DungeonStoneMid,
        titleContentColor = DungeonGoldBright,
        textContentColor = ParchmentWhite,
        title = {
            Text("声律玉匣 · 音效与配乐设置", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "背景音乐：${(bgmVolume * 100).toInt()}%",
                        fontFamily = PixelMonoFont,
                        fontSize = 12.sp,
                        color = if (isBgmEnabled && !isMuted) DungeonGoldBright else ParchmentMuted
                    )
                    TextButton(onClick = onToggleBgm, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(if (isBgmEnabled) "已开启" else "已关闭", color = if (isBgmEnabled) HpGreen else DangerRed, fontSize = 11.sp, fontFamily = PixelMonoFont)
                    }
                }
                Slider(
                    value = bgmVolume,
                    onValueChange = onBgmVolumeChange,
                    enabled = !isMuted && isBgmEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = DungeonGoldBright,
                        activeTrackColor = DungeonGold,
                        inactiveTrackColor = DungeonStoneDark
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "战斗与交互音效：${(sfxVolume * 100).toInt()}%",
                        fontFamily = PixelMonoFont,
                        fontSize = 12.sp,
                        color = if (!isMuted) DungeonGoldBright else ParchmentMuted
                    )
                    TextButton(onClick = onToggleMute, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(if (isMuted) "全局静音" else "声音开启", color = if (isMuted) DangerRed else HpGreen, fontSize = 11.sp, fontFamily = PixelMonoFont)
                    }
                }
                Slider(
                    value = sfxVolume,
                    onValueChange = onSfxVolumeChange,
                    enabled = !isMuted,
                    colors = SliderDefaults.colors(
                        thumbColor = DungeonGoldBright,
                        activeTrackColor = HpGreen,
                        inactiveTrackColor = DungeonStoneDark
                    )
                )

                Text("音色引擎风格（三档可切换）：", fontFamily = PixelMonoFont, fontSize = 11.sp, color = ParchmentMuted)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AudioStyle.entries.forEach { style ->
                        val selected = style == audioStyle
                        PixelButton(
                            text = style.displayName,
                            onClick = { onAudioStyleChange(style) },
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = if (selected) DungeonGoldDeep else DungeonStoneDark,
                            borderColor = if (selected) DungeonGoldBright else DungeonBorderDim,
                            testTag = "audio_style_${style.name}"
                        )
                    }
                }

                Text("现场试音（验证外放/蓝牙响度）：", fontFamily = PixelMonoFont, fontSize = 11.sp, color = ParchmentMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelButton(
                        text = "普攻",
                        onClick = { onTestCue("ATTACK") },
                        compact = true,
                        modifier = Modifier.weight(1f),
                        containerColor = DungeonStoneDark,
                        borderColor = DungeonGold
                    )
                    PixelButton(
                        text = "炸环",
                        onClick = { onTestCue("SHATTER") },
                        compact = true,
                        modifier = Modifier.weight(1f),
                        containerColor = Color(0xFF5A1628),
                        borderColor = RingCrimson
                    )
                    PixelButton(
                        text = "神环",
                        onClick = { onTestCue("MILLION") },
                        compact = true,
                        modifier = Modifier.weight(1f),
                        containerColor = DungeonStoneDark,
                        borderColor = DungeonGoldBright
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(DungeonAbyss)
                        .border(1.dp, DungeonBorderDim.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = com.example.audio.ChiptuneAudioEngine.AUDIO_CREDITS_TEXT,
                        color = ParchmentMuted,
                        fontSize = 9.5.sp,
                        fontFamily = PixelMonoFont
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成", color = DungeonGoldBright)
            }
        }
    )
}

@Composable
fun AppUpdateDialog(
    updateState: com.example.update.AppUpdateUiState,
    onCheckAgain: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val release = updateState.releaseInfo
    AlertDialog(
        onDismissRequest = {
            if (updateState.status != com.example.update.UpdateStatus.DOWNLOADING) onDismiss()
        },
        containerColor = DungeonStoneMid,
        titleContentColor = DungeonGoldBright,
        textContentColor = ParchmentWhite,
        title = {
            Text(
                text = when (updateState.status) {
                    com.example.update.UpdateStatus.UPDATE_AVAILABLE,
                    com.example.update.UpdateStatus.DOWNLOADING,
                    com.example.update.UpdateStatus.READY_TO_INSTALL ->
                        "发现新版本 ${release?.tagName ?: ""}"
                    com.example.update.UpdateStatus.UP_TO_DATE -> "已是最新版本"
                    com.example.update.UpdateStatus.CHECKING -> "正在检测更新"
                    else -> "软件更新"
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "当前版本：v${updateState.currentVersion}" +
                        if (release != null) "   →   最新：${release.tagName}" else "",
                    fontFamily = PixelMonoFont,
                    fontSize = 11.sp,
                    color = DungeonGoldBright
                )
                if (!updateState.message.isNullOrBlank()) {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (updateState.status == com.example.update.UpdateStatus.ERROR) DangerRed else ParchmentWhite
                    )
                }
                if (release != null && updateState.status != com.example.update.UpdateStatus.UP_TO_DATE) {
                    val sizeMb = if (release.apkSizeBytes > 0L) {
                        String.format(java.util.Locale.US, "%.1f MB", release.apkSizeBytes / (1024f * 1024f))
                    } else ""
                    if (sizeMb.isNotBlank()) {
                        Text("安装包大小：$sizeMb（固定签名，保留存档直接覆盖）", fontSize = 10.sp, fontFamily = PixelMonoFont, color = HpGreen)
                    }
                    Text(
                        text = release.releaseNotes.take(280),
                        fontSize = 11.sp,
                        fontFamily = PixelMonoFont,
                        color = ParchmentMuted
                    )
                }
                if (updateState.status == com.example.update.UpdateStatus.DOWNLOADING) {
                    val pctInt = (updateState.downloadProgress * 100).toInt().coerceIn(0, 100)
                    val doneMb = String.format(java.util.Locale.US, "%.1f", updateState.downloadedBytes / (1024f * 1024f))
                    val totalMb = String.format(java.util.Locale.US, "%.1f", updateState.totalBytes.coerceAtLeast(1L) / (1024f * 1024f))
                    PixelSegmentedBar(
                        current = pctInt,
                        max = 100,
                        fillColor = HpGreen,
                        label = "线路 ${updateState.activeMirrorLabel} · $pctInt% ($doneMb / $totalMb MB)",
                        height = 12.dp
                    )
                }
            }
        },
        confirmButton = {
            when (updateState.status) {
                com.example.update.UpdateStatus.UPDATE_AVAILABLE -> {
                    TextButton(onClick = onStartDownload) {
                        Text("国内镜像下载并安装", color = HpGreen, fontWeight = FontWeight.Bold)
                    }
                }
                com.example.update.UpdateStatus.READY_TO_INSTALL -> {
                    TextButton(onClick = onInstallNow) {
                        Text("立即安装", color = HpGreen, fontWeight = FontWeight.Bold)
                    }
                }
                com.example.update.UpdateStatus.ERROR -> {
                    TextButton(onClick = if (release != null) onStartDownload else onCheckAgain) {
                        Text("重试", color = DungeonGoldBright, fontWeight = FontWeight.Bold)
                    }
                }
                com.example.update.UpdateStatus.UP_TO_DATE -> {
                    TextButton(onClick = onDismiss) {
                        Text("知道了", color = DungeonGoldBright)
                    }
                }
                else -> {}
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (release != null && (updateState.status == com.example.update.UpdateStatus.UPDATE_AVAILABLE ||
                        updateState.status == com.example.update.UpdateStatus.ERROR)
                ) {
                    TextButton(onClick = onOpenBrowser) {
                        Text("浏览器下载", color = MpAzure)
                    }
                }
                if (updateState.status != com.example.update.UpdateStatus.DOWNLOADING) {
                    TextButton(onClick = onDismiss) {
                        Text("稍后", color = ParchmentMuted)
                    }
                }
            }
        }
    )
}

fun formatCombatNumber(value: Int): String =
    String.format(java.util.Locale.US, "%,d", value)

fun formatCompactCombatNumber(value: Int): String = when {
    value >= 100_000_000 -> String.format(java.util.Locale.US, "%.1f亿", value / 100_000_000.0)
    value >= 10_000 -> String.format(java.util.Locale.US, "%.1f万", value / 10_000.0)
    else -> value.toString()
}

