package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

class UiContrastAuditTest {

    private fun linearizeChannel(channel: Float): Double =
        if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private fun relativeLuminance(color: Color): Double {
        val r = linearizeChannel(color.red)
        val g = linearizeChannel(color.green)
        val b = linearizeChannel(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun `primary and secondary typography achieve WCAG AAA on dark twilight cards`() {
        val coreBgs = listOf(
            "DungeonAbyss" to DungeonAbyss,
            "DungeonStoneDark" to DungeonStoneDark,
            "DungeonStoneMid" to DungeonStoneMid
        )
        val textColors = listOf(
            "ParchmentWhite" to ParchmentWhite,
            "ParchmentSecondary" to ParchmentSecondary,
            "ParchmentMuted" to ParchmentMuted,
            "DungeonGold" to DungeonGold,
            "DungeonGoldBright" to DungeonGoldBright
        )

        for ((fgName, fg) in textColors) {
            for ((bgName, bg) in coreBgs) {
                val cr = contrastRatio(fg, bg)
                assertTrue("Expected AAA >= 7.0 for $fgName on $bgName, got $cr", cr >= 7.0)
            }
            val lightCr = contrastRatio(fg, DungeonStoneLight)
            assertTrue("Expected >= 6.5 for $fgName on DungeonStoneLight, got $lightCr", lightCr >= 6.5)
        }
    }

    @Test
    fun `semantic status and element colors meet WCAG AA across all surface tiers`() {
        val surfaces = listOf(
            "DungeonAbyss" to DungeonAbyss,
            "DungeonStoneDark" to DungeonStoneDark,
            "DungeonStoneMid" to DungeonStoneMid,
            "DungeonStoneLight" to DungeonStoneLight
        )
        val aaColors = listOf(
            "DangerRedBright" to DangerRedBright,
            "HpGreen" to HpGreen,
            "MpAzure" to MpAzure,
            "ExpViolet" to ExpViolet,
            "ShieldAmber" to ShieldAmber,
            "ElemGrass" to ElemGrass,
            "ElemEarth" to ElemEarth,
            "ElemFire" to ElemFire,
            "ElemIce" to ElemIce,
            "ElemThunder" to ElemThunder,
            "ElemWind" to ElemWind,
            "ElemMetal" to ElemMetal,
            "ElemPoison" to ElemPoison,
            "ElemLight" to ElemLight,
            "ElemDark" to ElemDark
        )

        for ((fgName, fg) in aaColors) {
            for ((bgName, bg) in surfaces) {
                val cr = contrastRatio(fg, bg)
                assertTrue("Expected AA >= 4.5 for $fgName on $bgName, got $cr", cr >= 4.5)
            }
        }

        for ((bgName, bg) in listOf("DungeonAbyss" to DungeonAbyss, "DungeonStoneDark" to DungeonStoneDark, "DungeonStoneMid" to DungeonStoneMid)) {
            val cr = contrastRatio(DangerRed, bg)
            assertTrue("Expected AA >= 4.5 for DangerRed on $bgName, got $cr", cr >= 4.5)
        }
    }

    @Test
    fun `spirit ring accents and structural borders meet WCAG contrast requirements`() {
        val ringAccents = listOf(
            "RingWhite" to RingWhite,
            "RingYellow" to RingYellow,
            "RingPurple" to RingPurple,
            "RingBlackEdge" to RingBlackEdge,
            "RingBlackGlow" to RingBlackGlow,
            "RingCrimson" to RingCrimson,
            "RingDivineGold" to RingDivineGold
        )
        for ((fgName, fg) in ringAccents) {
            for ((bgName, bg) in listOf("DungeonAbyss" to DungeonAbyss, "DungeonStoneDark" to DungeonStoneDark)) {
                val cr = contrastRatio(fg, bg)
                assertTrue("Expected >= 4.5 for $fgName on $bgName, got $cr", cr >= 4.5)
            }
            for ((bgName, bg) in listOf("DungeonStoneMid" to DungeonStoneMid, "DungeonStoneLight" to DungeonStoneLight)) {
                val cr = contrastRatio(fg, bg)
                assertTrue("Expected >= 3.0 for $fgName on $bgName, got $cr", cr >= 3.0)
            }
        }

        assertTrue(contrastRatio(DungeonBorderDim, DungeonAbyss) >= 3.0)
        assertTrue(contrastRatio(DungeonBorderDim, DungeonStoneDark) >= 3.0)
    }
}
