package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ElementType
import com.example.model.RingTier
import com.example.ui.theme.*

/**
 * Refined Xianxia Twilight Glass-Card frame with smooth rounded corners,
 * subtle vertical luminous depth gradient, top specular sheen, and crisp gradient border.
 */
fun Modifier.pixelFrame(
    backgroundColor: Color = DungeonStoneDark,
    borderColor: Color = DungeonBorderDim,
    cornerRadius: Dp = 12.dp
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val topBg = lerp(backgroundColor, Color(0xFF394B87), 0.14f)
    val botBg = lerp(backgroundColor, Color(0xFF0A0E1F), 0.22f)
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            borderColor.copy(alpha = 0.92f),
            borderColor.copy(alpha = 0.42f)
        )
    )
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(topBg, botBg)), shape)
        .border(width = 1.2.dp, brush = borderBrush, shape = shape)
        .drawBehind {
            val r = cornerRadius.toPx()
            // Subtle top glass edge highlight
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.22f),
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
    testTag: String? = null
) {
    val shape = RoundedCornerShape(10.dp)
    val bgTop = if (enabled) lerp(containerColor, Color.White, 0.14f) else DungeonStoneMid.copy(alpha = 0.65f)
    val bgBot = if (enabled) lerp(containerColor, Color.Black, 0.20f) else DungeonStoneDark.copy(alpha = 0.65f)
    val bd = if (enabled) borderColor else DungeonBorderDim.copy(alpha = 0.55f)
    val fg = if (enabled) contentColor else ParchmentMuted.copy(alpha = 0.7f)

    val baseMod = modifier
        .defaultMinSize(minHeight = 48.dp)
        .let { if (testTag != null) it.testTag(testTag) else it }
        .clip(shape)
        .background(Brush.verticalGradient(listOf(bgTop, bgBot)), shape)
        .border(
            width = 1.2.dp,
            brush = Brush.verticalGradient(listOf(bd, bd.copy(alpha = 0.45f))),
            shape = shape
        )
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)

    Column(
        modifier = baseMod,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                color = fg,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = fg.copy(alpha = 0.82f),
                fontSize = 10.sp,
                fontFamily = PixelMonoFont,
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
    activeBorder: Color = DungeonBorderDim.copy(alpha = 0.7f)
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(DungeonStoneMid.copy(alpha = 0.85f))
            .border(1.dp, activeBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun AudioControlCluster(
    isMuted: Boolean,
    isBgmEnabled: Boolean,
    onToggleMute: () -> Unit,
    onToggleBgm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(
            icon = if (isBgmEnabled && !isMuted) Icons.Default.MusicNote else Icons.Default.MusicOff,
            contentDescription = "切换背景古风音乐",
            tint = if (isBgmEnabled && !isMuted) DungeonGoldBright else ParchmentMuted,
            activeBorder = if (isBgmEnabled && !isMuted) DungeonGold.copy(alpha = 0.65f) else DungeonBorderDim,
            onClick = onToggleBgm,
            modifier = Modifier.testTag("toggle_bgm_btn")
        )
        GlassIconButton(
            icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = "切换全局静音",
            tint = if (isMuted) ParchmentMuted else DungeonGold,
            activeBorder = if (isMuted) DungeonBorderDim else DungeonGold.copy(alpha = 0.65f),
            onClick = onToggleMute,
            modifier = Modifier.testTag("toggle_mute_btn")
        )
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

    Column(modifier = modifier) {
        if (label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = ParchmentMuted,
                    fontSize = 10.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (shieldValue > 0) "$current/$max (+$shieldValue)" else "$current/$max",
                    color = ParchmentWhite,
                    fontSize = 10.sp,
                    fontFamily = PixelMonoFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(3.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(barShape)
                .background(Color(0xFF0B1022))
                .border(1.dp, DungeonBorderDim.copy(alpha = 0.65f), barShape)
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
                        color = Color(0x38090D1C),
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
            .background(Color(0xFF10162D))
            .border(1.dp, DungeonBorderDim.copy(alpha = 0.55f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = ParchmentMuted,
            fontSize = 10.sp,
            fontFamily = PixelMonoFont
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = PixelMonoFont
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
            .background(element.color.copy(alpha = 0.22f))
            .border(1.dp, element.color.copy(alpha = 0.85f), shape)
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
    val bgCol = if (tier == RingTier.TEN_THOUSAND_YEAR) Color(0xFF131024) else tier.primaryColor.copy(alpha = 0.20f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgCol)
            .border(1.dp, borderCol.copy(alpha = 0.88f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "${tier.shortName} · $label",
            color = tier.glowColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = PixelMonoFont
        )
    }
}

fun formatYears(years: Int): String = when {
    years >= 1_000_000 -> "${years / 10_000}万年"
    years >= 10_000 -> String.format("%.1f万年", years / 10_000f)
    else -> "${years}年"
}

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
                    color = ParchmentMuted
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
