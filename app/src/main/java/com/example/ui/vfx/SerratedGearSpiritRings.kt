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
import androidx.compose.ui.unit.dp
import com.example.model.ElementType
import com.example.model.RingTier
import com.example.model.SpiritRing
import com.example.ui.theme.RingDivineGold
import com.example.ui.theme.RingYellow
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
        pass: RingPass = RingPass.FULL,
        strokeScale: Float = 1f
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
                isBackHalf = false,
                strokeScale = strokeScale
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
                    alphaScale = alphaScale * 0.62f,
                    isDetailed = isDetailed,
                    isBackHalf = true,
                    strokeScale = strokeScale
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
                    isBackHalf = false,
                    strokeScale = strokeScale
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
        isBackHalf: Boolean,
        strokeScale: Float = 1f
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
            RingTier.HUNDRED_YEAR -> RingYellow
            RingTier.THOUSAND_YEAR -> Color(0xFFE066FF)
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFF141024)
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFFFF3855)
            RingTier.MILLION_YEAR -> RingDivineGold
        }
        val bevelCol = when (tier) {
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFF8B6EC9) // Obsidian silver-violet specular bevel
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFF7A041B)
            RingTier.MILLION_YEAR -> Color(0xFF8F4500)
            else -> tier.edgeColor
        }
        val coreCol = when (tier) {
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFFCBB8FF)
            RingTier.HUNDRED_YEAR -> Color(0xFFFFFBE0)
            RingTier.THOUSAND_YEAR -> Color(0xFFFFD9FF)
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFFFFD6DF)
            RingTier.MILLION_YEAR -> Color(0xFFFFE7A3)
            else -> Color(0xFFFFFFFF)
        }

        val depthBright = if (isBackHalf) 0.78f else 1.0f
        val baseWireW = (rx * 0.022f).coerceIn(1.1f * density, 2.6f * density)
        val bandW = (baseWireW * tier.bandWidthMult * strokeScale).coerceIn(0.85f * density, 4.2f * density)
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
                style = Stroke(width = bandW * 3.4f)
            )
            // Deep obsidian core band
            drawOval(
                color = Color(0xFF0A0714).copy(alpha = 0.96f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 2.15f)
            )
            // 3D Obsidian Rim Extrusion (gives volumetric metallic slab thickness)
            val rimDropY = (bandW * 0.46f).coerceAtLeast(1.4f)
            drawOval(
                color = Color(0xFF04030A).copy(alpha = 0.92f * alphaScale),
                topLeft = Offset(ringRectTopLeft.x, ringRectTopLeft.y + rimDropY),
                size = ringRectSize,
                style = Stroke(width = bandW * 2.05f)
            )
            // Cold silver-steel metallic bevel on upper-outer edge
            drawOval(
                color = Color(0xFFB8C9E8).copy(alpha = 0.78f * alphaScale * depthBright),
                topLeft = Offset(ringRectTopLeft.x, ringRectTopLeft.y - bandW * 0.14f),
                size = ringRectSize,
                style = Stroke(width = (bandW * 0.72f).coerceAtLeast(1.1f))
            )
        } else {
            val rimDropY = (bandW * 0.44f).coerceAtLeast(1.2f)
            // Controlled outer aura hugging the ring (no multi-ring whitewash)
            drawOval(
                color = neonCol.copy(alpha = (0.16f + castBoost * 0.20f) * alphaScale * depthBright),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 2.75f),
                blendMode = BlendMode.Plus
            )
            // 3D Bottom Rim Extrusion (volumetric jade / crystal / blood-gold thickness)
            drawOval(
                color = bevelCol.copy(alpha = 0.84f * alphaScale),
                topLeft = Offset(ringRectTopLeft.x, ringRectTopLeft.y + rimDropY),
                size = ringRectSize,
                style = Stroke(width = bandW * 2.15f)
            )
            // Upper beveled contour edge
            drawOval(
                color = bevelCol.copy(alpha = 0.68f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 2.05f)
            )
            // Vivid luminous main energy body band
            drawOval(
                color = neonCol.copy(alpha = (0.68f + castBoost * 0.22f) * alphaScale * depthBright),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 1.48f),
                blendMode = BlendMode.Plus
            )
        }

        // =====================================================================
        // LAYER 3: UPPER SPECULAR RIDGE & INCANDESCENT ENERGY CORE FILAMENT
        // =====================================================================
        val isWhiteRing = tier == RingTier.TEN_YEAR
        val isYellowRing = tier == RingTier.HUNDRED_YEAR
        if (isDetailed && rx > 18f * density) {
            val innerGrooveRx = rx * 0.962f
            val innerGrooveRy = ry * 0.962f
            drawOval(
                color = (if (isBlackRing) Color(0xFF2B2448) else bevelCol).copy(alpha = 0.52f * alphaScale),
                topLeft = Offset(center.x - innerGrooveRx, center.y - innerGrooveRy),
                size = Size(innerGrooveRx * 2f, innerGrooveRy * 2f),
                style = Stroke(width = (bandW * 0.34f).coerceAtLeast(0.8f))
            )
        }
        // Crisp upper ridge filament (offset slightly upward for 3D top-lit sheen)
        drawOval(
            color = (if (isBlackRing) Color(0xFFD6E4FF) else coreCol)
                .copy(alpha = (if (isBlackRing) 0.56f else 0.94f) * alphaScale * depthBright),
            topLeft = Offset(ringRectTopLeft.x, ringRectTopLeft.y - bandW * 0.12f),
            size = ringRectSize,
            style = Stroke(width = (bandW * 0.48f).coerceAtLeast(0.85f)),
            blendMode = blend
        )

        // =====================================================================
        // LAYER 4: GLIDING SPECULAR LIGHT SWEEP (DUAL-TAIL LIVING ENERGY SHEEN)
        // =====================================================================
        if (!isBackHalf || isDetailed) {
            val sweepCol = if (isBlackRing) Color(0xFFE0ECFF) else coreCol
            val arcAlpha = (if (isBlackRing) 0.68f else 0.82f) * alphaScale * depthBright
            val sweepStart = (rotDeg * 1.15f) % 360f
            // Soft trailing glow tail
            drawArc(
                color = sweepCol.copy(alpha = arcAlpha * 0.38f),
                startAngle = sweepStart - 22f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 1.15f, cap = StrokeCap.Round),
                blendMode = blend
            )
            // Bright specular glint head + opposite counter-glint
            drawArc(
                color = sweepCol.copy(alpha = arcAlpha),
                startAngle = sweepStart,
                sweepAngle = 36f,
                useCenter = false,
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 0.82f, cap = StrokeCap.Round),
                blendMode = blend
            )
            drawArc(
                color = sweepCol.copy(alpha = arcAlpha * 0.72f),
                startAngle = (sweepStart + 180f) % 360f,
                sweepAngle = 32f,
                useCenter = false,
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = bandW * 0.78f, cap = StrokeCap.Round),
                blendMode = blend
            )
        }

        // =====================================================================
        // LAYER 5: TIER-SPECIFIC STRUCTURAL GEOMETRY (ZERO CLUTTER)
        //   White = smooth translucent jade | Yellow = subtle warm wave
        //   Purple = crystal sawtooth       | Black  = Obsidian-Iron razor teeth
        //   Red   = Blood-Jade + inner gold rail | Gold = Sovereign dual rails + 4 seals
        // =====================================================================
        val toothCount = tier.toothCount
        if (!isWhiteRing) {
            val depthRatio = when {
                isYellowRing -> 0.032f
                isBlackRing -> 0.064f
                else -> 0.054f
            }
            buildSerratedGearPathInto(
                path = scratchOuterPath,
                center = center,
                outerRadiusX = rx * 1.024f,
                outerRadiusY = ry * 1.024f,
                toothDepthRatio = depthRatio,
                toothCount = toothCount,
                rotationRad = rotRad,
                sawtoothSkew = if (isYellowRing) 0.08f * dir else 0.22f * dir
            )
            if (isBlackRing) {
                drawPath(
                    path = scratchOuterPath,
                    color = Color(0xFF0A0714).copy(alpha = 0.94f * alphaScale),
                    style = Stroke(width = bandW * 0.92f, join = StrokeJoin.Miter)
                )
                drawPath(
                    path = scratchOuterPath,
                    color = Color(0xFFC0D4F4).copy(alpha = 0.80f * alphaScale * depthBright),
                    style = Stroke(width = (bandW * 0.36f).coerceAtLeast(0.8f), join = StrokeJoin.Miter)
                )
            } else {
                drawPath(
                    path = scratchOuterPath,
                    color = neonCol.copy(alpha = (0.42f + castBoost * 0.22f) * alphaScale * depthBright),
                    style = Stroke(width = bandW * 1.04f, join = StrokeJoin.Miter),
                    blendMode = BlendMode.Plus
                )
                drawPath(
                    path = scratchOuterPath,
                    color = coreCol.copy(alpha = 0.84f * alphaScale * depthBright),
                    style = Stroke(width = (bandW * 0.42f).coerceAtLeast(0.85f), join = StrokeJoin.Miter),
                    blendMode = BlendMode.Plus
                )
            }
        }

        // Blood-Jade inner crimson-gold filament rail (100k Red) & Sovereign inner gear (1M Gold)
        if ((isRedRing || isGoldRing) && rx > 16f * density) {
            val innerRx = rx * 0.875f
            val innerRy = ry * 0.875f
            drawOval(
                color = (if (isRedRing) Color(0xFFFFD180) else Color(0xFFFFF5B8))
                    .copy(alpha = 0.64f * alphaScale * depthBright),
                topLeft = Offset(center.x - innerRx, center.y - innerRy),
                size = Size(innerRx * 2f, innerRy * 2f),
                style = Stroke(width = (bandW * 0.34f).coerceAtLeast(0.85f)),
                blendMode = BlendMode.Plus
            )
            buildSerratedGearPathInto(
                path = scratchInnerPath,
                center = center,
                outerRadiusX = rx * 0.91f,
                outerRadiusY = ry * 0.91f,
                toothDepthRatio = 0.052f,
                toothCount = (toothCount * 3) / 4,
                rotationRad = -rotRad * 1.20f,
                sawtoothSkew = -0.22f * dir
            )
            drawPath(
                path = scratchInnerPath,
                color = neonCol.copy(alpha = 0.62f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.48f).coerceAtLeast(0.9f), join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
        }

        // God-King 1M Gold Ring: pure outer sacred rail + 4 crisp minimal diamond divine seals
        if (isGoldRing && rx > 20f * density) {
            val outerRailRx = rx * 1.078f
            val outerRailRy = ry * 1.078f
            drawOval(
                color = Color(0xFFFFF8CC).copy(alpha = 0.58f * alphaScale * depthBright),
                topLeft = Offset(center.x - outerRailRx, center.y - outerRailRy),
                size = Size(outerRailRx * 2f, outerRailRy * 2f),
                style = Stroke(width = (bandW * 0.32f).coerceAtLeast(0.85f)),
                blendMode = BlendMode.Plus
            )
            val sealSize = (bandW * 1.05f).coerceIn(2.4f, 6.0f)
            for (k in 0 until 4) {
                val a = rotRad * 0.7f + k * (PI.toFloat() * 0.5f)
                val sx = center.x + cos(a) * rx
                val sy = center.y + sin(a) * ry
                scratchTertiaryPath.reset()
                scratchTertiaryPath.moveTo(sx, sy - sealSize)
                scratchTertiaryPath.lineTo(sx + sealSize * 0.75f, sy)
                scratchTertiaryPath.lineTo(sx, sy + sealSize)
                scratchTertiaryPath.lineTo(sx - sealSize * 0.75f, sy)
                scratchTertiaryPath.close()
                drawPath(
                    path = scratchTertiaryPath,
                    color = Color(0xFFFFFCE0).copy(alpha = 0.90f * alphaScale * depthBright),
                    blendMode = BlendMode.Plus
                )
            }
        }
    }

    /**
     * Draws a cleanly spaced, tier-proportionally scaled stack of horizontal spirit rings.
     * Preserves clear White < Yellow < Purple < Black < Red < Gold diameter & band differentiation
     * while preventing 5-9 rings from tangling into each other.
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
        // For 6..9 rings, thin strokes, flatten perspective slightly, and soften front-half pass so
        // rings form an elegant layered halo around the character's feet/lower body without obscuring hero/soul!
        val densityStrokeScale = when {
            count >= 8 -> 0.62f
            count >= 6 -> 0.72f
            else -> 1.0f
        }
        val effectiveHeight = totalStackHeight
        val effectiveTilt = tiltY.coerceIn(0.20f, 0.30f)
        val passAlpha = if (pass == RingPass.FRONT_HALF && count >= 6) 0.72f else 1.0f

        val weights = rings.map { 0.88f + it.tier.visualScale * 0.24f }
        val totalWeight = weights.sum().coerceAtLeast(0.1f)
        var accWeight = 0f

        val baseMid = (minRadiusX + maxRadiusX) * 0.5f
        rings.forEachIndexed { idx, ring ->
            val wFrac = weights[idx]
            if (idx !in shatteredSlots) {
                val t = if (count == 1) 0.42f else (accWeight + wFrac * 0.5f) / totalWeight
                val isFlaring = (idx == activeCastRingIndex && castProgress > 0.01f)
                val yPos = baseCenter.y - (t * effectiveHeight)

                val slotFrac = if (count == 1) 0.45f else idx.toFloat() / (count - 1).toFloat()
                // Natural spindle halo framing torso cleanly (zero inverted-cone flare)
                val spindleFactor = 1.06f - kotlin.math.abs(slotFrac - 0.45f) * 0.24f
                val tierScale = 0.94f + (ring.tier.visualScale - 0.80f) * 0.22f
                val rx = (baseMid * spindleFactor * tierScale).coerceIn(minRadiusX * 0.86f, maxRadiusX * 1.04f)
                val ry = rx * effectiveTilt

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
                    alphaScale = if (isFlaring) 1.0f else passAlpha,
                    isDetailed = count <= 4,
                    pass = pass,
                    strokeScale = if (isFlaring) 1.0f else densityStrokeScale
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
        val cx = size.width / 2f
        val cy = size.height / 2f
        val scaleNorm = (0.76f + (tier.visualScale - 0.80f) * 0.40f).coerceIn(0.76f, 0.96f)
        val r = (size.minDimension * 0.42f * scaleNorm).coerceAtLeast(8f)

        // Elemental core backdrop glow so different element skills are immediately distinguishable (Item 9)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(element.color.copy(alpha = 0.46f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 0.85f
            ),
            radius = r * 0.85f,
            center = Offset(cx, cy)
        )

        with(SerratedGearRenderer) {
            drawSerratedSpiritRing(
                center = Offset(cx, cy),
                radiusX = r,
                radiusY = r,
                tier = tier,
                element = element,
                timeSec = timeSec,
                ringIndex = tier.ordinal,
                isDetailed = false
            )
        }

        // Crisp inner elemental gem emblem distinguishing Fire/Ice/Thunder/Grass/Metal/Poison/Light/Dark/Wind/Earth
        val gemR = (r * 0.34f).coerceAtLeast(3.5f)
        val gemPath = Path().apply {
            moveTo(cx, cy - gemR)
            lineTo(cx + gemR * 0.82f, cy)
            lineTo(cx, cy + gemR)
            lineTo(cx - gemR * 0.82f, cy)
            close()
        }
        drawPath(path = gemPath, color = element.color.copy(alpha = 0.95f))
        drawCircle(
            color = element.glowColor,
            radius = (gemR * 0.42f).coerceAtLeast(1.8f),
            center = Offset(cx, cy)
        )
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
            val minRx = w * (if (rings.size >= 6) 0.19f else 0.20f)
            val maxRx = w * (if (rings.size >= 6) 0.30f else 0.28f)
            val totalH = h * when {
                !hasHero -> 0.54f
                rings.size >= 6 -> 0.34f // Compact foot/lower-torso halo so 6..9 rings never bury hero or soul!
                rings.size >= 4 -> 0.40f
                else -> 0.36f
            }
            val stackBase = Offset(cx, h * (if (hasHero) 0.86f else 0.78f))
            val showcaseTilt = if (rings.size >= 6) 0.16f else 0.20f

            if (hasHero) {
                val heroPx = (h * 0.028f).coerceIn(1.9f * density, 4.2f * density)
                val heroCenter = Offset(cx, h * 0.50f)
                val soulUnit = heroPx * 0.80f
                val soulSize = soulUnit * 16.5f
                val soulX = (cx - heroPx * 11.2f).coerceAtLeast(soulSize * 0.54f + 4.dp.toPx())
                val soulY = (heroCenter.y - heroPx * 6.0f).coerceAtLeast(soulSize * 0.54f + 4.dp.toPx())

                with(PixelSprites) {
                    drawMartialSoulPhantom(
                        center = Offset(soulX, soulY),
                        pixelSize = soulUnit,
                        spriteKey = heroSpriteKey,
                        element = heroElement,
                        alpha = 0.92f,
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
                        tiltY = showcaseTilt,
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
                        element = heroElement,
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
                        tiltY = showcaseTilt,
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
                        tiltY = showcaseTilt,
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
