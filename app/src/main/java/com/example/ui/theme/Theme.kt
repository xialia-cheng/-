package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val DouluoDarkColorScheme = darkColorScheme(
    primary = DungeonGold,
    onPrimary = DungeonAbyss,
    primaryContainer = DungeonGoldDeep,
    onPrimaryContainer = DungeonGoldBright,
    secondary = MpAzure,
    onSecondary = DungeonAbyss,
    secondaryContainer = DungeonStoneLight,
    onSecondaryContainer = ParchmentWhite,
    tertiary = ElemPoison,
    onTertiary = ParchmentWhite,
    background = DungeonAbyss,
    onBackground = ParchmentWhite,
    surface = DungeonStoneDark,
    onSurface = ParchmentWhite,
    surfaceVariant = DungeonStoneMid,
    onSurfaceVariant = ParchmentSecondary,
    outline = DungeonBorderDim,
    error = DangerRed,
    onError = ParchmentWhite
)

// Hard 0dp pixel corners to preserve sharp 16-bit retro aesthetic
private val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun DouluoPixelTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DouluoDarkColorScheme,
        typography = Typography,
        shapes = PixelShapes,
        content = content
    )
}
