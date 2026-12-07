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
import com.example.engine.VfxBurstEvent
import com.example.engine.VfxKind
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
 * Clean, High-Aesthetic Douluo Serrated Rune Spirit Ring Renderer.
 * Faithfully captures the crisp, uncluttered look:
 * - Zero noisy god-rays, zero vertical light curtains, zero central beams, zero lens-flare clutter
 * - Zero vertical bobbing — rings remain locked on crisp flat 3D horizontal orbits and smoothly rotate
 * - Crisp thin luminous core ring + tight neon bloom halo (or sleek matte-ink black for 10,000-yr Black rings)
 * - Clean sharp serrated blade/gear teeth sculpted evenly along the ring rim
 * - Crisp readable floating geometric ancient rune characters orbiting cleanly outside & inside the ring
 */
object SerratedGearRenderer {

    /**
     * Used by shockwaves and ring contours: builds a crisp serrated sawtooth gear path on a 3D ellipse.
     */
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
        return path
    }

    /**
     * Renders a single crisp, clean, high-contrast Douluo Serrated Rune Spirit Ring.
     */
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
                center, radiusX, radiusY, tier, timeSec, ringIndex, isCastFlaring, castBoost, alphaScale, isDetailed
            )
            RingPass.BACK_HALF -> clipRect(0f, 0f, size.width, center.y) {
                drawCleanRing(
                    center, radiusX, radiusY, tier, timeSec, ringIndex, isCastFlaring, castBoost, alphaScale * 0.85f, isDetailed
                )
            }
            RingPass.FRONT_HALF -> clipRect(0f, center.y, size.width, size.height) {
                drawCleanRing(
                    center, radiusX, radiusY, tier, timeSec, ringIndex, isCastFlaring, castBoost, alphaScale, isDetailed
                )
            }
        }
    }

    private fun DrawScope.drawCleanRing(
        center: Offset,
        radiusX: Float,
        radiusY: Float,
        tier: RingTier,
        timeSec: Float,
        ringIndex: Int,
        isCastFlaring: Boolean,
        castBoost: Float,
        alphaScale: Float,
        isDetailed: Boolean
    ) {
        val isBlackRing = (tier == RingTier.TEN_THOUSAND_YEAR)
        val dir = if (ringIndex % 2 == 0) 1f else -1f
        val spinMult = if (isCastFlaring) (1f + castBoost * 3.2f) else 1f
        val rotRad = Math.toRadians(((timeSec * 22f * spinMult * dir) + ringIndex * 43f).toDouble()).toFloat()

        val scale = if (isCastFlaring) (1f + castBoost * 0.08f) else 1f
        val rx = radiusX * scale
        val ry = radiusY * scale
        val aspect = (ry / rx).coerceIn(0.22f, 1f)

        // Refined, jewel-like tier colors matching official Douluo palette
        val neonCol = when (tier) {
            RingTier.TEN_YEAR -> Color(0xFFDDE8FF)
            RingTier.HUNDRED_YEAR -> Color(0xFFFFD84D)
            RingTier.THOUSAND_YEAR -> Color(0xFFE066FF)     // Vibrant magenta-violet like the reference!
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFF100C1C) // Sleek matte-ink black!
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFFFF3855)
            RingTier.MILLION_YEAR -> Color(0xFFFFCC33)
        }
        val coreCol = when (tier) {
            RingTier.TEN_THOUSAND_YEAR -> Color(0xFF0A0712)
            RingTier.THOUSAND_YEAR -> Color(0xFFFFD9FF)
            RingTier.HUNDRED_THOUSAND_YEAR -> Color(0xFFFFD1D9)
            else -> Color(0xFFFFFFFF)
        }

        val wireW = (rx * 0.022f).coerceIn(1.2f * density, 2.8f * density)
        val blend = if (isBlackRing) BlendMode.SrcOver else BlendMode.Plus

        // =========================================================================
        // LAYER 1: TIGHT CLEAN NEON HALO + CRISP THIN MAIN RING CORE
        // =========================================================================
        val ringRectTopLeft = Offset(center.x - rx, center.y - ry)
        val ringRectSize = Size(rx * 2f, ry * 2f)

        if (isBlackRing) {
            // Clean dark obsidian ink ring — subtle smoky shadow edge, ZERO neon noise!
            drawOval(
                color = Color(0x3805030A).copy(alpha = 0.40f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = wireW * 4.2f)
            )
            drawOval(
                color = neonCol.copy(alpha = 0.92f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = wireW * 1.45f)
            )
        } else {
            // Soft narrow outer aura strictly hugging the ring
            drawOval(
                color = neonCol.copy(alpha = (0.28f + castBoost * 0.25f) * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = wireW * 5.2f),
                blendMode = BlendMode.Plus
            )
            // Mid vivid glow
            drawOval(
                color = neonCol.copy(alpha = (0.68f + castBoost * 0.25f) * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = wireW * 2.2f),
                blendMode = BlendMode.Plus
            )
            // Razor-sharp bright inner filament
            drawOval(
                color = coreCol.copy(alpha = 0.96f * alphaScale),
                topLeft = ringRectTopLeft,
                size = ringRectSize,
                style = Stroke(width = wireW * 0.95f),
                blendMode = BlendMode.Plus
            )
        }

        // =========================================================================
        // LAYER 2: CRISP SERRATED SAWTOOTH GEAR / BLADE TEETH ON THE RING EDGE
        // =========================================================================
        val toothCount = tier.toothCount
        val toothPath = buildSerratedGearPath(
            center = center,
            outerRadiusX = rx * 1.035f,
            outerRadiusY = ry * 1.035f,
            toothDepthRatio = 0.085f,
            toothCount = toothCount,
            rotationRad = rotRad,
            sawtoothSkew = 0.30f * dir
        )
        if (isBlackRing) {
            drawPath(
                path = toothPath,
                color = neonCol.copy(alpha = 0.88f * alphaScale),
                style = Stroke(width = wireW * 1.15f, join = StrokeJoin.Miter)
            )
        } else {
            drawPath(
                path = toothPath,
                color = neonCol.copy(alpha = (0.48f + castBoost * 0.22f) * alphaScale),
                style = Stroke(width = wireW * 2.2f, join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
            drawPath(
                path = toothPath,
                color = coreCol.copy(alpha = 0.88f * alphaScale),
                style = Stroke(width = wireW * 0.85f, join = StrokeJoin.Miter),
                blendMode = BlendMode.Plus
            )
        }

        // Subtle delicate petal/blade barbs sweeping inward along the ring (matches reference!)
        if (isDetailed && rx > 24f * density) {
            val barbCount = (toothCount / 2).coerceIn(8, 16)
            val barbLen = rx * 0.062f
            val barbStroke = (wireW * 0.78f).coerceAtLeast(1.0f * density)
            val barbCol = if (isBlackRing) neonCol.copy(alpha = 0.85f * alphaScale) else coreCol.copy(alpha = 0.82f * alphaScale)
            for (b in 0 until barbCount) {
                val a = rotRad + (2.0 * PI * b / barbCount)
                val cosA = cos(a).toFloat()
                val sinA = sin(a).toFloat()
                val baseX = center.x + cosA * rx * 0.99f
                val baseY = center.y + sinA * ry * 0.99f
                // Tapered leaf-blade pointing slightly tangentially along spin direction
                val tangAngle = a + 0.28f * dir
                val tipX = baseX - cos(tangAngle).toFloat() * barbLen * 0.95f
                val tipY = baseY - sin(tangAngle).toFloat() * barbLen * 0.95f * aspect
                val sideX = baseX - cos(a - 0.14f * dir).toFloat() * barbLen * 0.50f
                val sideY = baseY - sin(a - 0.14f * dir).toFloat() * barbLen * 0.50f * aspect

                drawLine(barbCol, Offset(baseX, baseY), Offset(tipX, tipY), strokeWidth = barbStroke, cap = StrokeCap.Round, blendMode = blend)
                drawLine(neonCol.copy(alpha = 0.72f * alphaScale), Offset(baseX, baseY), Offset(sideX, sideY), strokeWidth = barbStroke * 0.85f, cap = StrokeCap.Round, blendMode = blend)
            }
        }

        // =========================================================================
        // LAYER 3: CLEAN FLOATING ANCIENT RUNES ORBITING OUTSIDE & INSIDE THE RING
        // =========================================================================
        if (isDetailed && rx > 28f * density) {
            val runeCount = 26
            val runeSize = (rx * 0.044f).coerceIn(2.6f * density, 6.2f * density)
            val runeStroke = (wireW * 0.62f).coerceIn(0.9f * density, 1.7f * density)
            val runeColor = if (isBlackRing) {
                Color(0xFF140F24).copy(alpha = 0.78f * alphaScale)
            } else {
                neonCol.copy(alpha = 0.78f * alphaScale)
            }
            val runeHiColor = if (isBlackRing) runeColor else coreCol.copy(alpha = 0.65f * alphaScale)

            // Outer orbiting rune circle (1.13x) + inner counter-drifting rune circle (0.85x)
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
                rx = rx * 0.84f,
                ry = ry * 0.84f,
                count = (runeCount * 3) / 4,
                rotationRad = -rotRad * 0.55f,
                glyphSize = runeSize * 0.82f,
                aspect = aspect,
                strokeW = runeStroke * 0.88f,
                color = runeColor.copy(alpha = runeColor.alpha * 0.75f),
                highlightColor = runeHiColor.copy(alpha = runeHiColor.alpha * 0.6f),
                blend = blend
            )
        }
    }

    /**
     * Draws clean, distinct geometric Douluo rune characters (+, T, F, L, <, E, Y, 7)
     * projected smoothly onto the 3D perspective ellipse plane.
     */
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

            // Tangent & radial unit vectors projected into ellipse space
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
                0 -> { // '+' rune
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, pLeft, pRight, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                1 -> { // 'T' rune
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, Offset(pTop.x - tx * 0.45f, pTop.y - ty * 0.45f), pTopR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                2 -> { // 'F' / 'E' rune
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, pTop, pTopR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(color, Offset(gx, gy), pRight, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                3 -> { // '<' chevron rune
                    drawLine(highlightColor, pTopR, pLeft, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(color, pLeft, pBotR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                4 -> { // 'L' / '7' rune
                    drawLine(color, pTop, pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, pBot, pBotR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
                else -> { // 'Y' forked rune
                    drawLine(color, Offset(gx, gy), pBot, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, Offset(gx, gy), Offset(pTop.x - tx * 0.42f, pTop.y - ty * 0.42f), strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                    drawLine(highlightColor, Offset(gx, gy), pTopR, strokeWidth = strokeW, cap = StrokeCap.Round, blendMode = blend)
                }
            }
        }
    }

    /**
     * Draws a clean, evenly spaced, pure-rotation stack of wide horizontal spirit rings encircling a character.
     * Supports BACK_HALF (behind character) and FRONT_HALF (in front of character) 3D layering.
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
        rings.forEachIndexed { idx, ring ->
            if (idx in shatteredSlots) return@forEachIndexed
            val t = if (count == 1) 0.5f else idx.toFloat() / (count - 1).toFloat()
            val isFlaring = (idx == activeCastRingIndex && castProgress > 0.01f)

            // Clean, stable horizontal planes — ZERO vertical bobbing!
            val yPos = baseCenter.y - (t * totalStackHeight)
            // Subtle widening as rings ascend (gentle, balanced elegance like the screenshot!)
            val rx = minRadiusX + (maxRadiusX - minRadiusX) * t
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
    }
}

/**
 * Compact spinning serrated gear badge used inside Spirit Skill buttons and Ring Slots.
 */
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
        val r = (size.minDimension * 0.39f).coerceAtLeast(8f)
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

/**
 * Clean, high-aesthetic Spirit Ring Preview Canvas matching the Douluo Spirit Ring Preview UI:
 * - Refined twilight indigo-slate atmospheric backdrop (makes both luminous rings & ink-black 10k rings pop!)
 * - Wide, flat, cleanly spaced rotating serrated rune rings encircling the hero's lower/mid body
 * - Subtle starlight motes only (zero chaotic background beams or visual clutter!)
 */
@Composable
fun SerratedGearShowcaseCanvas(
    rings: List<SpiritRing>,
    modifier: Modifier = Modifier,
    highlightIndex: Int = -1,
    concentricMode: Boolean = false,
    showFlankSatellites: Boolean = false,
    heroElement: ElementType? = null,
    heroSpriteKey: String? = null,
    isHeroEvolved: Boolean = false
) {
    val engine = remember { HighFpsParticleEngine() }
    val frameNanos = remember { mutableLongStateOf(0L) }
    val elapsedSec = remember { mutableFloatStateOf(0f) }
    val canvasSize = remember { mutableStateOf(Size(800f, 600f)) }

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        var emitAcc = 0f
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                last = now
                elapsedSec.floatValue += dt
                engine.update(dt)

                // Subtle refined star-mote particles drifting gently off the rings at high FPS
                emitAcc += dt
                if (rings.isNotEmpty() && emitAcc >= 0.045f) {
                    emitAcc = 0f
                    val sz = canvasSize.value
                    val c = Offset(sz.width / 2f, sz.height * (if (concentricMode) 0.50f else 0.72f))
                    val sample = rings[Random.nextInt(rings.size)]
                    if (sample.tier != RingTier.TEN_THOUSAND_YEAR) {
                        engine.emitAmbientRingSpark(
                            heroFoot = c,
                            radiusX = sz.width * 0.30f,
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

        // Clean atmospheric twilight indigo-blue studio backdrop (like the reference preview screen!)
        // Gives effortless high contrast for BOTH glowing rings AND pure matte-black 10,000-yr rings!
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1F274B), Color(0xFF283463), Color(0xFF1D264A))
            )
        )
        // Soft subtle radial studio spotlight behind the rings
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x336C85D6), Color.Transparent),
                center = Offset(cx, h * 0.58f),
                radius = w * 0.58f
            ),
            radius = w * 0.58f,
            center = Offset(cx, h * 0.58f)
        )

        if (concentricMode) {
            val maxR = size.minDimension * 0.39f
            val count = rings.size.coerceAtLeast(1)
            rings.forEachIndexed { idx, ring ->
                val frac = if (count == 1) 0.84f else (0.42f + (idx.toFloat() / (count - 1)) * 0.58f)
                val r = maxR * frac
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
            val minRx = w * 0.25f
            val maxRx = w * 0.36f
            val totalH = h * (if (hasHero) 0.34f else 0.46f)
            val stackBase = Offset(cx, h * (if (hasHero) 0.80f else 0.76f))

            if (hasHero) {
                val heroPx = (h * 0.029f).coerceIn(2.0f * density, 4.6f * density)
                val heroCenter = Offset(cx, h * 0.47f)

                // Pass A: Martial Soul emblem + BACK half of rings behind hero's legs/body
                with(PixelSprites) {
                    drawMartialSoulPhantom(
                        center = Offset(cx - heroPx * 13f, heroCenter.y - heroPx * 7f),
                        pixelSize = heroPx * 0.82f,
                        spriteKey = heroSpriteKey!!,
                        element = heroElement!!,
                        alpha = 0.90f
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
                // Pass B: Poised 24x24 Shaded Hero standing cleanly above & within the rings
                val capeAlt = (kotlin.math.floor(timeSec * 2.4f).toInt() % 2) == 1
                with(PixelSprites) {
                    drawHeroSprite(
                        center = heroCenter,
                        pixelSize = heroPx,
                        element = heroElement!!,
                        isEvolved = isHeroEvolved,
                        capeFrameAlt = capeAlt
                    )
                }
                // Pass C: FRONT half of rings gliding cleanly across the front of hero's legs/waist!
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
