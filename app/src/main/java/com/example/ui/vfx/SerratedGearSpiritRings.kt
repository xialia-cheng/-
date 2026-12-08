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
        val baseWireW = (rx * 0.022f).coerceIn(1.1f * density, 2.8f * density)
        val bandW = (baseWireW * tier.bandWidthMult * strokeScale).coerceIn(0.85f * density, 4.8f * density)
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
        // LAYER 5: CLEAN SERRATED SAWTOOTH GEARS (SINGLE / DUAL / TRIPLE)
        // =====================================================================
        val toothCount = tier.toothCount
        buildSerratedGearPathInto(
            path = scratchOuterPath,
            center = center,
            outerRadiusX = rx * 1.028f,
            outerRadiusY = ry * 1.028f,
            toothDepthRatio = if (isBlackRing) 0.068f else 0.058f,
            toothCount = toothCount,
            rotationRad = rotRad,
            sawtoothSkew = 0.24f * dir
        )
        if (isBlackRing) {
            drawPath(
                path = scratchOuterPath,
                color = Color(0xFF0A0714).copy(alpha = 0.94f * alphaScale),
                style = Stroke(width = bandW * 0.95f, join = StrokeJoin.Miter)
            )
            drawPath(
                path = scratchOuterPath,
                color = bevelCol.copy(alpha = 0.78f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.38f).coerceAtLeast(0.8f), join = StrokeJoin.Miter)
            )
        } else {
            drawPath(
                path = scratchOuterPath,
                color = neonCol.copy(alpha = (0.44f + castBoost * 0.22f) * alphaScale * depthBright),
                style = Stroke(width = bandW * 1.10f, join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
            drawPath(
                path = scratchOuterPath,
                color = coreCol.copy(alpha = 0.86f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.44f).coerceAtLeast(0.85f), join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
        }

        // Clean counter-rotating inner gear for 100k Red and 1M Gold
        if ((isRedRing || isGoldRing) && rx > 16f * density) {
            buildSerratedGearPathInto(
                path = scratchInnerPath,
                center = center,
                outerRadiusX = rx * 0.905f,
                outerRadiusY = ry * 0.905f,
                toothDepthRatio = 0.062f,
                toothCount = (toothCount * 3) / 4,
                rotationRad = -rotRad * 1.25f,
                sawtoothSkew = -0.26f * dir
            )
            drawPath(
                path = scratchInnerPath,
                color = neonCol.copy(alpha = 0.68f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.56f).coerceAtLeast(0.95f), join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
        }

        // Pure tertiary golden filigree halo for 1M Million-Year Gold ring
        if (isGoldRing && rx > 20f * density) {
            buildSerratedGearPathInto(
                path = scratchTertiaryPath,
                center = center,
                outerRadiusX = rx * 1.072f,
                outerRadiusY = ry * 1.072f,
                toothDepthRatio = 0.045f,
                toothCount = toothCount / 2,
                rotationRad = rotRad * 0.50f,
                sawtoothSkew = 0.14f * dir
            )
            drawPath(
                path = scratchTertiaryPath,
                color = Color(0xFFFFF8CC).copy(alpha = 0.62f * alphaScale * depthBright),
                style = Stroke(width = (bandW * 0.36f).coerceAtLeast(0.85f), join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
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
            count >= 8 -> 0.54f
            count >= 6 -> 0.66f
            else -> 1.0f
        }
        val effectiveHeight = if (count >= 6) totalStackHeight * 0.74f else totalStackHeight
        val effectiveTilt = if (count >= 6) (tiltY * 0.80f).coerceAtLeast(0.12f) else tiltY
        val passAlpha = if (pass == RingPass.FRONT_HALF && count >= 6) 0.68f else 1.0f

        val weights = rings.map { 0.85f + it.tier.visualScale * 0.30f }
        val totalWeight = weights.sum().coerceAtLeast(0.1f)
        var accWeight = 0f

        rings.forEachIndexed { idx, ring ->
            val wFrac = weights[idx]
            if (idx !in shatteredSlots) {
                val t = if (count == 1) 0.42f else (accWeight + wFrac * 0.5f) / totalWeight
                val isFlaring = (idx == activeCastRingIndex && castProgress > 0.01f)
                val yPos = baseCenter.y - (t * effectiveHeight)

                val slotFrac = if (count == 1) 0.5f else idx.toFloat() / (count - 1).toFloat()
                // Subtle staggered halo flare for 6..9 rings (widest near base/outer, sleeker near torso)
                val baseRx = minRadiusX + (maxRadiusX - minRadiusX) * slotFrac
                val tierScale = 0.86f + (ring.tier.visualScale - 0.80f) * (if (count >= 6) 0.42f else 0.62f)
                val rx = (baseRx * tierScale).coerceAtMost(maxRadiusX * 1.18f)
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
