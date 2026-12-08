package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Celestial Twilight Indigo & Champagne Gold Douluo RPG Palette (WCAG AA/AAA Contrast Calibrated)
// Deep twilight backdrop + 3-tier surface separation + luminous contrast for all 6 ring tiers!
val DungeonAbyss = Color(0xFF080C1A)
val DungeonStoneDark = Color(0xFF131B36)
val DungeonStoneMid = Color(0xFF1C274B)
val DungeonStoneLight = Color(0xFF263566)
val DungeonBorderDim = Color(0xFF566AA8)
val DungeonGold = Color(0xFFF5CE70)
val DungeonGoldBright = Color(0xFFFFECA8)
val DungeonGoldDeep = Color(0xFF6E4B14)
val ParchmentWhite = Color(0xFFF8FAFF)
val ParchmentSecondary = Color(0xFFCBD6F0)
val ParchmentMuted = Color(0xFFB8C5E4)

// Shared Twilight Atmospheric Screen Backdrop
val TwilightScreenBrush = Brush.verticalGradient(
    colors = listOf(Color(0xFF0A0F21), Color(0xFF121A36), Color(0xFF090D1D))
)

// Health / Spirit Power / Shield / Danger
val HpCrimson = Color(0xFFF05168)
val HpGreen = Color(0xFF4CE68A)
val MpAzure = Color(0xFF56C4FF)
val ExpViolet = Color(0xFFCC91FF)
val ShieldAmber = Color(0xFFFFB85C)
val AtkHighlight = Color(0xFFFFC069)
val DangerRed = Color(0xFFFF5C77)
val DangerRedBright = Color(0xFFFF94A8)

// 6 Spirit Ring Tier Colors (Primary & Highlight Core)
val RingWhite = Color(0xFFE8F0FF)
val RingWhiteGlow = Color(0xFFFFFFFF)

val RingYellow = Color(0xFFF7E967)
val RingYellowGlow = Color(0xFFFFFBCC)

val RingPurple = Color(0xFFE066FF)
val RingPurpleGlow = Color(0xFFFFCCFF)

val RingBlack = Color(0xFF151126)
val RingBlackEdge = Color(0xFFA896EA)
val RingBlackGlow = Color(0xFFE0D4FF)

val RingCrimson = Color(0xFFFF4260)
val RingCrimsonGlow = Color(0xFFFFB3C1)

val RingDivineGold = Color(0xFFFF9E1B)
val RingDivineGlow = Color(0xFFFFEAA8)

// 10 Element Colors (Lifted for crisp dark-surface contrast)
val ElemGrass = Color(0xFF5CE884)
val ElemEarth = Color(0xFFEBB05C)
val ElemFire = Color(0xFFFF7A4D)
val ElemIce = Color(0xFF6BE8FF)
val ElemThunder = Color(0xFFB59CFF)
val ElemWind = Color(0xFF5AF0D6)
val ElemMetal = Color(0xFFFFD866)
val ElemPoison = Color(0xFFC68BFF)
val ElemLight = Color(0xFFFFF3A8)
val ElemDark = Color(0xFFC291FF)
