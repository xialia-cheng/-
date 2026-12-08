package com.example.ui.vfx

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import com.example.model.ElementType
import com.example.model.RingTier
import com.example.model.SpiritRing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class RingPass {
    FULL,
    BACK_HALF,
    FRONT_HALF
}

/**
 * High-Craft Douluo Serrated Gear Spirit Ring Renderer (v9.0):
 * - Genuine tier-proportional diameter (`visualScale`: 0.80x White -> 1.34x Million Gold)
 *   and band thickness (`bandWidthMult`: 0.72x -> 1.62x)
 * - 5-layer volumetric 3D materiality: outer halo -> beveled dark rim -> metallic body band
 *   with engraved micro-grooves -> zero-allocation rotating specular arcs -> elemental cardinal pips
 * - Tier craftsmanship escalation: Obsidian Black steel-violet edge; 100k Red dual counter-rotating
 *   gears; 1M Gold triple-layer divine filigree & crown glints
 * - Spatial depth pass contrast (BACK_HALF soft 0.60 alpha behind character vs FRONT_HALF vivid)
 * - Zero per-frame Path allocations via scratch Paths
 */
object SerratedGearRenderer {

    private val scratchOuterPath = Path()
    private val scratchInnerPath = Path()
    private val scratchTertiaryPath = Path()

    fun buildSerratedGearPathInto(
        path: Path,
        center: Offset,
        outerRadiusX: Float,
        outerRadiusY: Float,
        toothDepthRatio: Float,
        toothCount: Int,
        rotationRad: Float,
        sawtoothSkew: Float = 0.25f
    ) {
        path.reset()
        val innerFactor = 1f - toothDepthRatio
        val step = (2.0 * PI) / toothCount

        for (i in 0 until toothCount) {
            val baseAngle = rotationRad + i * step
            val a0 = baseAngle
            val a1 = baseAngle + step * (0.20 + sawtoothSkew * 0.22)
            val a2 = baseAngle + step * (0.52 + sawtoothSkew * 0.25)
            val a3 = baseAngle + step * 0.72

            val p0x = center.x + (cos(a0) * outerRadiusX * innerFactor).toFloat()
            val p0y = center.y + (sin(a0) * outerRadiusY * innerFactor).toFloat()

            val p1x = center.x + (cos(a1) * outerRadiusX * 0.99f).toFloat()
            val p1y = center.y + (sin(a1) * outerRadiusY * 0.99f).toFloat()

            val p2x = center.x + (cos(a2) * outerRadiusX * 1.055f).toFloat()
            val p2y = center.y + (sin(a2) * outerRadiusY * 1.055f).toFloat()

            val p3x = center.x + (cos(a3) * outerRadiusX * innerFactor).toFloat()
            val p3y = center.y + (sin(a3) * outerRadiusY * innerFactor).toFloat()

            if (i == 0) path.moveTo(p0x, p0y) else path.lineTo(p0x, p0y)
            path.lineTo(p1x, p1y)
            path.lineTo(p2x, p2y)
            path.lineTo(p3x, p3y)
        }
        path.close()
    }

    fun buildSerratedGearPath(
        center: Offset,
        outerRadiusX: Float,
        outerRadiusY: Float,
        toothDepthRatio: Float,
        toothCount: Int,
        rotationRad: Float,
        sawtoothSkew: Float = 0.25f
    ): Path {
        val path = Path()
        buildSerratedGearPathInto(
            path = path,
            center = center,
            outerRadiusX = outerRadiusX,
            outerRadiusY = outerRadiusY,
            toothDepthRatio = toothDepthRatio,
            toothCount = toothCount,
            rotationRad = rotationRad,
            sawtoothSkew = sawtoothSkew
        )
        return path
    }

    fun DrawScope.drawSerratedSpiritRing(
        center: Offset,
        radiusX: Float,
        radiusY: Float,
        tier: RingTier,
        element: ElementType,
        timeSec: Float,
        ringIndex: Int,
        isCastFlaring: Boolean = false,
        castBoost: Float = 0f,
        alphaScale: Float = 1f,
        isDetailed: Boolean = true,
        pass: RingPass = RingPass.FULL
    ) {
        when (pass) {
            RingPass.FULL -> drawCleanRing(
                center = center,
                radiusX = radiusX,
                radiusY = radiusY,
                tier = tier,
                element = element,
                timeSec = timeSec,
                ringIndex = ringIndex,
                isCastFlaring = isCastFlaring,
                castBoost = castBoost,
                alphaScale = alphaScale,
                isDetailed = isDetailed,
                isBackHalf = false
            )
            RingPass.BACK_HALF -> clipRect(0f, 0f, size.width, center.y) {
                drawCleanRing(
                    center = center,
                    radiusX = radiusX,
                    radiusY = radiusY,
                    tier = tier,
                    element = element,
                    timeSec = timeSec,
                    ringIndex = ringIndex,
                    isCastFlaring = isCastFlaring,
                    castBoost = castBoost,
                    alphaScale = alphaScale * 0.60f,
                    isDetailed = isDetailed,
                    isBackHalf = true
                )
            }
            RingPass.FRONT_HALF -> clipRect(0f, center.y, size.width, size.height) {
                drawCleanRing(
                    center = center,
                    radiusX = radiusX,
                    radiusY = radiusY,
                    tier = tier,
                    element = element,
                    timeSec = timeSec,
                    ringIndex = ringIndex,
                    isCastFlaring = isCastFlaring,
                    castBoost = castBoost,
                    alphaScale = alphaScale,
                    isDetailed = isDetailed,
                    isBackHalf = false
                )
            }
        }
    }

    private fun DrawScope.drawCleanRing(
        center: Offset,
        radiusX: Float,
        radiusY: Float,
        tier: RingTier,
        element: ElementType,
        timeSec: Float,
        ringIndex: Int,
        isCastFlaring: Boolean,
        castBoost: Float,
        alphaScale: Float,
        isDetailed: Boolean,
        isBackHalf: Boolean
    ) {
        val isBlackRing = (tier == RingTier.TEN_THOUSAND_YEAR)
        val isRedRing = (tier == RingTier.HUNDRED_THOUSAND_YEAR)
        val isGoldRing = (tier == RingTier.MILLION_YEAR)

        val dir = if (ringIndex % 2 == 0) 1f else -1f
        val spinMult = if (isCastFlaring) (1f + castBoost * 3.0f) else 1f
        val speedFactor = (tier.baseSpinSpeed / 40f).coerceIn(0.6f, 2.3f)
        val rotDeg = (timeSec * 22f * speedFactor * spinMult * dir) + ringIndex * 43f
        val rotRad = Math.toRadians(rotDeg.toDouble()).toFloat()

        val scale = if (isCastFlaring) (1f + castBoost * 0.08f) else 1f
        val rx = radiusX * scale
        val ry = radiusY * scale
        val aspect = (ry / rx).coerceIn(0.22f, 1f)

        val neonCol = when (tier) {
            RingTier.TEN_YEAR -> Color(0xFFDDE8FF)
            RingTier.HUNDRED_YEAR -> Color(0xFFFFD84D)
            RingTier.THOUSAND_YEAR -> Color(0xFFE066FF)
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFF141024)
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFFFF3855)
            RingTier.MILLION_YEAR -> Color(0xFFFFCC33)
        }
        val bevelCol = when (tier) {
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFF8B6EC9) // Obsidian silver-violet specular bevel
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFF7A041B)
            RingTier.MILLION_YEAR -> Color(0xFFA65200)
            else -> tier.edgeColor
        }
        val coreCol = when (tier) {
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFFCBB8FF)
            RingTier.THOUSAND_YEAR -> Color(0xFFFFD9FF)
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFFFFD6DF)
            RingTier.MILLION_YEAR -> Color(0xFFFFFCE0)
            else -> Color(0xFFFFFFFF)
        }

        val depthBright = if (isBackHalf) 0.78f else 1.0f
        val baseWireW = (rx * 0.022f).coerceIn(1.2f * density, 2.9f * density)
        val bandW = (baseWireW * tier.bandWidthMult).coerceIn(1.0f * density, 5.2f * density)
        val blend = if (isBlackRing) BlendMode.SrcOver else BlendMode.Plus

        val ringRectTopLeft = Offset(center.x - rx, center.y - ry)
        val ringRectSize = Size(rx * 2f, ry * 2f)

        // =====================================================================
        // LAYER 1 & 2: OUTER LUMINOUS BLOOM + DARK METALLIC BEVEL CONTOUR
        // =====================================================================
        if (isBlackRing) {
            // Subtle amethyst edge halo so dark obsidian rings pop against twilight backdrops
            drawOval(
                color = Color(0xFF563B8C).copy(alpha = 0.42f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 4.0f)
            )
            // Deep obsidian core band
            drawOval(
                color = Color(0xFF0A0714).copy(alpha = 0.96f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 2.2f)
            )
            // Razor metallic silver-violet highlight bezel
            drawOval(
                color = bevelCol.copy(alpha = 0.85f * alphaScale * depthBright),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 0.75f)
            )
        } else {
            // Soft outer aura strictly hugging the ring
            drawOval(
                color = neonCol.copy(alpha = (0.28f + castBoost * 0.25f) * alphaScale * depthBright),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 4.4f),
                blendMode = BlendMode.Plus
            )
            // Beveled dark contour edge for volumetric 3D relief
            drawOval(
                color = bevelCol.copy(alpha = 0.72f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 2.45f)
            )
            // Mid vivid body band scaled by tier.bandWidthMult
            drawOval(
                color = neonCol.copy(alpha = (0.76f + castBoost * 0.22f) * alphaScale * depthBright),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 1.65f),
                blendMode = BlendMode.Plus
            )
        }

        // =====================================================================
        // LAYER 3: ENGRAVED MICRO-GROOVES & SHARP INNER SPECULAR FILAMENT
        // =====================================================================
        if (isDetailed && rx > 18f * density) {
            val innerGrooveRx = rx * 0.965f
            val innerGrooveRy = ry * 0.965f
            drawOval(
                color = (if (isBlackRing) Color(0xFF281F44) else bevelCol).copy(alpha = 0.55f * alphaScale),
                topLeft = Offset(center.x - innerGrooveRx, center.y - innerGrooveRy),
                size = Size(innerGrooveRx * 2f, innerGrooveRy * 2f),
                style = Stroke(width = (bandW * 0.35f).coerceAtLeast(0.8f))
            )
        }
        drawOval(
            color = coreCol.copy(alpha = (if (isBlackRing) 0.52f else 0.94f) * alphaScale * depthBright),
            topLeft = ringRectTopLeft,
            size = ringRectSize,
            style = Stroke(width = (bandW * 0.52f).coerceAtLeast(0.9f)),
            blendMode = blend
        )

        // =====================================================================
        // LAYER 4: ZERO-ALLOCATION ROTATING SPECULAR ARCS (3D METALLIC SHEEN)
        // =====================================================================
        if (!isBackHalf || isDetailed) {
            val arcAlpha = (if (isBlackRing) 0.58f else 0.78f) * alphaScale * depthBright
            drawArc(
                color = coreCol.copy(alpha = arcAlpha),
                startAngle = rotDeg % 360f,
                sweepAngle = 44f,
                useCenter = false,
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 0.92f, cap = StrokeCap.Round),
                blendMode = blend
            )
            drawArc(
                color = coreCol.copy(alpha = arcAlpha * 0.8f),
                startAngle = (rotDeg + 180f) % 360f,
                sweepAngle = 44f,
                useCenter = false,
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 0.92f, cap = StrokeCap.Round),
                blendMode = blend
            )
        }

        // =====================================================================
        // LAYER 5: SERRATED SAWTOOTH GEARS (SINGLE / DUAL / TRIPLE CRAFTSMANSHIP)
        // =====================================================================
        val toothCount = tier.toothCount
        buildSerratedGearPathInto(
            path = scratchOuterPath,
            center = center,
            outerRadiusX = rx * 1.038f,
            outerRadiusY = ry * 1.038f,
            toothDepthRatio = if (isBlackRing) 0.10f else 0.088f,
            toothCount = toothCount,
            rotationRad = rotRad,
            sawtoothSkew = 0.30f * dir
        )
        if (isBlackRing) {
            drawPath(
                path = scratchOuterPath,
                color = Color(0xFF0A0714).copy(alpha = 0.94f * alphaScale),
                style = Stroke(width = bandW * 1.15f, join = StrokeJoin.Miter)
            )
            drawPath(
                path = scratchOuterPath,
                color = bevelCol.copy(alpha = 0.72f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.42f).coerceAtLeast(0.8f), join = StrokeJoin.Miter)
            )
        } else {
            drawPath(
                path = scratchOuterPath,
                color = neonCol.copy(alpha = (0.48f + castBoost * 0.22f) * alphaScale * depthBright),
                style = Stroke(width = bandW * 1.35f, join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
            drawPath(
                path = scratchOuterPath,
                color = coreCol.copy(alpha = 0.88f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.50f).coerceAtLeast(0.9f), join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
        }

        // Dual counter-rotating inner gear for 100k Red and 1M Gold
        if ((isRedRing || isGoldRing) && rx > 16f * density) {
            buildSerratedGearPathInto(
                path = scratchInnerPath,
                center = center,
                outerRadiusX = rx * 0.885f,
                outerRadiusY = ry * 0.885f,
                toothDepthRatio = 0.095f,
                toothCount = (toothCount * 3) / 4,
                rotationRad = -rotRad * 1.35f,
                sawtoothSkew = -0.32f * dir
            )
            drawPath(
                path = scratchInnerPath,
                color = neonCol.copy(alpha = 0.72f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.72f).coerceAtLeast(1.0f), join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
        }

        // Tertiary divine filigree gear + crown halo for 1M Million-Year Gold ring
        if (isGoldRing && rx > 20f * density) {
            buildSerratedGearPathInto(
                path = scratchTertiaryPath,
                center = center,
                outerRadiusX = rx * 1.095f,
                outerRadiusY = ry * 1.095f,
                toothDepthRatio = 0.06f,
                toothCount = toothCount / 2,
                rotationRad = rotRad * 0.55f,
                sawtoothSkew = 0.15f * dir
            )
            drawPath(
                path = scratchTertiaryPath,
                color = Color(0xFFFFF8CC).copy(alpha = 0.65f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.42f).coerceAtLeast(0.9f), join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
        }

        // 4 Elemental Cardinal Pips orbiting on the ring body
        if (isDetailed && rx > 22f * density) {
            val pipR = (bandW * 1.15f).coerceIn(2.0f * density, 4.5f * density)
            for (p in 0 until 4) {
                val a = rotRad + p * (PI.toFloat() / 2f)
                val px = center.x + cos(a) * rx
                val py = center.y + sin(a) * ry
                drawCircle(
                    color = element.glowColor.copy(alpha = 0.88f * alphaScale * depthBright),
                    radius = pipR * 1.4f,
                    center = Offset(px, py),
                    blendMode = BlendMode.Plus
                )
                drawCircle(
                    color = if (isBlackRing) Color(0xFFD6B8FF) else element.color,
                    radius = pipR * 0.75f,
                    center = Offset(px, py),
                    alpha = alphaScale * depthBright
                )
            }
        }

        // Delicate inward blade barbs along rim
        if (isDetailed && rx > 24f * density) {
            val barbCount = (toothCount / 2).coerceIn(8, 18)
            val barbLen = rx * 0.060f
            val barbStroke = (bandW * 0.55f).coerceAtLeast(0.9f * density)
            val barbCol = if (isBlackRing) bevelCol.copy(alpha = 0.80f * alphaScale) else coreCol.copy(alpha = 0.82f * alphaScale * depthBright)
            for (b in 0 until barbCount) {
                val a = rotRad + (2.0 * PI * b / barbCount)
                val cosA = cos(a).toFloat()
                val sinA = sin(a).toFloat()
                val baseX = center.x + cosA * rx * 0.99f
                val baseY = center.y + sinA * ry * 0.99f
                val tangAngle = a + 0.28f * dir
                val tipX = baseX - cos(tangAngle).toFloat() * barbLen * 0.95f
                val tipY = baseY - sin(tangAngle).toFloat() * barbLen * 0.95f * aspect
                drawLine(barbCol, Offset(baseX, baseY), Offset(tipX, tipY), strokeWidth = barbStroke, cap = StrokeCap.Round, blendMode = blend)
            }
        }

        // Floating Ancient Runes orbiting cleanly outside & inside the ring
        if (isDetailed && rx > 28f * density) {
            val runeCount = if (isGoldRing) 30 else 24
            val runeSize = (rx * 0.044f).coerceIn(2.6f * density, 6.0f * density)
            val runeStroke = (baseWireW * 0.60f).coerceIn(0.9f * density, 1.7f * density)
            val runeColor = if (isBlackRing) {
                bevelCol.copy(alpha = 0.78f * alphaScale * depthBright)
            } else {
                neonCol.copy(alpha = 0.78f * alphaScale * depthBright)
            }
            val runeHiColor = if (isBlackRing) coreCol.copy(alpha = 0.65f * alphaScale) else coreCol.copy(alpha = 0.65f * alphaScale * depthBright)

            drawFloatingRuneCircle(
                center = center,
                rx = rx * 1.13f,
                ry = ry * 1.13f,
                count = runeCount,
                rotationRad = rotRad * 0.70f,
                glyphSize = runeSize,
                aspect = aspect,
                strokeW = runeStroke,
                color = runeColor,
                highlightColor = runeHiColor,
                blend = blend
            )
            drawFloatingRuneCircle(
                center = center,
                rx = rx * 0.82f,
                ry = ry * 0.82f,
                count = (runeCount * 3) / 4,
                rotationRad = -rotRad * 0.55f,
                glyphSize = runeSize * 0.80f,
                aspect = aspect,
                strokeW = runeStroke * 0.85f,
                color = runeColor.copy(alpha = runeColor.alpha * 0.72f),
                highlightColor = runeHiColor.copy(alpha = runeHiColor.alpha * 0.58f),
                blend = blend
            )
        }
    }

    private fun DrawScope.drawFloatingRuneCircle(
        center: Offset,
        rx: Float,
        ry: Float,
        count: Int,
        rotationRad: Float,
        glyphSize: Float,
        aspect: Float,
        strokeW: Float,
        color: Color,
        highlightColor: Color,
        blend: BlendMode
    ) {
        for (i in 0 until count) {
            val a = rotationRad + (2.0 * PI * i / count)
            val cosA = cos(a).toFloat()
            val sinA = sin(a).toFloat()
            val gx = center.x + cosA * rx
            val gy = center.y + sinA * ry

            val tx = -sinA * glyphSize
            val ty = cosA * glyphSize * aspect
            val nx = cosA * glyphSize
            val ny = sinA * glyphSize * aspect

            val pTop = Offset(gx + nx * 0.55f, gy + ny * 0.55f)
            val pBot = Offset(gx - nx * 0.55f, gy - ny * 0.55f)
            val pLeft = Offset(gx - tx * 0.50f, gy - ty * 0.50f)
            val pRight = Offset(gx + tx * 0.50f, gy + ty * 0.50f)
            val pTopR = Offset(pTop.x + tx * 0.50f, pTop.y + ty * 0.50f)
            val pBotR = Offset(pBot.x + tx * 0.50f, pBot.y + ty * 0.50f)

            when (i % 6) {
                0 -> {
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, pLeft, pRight, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                1 -> {
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, Offset(pTop.x - tx * 0.45f, pTop.y - ty * 0.45f), pTopR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                2 -> {
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, pTop, pTopR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(color, Offset(gx, gy), pRight, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                3 -> {
                    drawLine(highlightColor, pTopR, pLeft, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(color, pLeft, pBotR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                4 -> {
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, pBot, pBotR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                else -> {
                    drawLine(color, Offset(gx, gy), pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, Offset(gx, gy), Offset(pTop.x - tx * 0.42f, pTop.y - ty * 0.42f), strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, Offset(gx, gy), pTopR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
            }
        }
    }

    /**
     * Draws a dynamically spaced, tier-proportionally scaled stack of horizontal spirit rings.
     * Each ring scales visibly by `ring.tier.visualScale` (0.80x -> 1.34x) and band width.
     */
    fun DrawScope.drawRingStack(
        rings: List<SpiritRing>,
        baseCenter: Offset,
        minRadiusX: Float,
        maxRadiusX: Float,
        tiltY: Float,
        totalStackHeight: Float,
        timeSec: Float,
        activeCastRingIndex: Int = -1,
        castProgress: Float = 0f,
        shatteredSlots: Set<Int> = emptySet(),
        pass: RingPass = RingPass.FULL
    ) {
        if (rings.isEmpty()) return

        val count = rings.size
        // Weight y-spacing proportionally to tier.visualScale so thicker red/gold rings breathe cleanly
        val weights = rings.map { it.tier.visualScale }
        val totalWeight = weights.sum().coerceAtLeast(0.1f)
        var accWeight = 0f

        rings.forEachIndexed { idx, ring ->
            val wFrac = weights[idx]
            if (idx !in shatteredSlots) {
                val t = if (count == 1) 0.5f else (accWeight + wFrac * 0.5f) / totalWeight
                val isFlaring = (idx == activeCastRingIndex && castProgress > 0.01f)
                val yPos = baseCenter.y - (t * totalStackHeight)

                val baseRx = minRadiusX + (maxRadiusX - minRadiusX) * (if (count == 1) 0.5f else idx.toFloat() / (count - 1).toFloat())
                // Apply genuine tier visualScale while clamping cleanly within canvas bounds
                val rx = (baseRx * ring.tier.visualScale).coerceAtMost(size.width * 0.46f)
                val ry = rx * tiltY

                drawSerratedSpiritRing(
                    center = Offset(baseCenter.x, yPos),
                    radiusX = rx,
                    radiusY = ry,
                    tier = ring.tier,
                    element = ring.element,
                    timeSec = timeSec,
                    ringIndex = idx,
                    isCastFlaring = isFlaring,
                    castBoost = if (isFlaring) sin(castProgress * PI).toFloat() else 0f,
                    isDetailed = true,
                    pass = pass
                )
            }
            accWeight += wFrac
        }
    }
}

@Composable
fun MiniSerratedGearBadge(
    tier: RingTier,
    element: ElementType,
    modifier: Modifier = Modifier,
    animated: Boolean = true
) {
    val frameTime = remember { mutableLongStateOf(0L) }
    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                frameTime.longValue = now - start
            }
        }
    }

    Canvas(modifier = modifier.clipToBounds()) {
        val timeSec = frameTime.longValue / 1_000_000_000f
        // Subtle tier visualScale scaling even inside mini badges (capped nicely within badge bounds)
        val scaleNorm = (0.76f + (tier.visualScale - 0.80f) * 0.40f).coerceIn(0.76f, 0.96f)
        val r = (size.minDimension * 0.42f * scaleNorm).coerceAtLeast(8f)
        with(SerratedGearRenderer) {
            drawSerratedSpiritRing(
                center = Offset(size.width / 2f, size.height / 2f),
                radiusX = r,
                radiusY = r,
                tier = tier,
                element = element,
                timeSec = timeSec,
                ringIndex = tier.ordinal,
                isDetailed = false
            )
        }
    }
}

@Composable
fun SerratedGearShowcaseCanvas(
    rings: List<SpiritRing>,
    modifier: Modifier = Modifier,
    highlightIndex: Int = -1,
    concentricMode: Boolean = false,
    showFlankSatellites: Boolean = false,
    heroElement: ElementType? = null,
    heroSpriteKey: String? = null,
    isHeroEvolved: Boolean = false,
    heroSoulId: String = ""
) {
    val engine = remember { HighFpsParticleEngine() }
    val frameNanos = remember { mutableLongStateOf(0L) }
    val elapsedSec = remember { mutableFloatStateOf(0f) }
    val canvasSize = remember { mutableStateOf(Size(800f, 600f)) }
    val currentRings by rememberUpdatedState(rings)

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        var emitAcc = 0f
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                last = now
                elapsedSec.floatValue += dt
                engine.update(dt)

                emitAcc += dt
                val activeList = currentRings
                if (activeList.isNotEmpty() && emitAcc >= 0.045f) {
                    emitAcc = 0f
                    val sz = canvasSize.value
                    val c = Offset(sz.width / 2f, sz.height * (if (concentricMode) 0.50f else 0.72f))
                    val sample = activeList[Random.nextInt(activeList.size)]
                    if (sample.tier != RingTier.TEN_THOUSAND_YEAR) {
                        engine.emitAmbientRingSpark(
                            heroFoot = c,
                            radiusX = sz.width * 0.28f * sample.tier.visualScale,
                            tier = sample.tier,
                            element = sample.element
                        )
                    }
                }
                frameNanos.longValue = now
            }
        }
    }

    Canvas(modifier = modifier.clipToBounds()) {
        val tick = frameNanos.longValue
        if (tick < 0L) return@Canvas
        canvasSize.value = size
        engine.scaleFactor = (density / 2.6f).coerceIn(0.65f, 1.35f)

        val timeSec = elapsedSec.floatValue
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // Atmospheric twilight studio backdrop tuned for WCAG contrast with both bright & Obsidian Black rings
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1A2245), Color(0xFF232F5C), Color(0xFF171E3E))
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x366D8AE0), Color.Transparent),
                center = Offset(cx, h * 0.56f),
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = Offset(cx, h * 0.56f)
        )

        if (concentricMode) {
            val baseMaxR = size.minDimension * 0.34f
            val count = rings.size.coerceAtLeast(1)
            rings.forEachIndexed { idx, ring ->
                val frac = if (count == 1) 0.80f else (0.38f + (idx.toFloat() / (count - 1)) * 0.56f)
                val r = (baseMaxR * frac * (0.86f + 0.16f * ring.tier.visualScale)).coerceAtMost(size.minDimension * 0.44f)
                val isHl = idx == highlightIndex
                with(SerratedGearRenderer) {
                    drawSerratedSpiritRing(
                        center = Offset(cx, cy),
                        radiusX = r,
                        radiusY = r * 0.90f,
                        tier = ring.tier,
                        element = ring.element,
                        timeSec = timeSec,
                        ringIndex = idx,
                        isCastFlaring = isHl,
                        castBoost = if (isHl) 0.45f else 0f
                    )
                }
            }
        } else {
            val hasHero = heroElement != null && heroSpriteKey != null
            val minRx = w * 0.22f
            val maxRx = w * 0.31f
            val totalH = h * (if (hasHero) 0.36f else 0.48f)
            val stackBase = Offset(cx, h * (if (hasHero) 0.80f else 0.76f))

            if (hasHero) {
                val heroPx = (h * 0.029f).coerceIn(2.0f * density, 4.6f * density)
                val heroCenter = Offset(cx, h * 0.47f)

                with(PixelSprites) {
                    drawMartialSoulPhantom(
                        center = Offset(cx - heroPx * 13f, heroCenter.y - heroPx * 7f),
                        pixelSize = heroPx * 0.82f,
                        spriteKey = heroSpriteKey!!,
                        element = heroElement!!,
                        alpha = 0.90f,
                        soulId = heroSoulId,
                        isEvolved = isHeroEvolved,
                        animPhase = timeSec * 0.4f
                    )
                }
                with(SerratedGearRenderer) {
                    drawRingStack(
                        rings = rings,
                        baseCenter = stackBase,
                        minRadiusX = minRx,
                        maxRadiusX = maxRx,
                        tiltY = 0.27f,
                        totalStackHeight = totalH,
                        timeSec = timeSec,
                        activeCastRingIndex = highlightIndex,
                        castProgress = if (highlightIndex >= 0) 0.5f else 0f,
                        pass = RingPass.BACK_HALF
                    )
                }
                val frameIdx = (kotlin.math.floor(timeSec * 4.0f).toInt() % 4)
                with(PixelSprites) {
                    drawHeroSprite(
                        center = heroCenter,
                        pixelSize = heroPx,
                        element = heroElement!!,
                        isEvolved = isHeroEvolved,
                        frameIndex = frameIdx,
                        animPhase = timeSec * 0.5f
                    )
                }
                with(SerratedGearRenderer) {
                    drawRingStack(
                        rings = rings,
                        baseCenter = stackBase,
                        minRadiusX = minRx,
                        maxRadiusX = maxRx,
                        tiltY = 0.27f,
                        totalStackHeight = totalH,
                        timeSec = timeSec,
                        activeCastRingIndex = highlightIndex,
                        castProgress = if (highlightIndex >= 0) 0.5f else 0f,
                        pass = RingPass.FRONT_HALF
                    )
                }
            } else {
                with(SerratedGearRenderer) {
                    drawRingStack(
                        rings = rings,
                        baseCenter = stackBase,
                        minRadiusX = minRx,
                        maxRadiusX = maxRx,
                        tiltY = 0.27f,
                        totalStackHeight = totalH,
                        timeSec = timeSec,
                        activeCastRingIndex = highlightIndex,
                        castProgress = if (highlightIndex >= 0) 0.5f else 0f
                    )
                }
            }
        }

        with(engine) {
            renderOverlay()
        }
    }
}
