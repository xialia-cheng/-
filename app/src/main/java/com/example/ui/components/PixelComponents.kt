package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
 * Draws authentic 16-bit stepped pixel hard border with obsidian outer outline,
 * highlight top/left bevel, and deep shadow bottom/right bevel.
 */
fun Modifier.pixelFrame(
    backgroundColor: Color = DungeonStoneDark,
    borderColor: Color = DungeonBorderDim,
    highlightColor: Color = Color(0x33FFFFFF),
    shadowColor: Color = Color(0x88000000)
): Modifier = this
    .background(backgroundColor)
    .drawBehind {
        val stroke = 2.dp.toPx()
        val inset = stroke
        // Outer dark pixel outline
        drawRect(color = Color(0xFF050408), topLeft = Offset.Zero, size = size)
        // Main border color
        drawRect(
            color = borderColor,
            topLeft = Offset(stroke, stroke),
            size = Size(size.width - stroke * 2, size.height - stroke * 2)
        )
        // Inner background fill
        drawRect(
            color = backgroundColor,
            topLeft = Offset(stroke * 2, stroke * 2),
            size = Size(size.width - stroke * 4, size.height - stroke * 4)
        )
        // Top & left crisp pixel highlight
        drawRect(
            color = highlightColor,
            topLeft = Offset(inset * 2, inset * 2),
            size = Size(size.width - inset * 4, stroke * 0.7f)
        )
        drawRect(
            color = highlightColor,
            topLeft = Offset(inset * 2, inset * 2),
            size = Size(stroke * 0.7f, size.height - inset * 4)
        )
        // Bottom & right crisp pixel shadow
        drawRect(
            color = shadowColor,
            topLeft = Offset(inset * 2, size.height - inset * 2.7f),
            size = Size(size.width - inset * 4, stroke * 0.7f)
        )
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
    testTag: String? = null
) {
    val bg = if (enabled) containerColor else DungeonStoneMid
    val bd = if (enabled) borderColor else DungeonBorderDim
    val fg = if (enabled) contentColor else ParchmentMuted

    val baseMod = modifier
        .defaultMinSize(minHeight = 48.dp)
        .let { if (testTag != null) it.testTag(testTag) else it }
        .pixelFrame(backgroundColor = bg, borderColor = bd)
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)

    Column(
        modifier = baseMod,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = fg.copy(alpha = 0.8f),
                fontSize = 10.sp,
                fontFamily = PixelMonoFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Segmented 16-bit pixel bar for HP / MP / EXP / Shield.
 */
@Composable
fun PixelSegmentedBar(
    current: Int,
    max: Int,
    fillColor: Color,
    modifier: Modifier = Modifier,
    label: String? = null,
    height: Dp = 14.dp,
    segments: Int = 12,
    shieldValue: Int = 0
) {
    val fraction = if (max <= 0) 0f else (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    val shieldFrac = if (max <= 0 || shieldValue <= 0) 0f else (shieldValue.toFloat() / max.toFloat()).coerceIn(0f, 0.5f)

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
                    fontWeight = FontWeight.Bold
                )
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
                .border(1.5.dp, Color(0xFF050408))
                .background(Color(0xFF191626))
                .padding(2.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fillW = size.width * fraction
                if (fillW > 0f) {
                    drawRect(color = fillColor, size = Size(fillW, size.height))
                    // Crisp 16-bit specular top pixel highlight
                    drawRect(
                        color = Color(0x55FFFFFF),
                        topLeft = Offset.Zero,
                        size = Size(fillW, (size.height * 0.28f).coerceAtLeast(2f))
                    )
                }
                if (shieldFrac > 0f) {
                    val sw = size.width * shieldFrac
                    drawRect(
                        color = ShieldAmber,
                        topLeft = Offset((size.width - sw).coerceAtLeast(0f), 0f),
                        size = Size(sw, size.height)
                    )
                }
                // Crisp vertical segment dividers
                val step = size.width / segments
                for (i in 1 until segments) {
                    val x = i * step
                    drawRect(
                        color = Color(0xAA090810),
                        topLeft = Offset(x, 0f),
                        size = Size(1.5.dp.toPx(), size.height)
                    )
                }
            }
        }
    }
}

@Composable
fun ElementTag(
    element: ElementType,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(element.color.copy(alpha = 0.20f))
            .border(1.dp, element.color)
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
    val label = formatYears(years)
    Box(
        modifier = modifier
            .background(tier.primaryColor.copy(alpha = 0.22f))
            .border(1.dp, if (tier == RingTier.TEN_THOUSAND_YEAR) tier.edgeColor else tier.primaryColor)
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
                        .background(DungeonAbyss)
                        .border(1.dp, DungeonBorderDim)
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
