package com.example.ui.vfx

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.FloatingNumberEvent
import com.example.engine.VfxBurstEvent
import com.example.model.*
import com.example.ui.components.HeroLiveStatusHud
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-Contrast, High-Framerate (60-120 FPS) Pixel Battle Stage (v9.0):
 * - 7 unique chapter-specific pixel parallax backdrops across all Douluo regions
 * - Stone-tiled arena floor with projected ring-aura ground lighting
 * - True 3D Spirit Ring Encirclement (BACK_HALF soft behind hero -> 32x32 Hero -> FRONT_HALF crisp)
 * - 4-frame Hero + 2-frame Enemy animations + 2-layer lunge afterimages + pixel status overlays
 * - Staggered, dark-outlined FloatingDamagePopups
 */
@Composable
fun PixelBattleStage(
    player: PlayerState,
    enemy: CombatEnemy,
    stageIndex: Int,
    shatteredSlots: Set<Int>,
    latestVfx: VfxBurstEvent?,
    floatingNumbers: List<FloatingNumberEvent>,
    talents: ReincarnationTalents = ReincarnationTalents(),
    shatterBuffTurns: Int = 0,
    modifier: Modifier = Modifier
) {
    val engine = remember { HighFpsParticleEngine() }
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }
    val currentPlayer by rememberUpdatedState(player)

    val frameTick = remember { mutableLongStateOf(0L) }
    val elapsedSec = remember { mutableFloatStateOf(0f) }
    val fpsDisplay = remember { mutableIntStateOf(60) }
    val lastCanvasSize = remember { mutableStateOf(Size(800f, 420f)) }

    LaunchedEffect(Unit) {
        var lastNanos = withFrameNanos { it }
        var fpsFrames = 0
        var fpsAccum = 0f
        var ambientAccum = 0f

        while (true) {
            withFrameNanos { now ->
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = now
                elapsedSec.floatValue += dt
                engine.update(dt)

                ambientAccum += dt
                val activeRings = currentPlayer.activeRings
                if (activeRings.isNotEmpty() && ambientAccum >= 0.055f) {
                    ambientAccum = 0f
                    val sz = lastCanvasSize.value
                    val heroOrbit = Offset(sz.width * 0.27f, sz.height * 0.66f)
                    val sampleRing = activeRings[Random.nextInt(activeRings.size)]
                    if (sampleRing.tier != RingTier.TEN_THOUSAND_YEAR) {
                        engine.emitAmbientRingSpark(
                            heroFoot = heroOrbit,
                            radiusX = sz.width * 0.16f * sampleRing.tier.visualScale,
                            tier = sampleRing.tier,
                            element = sampleRing.element
                        )
                    }
                }

                fpsFrames++
                fpsAccum += dt
                if (fpsAccum >= 0.5f) {
                    fpsDisplay.intValue = (fpsFrames / fpsAccum).toInt().coerceIn(30, 120)
                    fpsFrames = 0
                    fpsAccum = 0f
                }
                frameTick.longValue = now
            }
        }
    }

    LaunchedEffect(latestVfx?.id) {
        val evt = latestVfx ?: return@LaunchedEffect
        val sz = lastCanvasSize.value
        val heroCenter = Offset(sz.width * 0.27f, sz.height * 0.56f)
        val enemyCenter = Offset(sz.width * 0.74f, sz.height * 0.54f)
        engine.triggerEvent(evt, heroCenter, enemyCenter)
    }

    val stageShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(stageShape)
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(listOf(DungeonGold.copy(alpha = 0.88f), DungeonBorderDim.copy(alpha = 0.65f))),
                shape = stageShape
            )
            .background(Color(0xFF141B36))
            .semantics { contentDescription = "像素战斗舞台与环绕人物的锯齿符文魂环高帧率粒子特效" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
            val unusedTick = frameTick.longValue
            if (unusedTick < 0L) return@Canvas
            lastCanvasSize.value = size
            engine.scaleFactor = density / 2.2f

            val time = elapsedSec.floatValue
            val w = size.width
            val h = size.height
            val floorY = h * 0.70f

            // Stepped pixel screen shake on heavy impact
            val shakeX = if (engine.shakeTimer > 0f) {
                floor(((Random.nextFloat() - 0.5f) * 2f * engine.shakeMagnitude) / 3f) * 3f
            } else 0f
            val shakeY = if (engine.shakeTimer > 0f) {
                floor(((Random.nextFloat() - 0.5f) * 2f * engine.shakeMagnitude) / 3f) * 3f
            } else 0f

            // 1. Chapter-Specific Parallax Pixel Stage Backdrop
            drawChapterBackdrop(stageIndex.coerceIn(0, 6), w, h, floorY, time)

            // Poised character coordinates + attack lunge arc
            val heroLungeT = (engine.heroLungeTimer / 0.26f).coerceIn(0f, 1f)
            val heroLungeX = if (engine.heroLungeTimer > 0f) {
                sin(heroLungeT * PI).toFloat() * (w * 0.13f)
            } else 0f
            val enemyLungeT = (engine.enemyLungeTimer / 0.25f).coerceIn(0f, 1f)
            val enemyLungeX = if (engine.enemyLungeTimer > 0f) {
                -sin(enemyLungeT * PI).toFloat() * (w * 0.13f)
            } else 0f

            val heroBaseX = w * 0.27f + shakeX
            val heroX = heroBaseX + heroLungeX
            val heroFootY = h * 0.78f + shakeY
            val heroCenterY = h * 0.54f + shakeY

            val enemyX = w * 0.74f + enemyLungeX + shakeX
            val enemyFootY = h * 0.77f + shakeY
            val enemyCenterY = h * 0.53f + shakeY

            val heroPx = (h * 0.0205f).coerceIn(1.8f * density, 4.2f * density)
            val enemyPx = heroPx * (if (enemy.template.isBoss) 1.24f else 1.06f)

            val castProgress = if (engine.castRingTimer > 0f) {
                1f - (engine.castRingTimer / engine.castRingDuration)
            } else 0f
            val ringBaseY = heroCenterY + heroPx * 10.2f
            val ringSpanH = heroPx * 11.2f
            val minRingRx = w * 0.128f
            val maxRingRx = w * (if (player.activeRings.size >= 4) 0.175f else 0.155f)

            val enemyTier = RingTier.fromYears(enemy.ringYears)
            val enemyRx = w * (if (enemy.template.isBoss) 0.155f else 0.132f) * enemyTier.visualScale.coerceAtMost(1.26f)
            val enemyRingCenter = Offset(enemyX, enemyCenterY + enemyPx * 8.5f)

            // Grounded shadow + projected ring/soul light on floor under Hero & Enemy
            val auraLightCol = player.activeRings.maxByOrNull { it.years }?.tier?.glowColor ?: soul.element.glowColor
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(auraLightCol.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(heroX, heroFootY + 1.dp.toPx()),
                    radius = heroPx * 13.5f
                ),
                topLeft = Offset(heroX - heroPx * 13.5f, heroFootY - 7.dp.toPx()),
                size = Size(heroPx * 27f, 16.dp.toPx()),
                blendMode = BlendMode.Plus
            )
            drawOval(
                color = Color(0x48050712),
                topLeft = Offset(heroX - heroPx * 9f, heroFootY - 4.dp.toPx()),
                size = Size(heroPx * 18f, 10.dp.toPx())
            )
            drawOval(
                color = Color(0x48050712),
                topLeft = Offset(enemyX - enemyPx * 9.5f, enemyFootY - 4.dp.toPx()),
                size = Size(enemyPx * 19f, 10.dp.toPx())
            )

            // 2. PASS A — Martial Soul Phantom + BACK HALF of Spirit Rings
            with(PixelSprites) {
                drawMartialSoulPhantom(
                    center = Offset(heroX - heroPx * 13.2f, heroCenterY - heroPx * 6.5f),
                    pixelSize = heroPx * 0.90f,
                    spriteKey = soul.spriteKey,
                    element = soul.element,
                    alpha = 0.92f,
                    soulId = soul.id,
                    isEvolved = player.isEvolved,
                    animPhase = time * 0.45f
                )
            }

            with(SerratedGearRenderer) {
                drawRingStack(
                    rings = player.activeRings,
                    baseCenter = Offset(heroX, ringBaseY),
                    minRadiusX = minRingRx,
                    maxRadiusX = maxRingRx,
                    tiltY = 0.27f,
                    totalStackHeight = ringSpanH,
                    timeSec = time,
                    activeCastRingIndex = engine.activeCastRingIndex,
                    castProgress = castProgress,
                    shatteredSlots = shatteredSlots,
                    pass = RingPass.BACK_HALF
                )
                drawSerratedSpiritRing(
                    center = enemyRingCenter,
                    radiusX = enemyRx,
                    radiusY = enemyRx * 0.27f,
                    tier = enemyTier,
                    element = enemy.template.element,
                    timeSec = time * 0.9f,
                    ringIndex = 1,
                    alphaScale = if (enemy.template.isBoss) 0.95f else 0.78f,
                    pass = RingPass.BACK_HALF
                )
            }

            // 3. PASS B — 2-layer Lunge Afterimages + 32x32 4-frame Hero + 24x24 2-frame Enemy
            val heroFrameIdx = floor(time * 4.5f).toInt() % 4
            val enemyFrameIdx = floor(time * 2.8f).toInt() % 2

            with(PixelSprites) {
                if (engine.heroLungeTimer > 0.04f && heroLungeX > 4f) {
                    drawHeroSprite(
                        center = Offset(heroX - heroLungeX * 0.58f, heroCenterY),
                        pixelSize = heroPx,
                        element = soul.element,
                        isEvolved = player.isEvolved,
                        frameIndex = heroFrameIdx,
                        alpha = 0.24f
                    )
                    drawHeroSprite(
                        center = Offset(heroX - heroLungeX * 0.30f, heroCenterY),
                        pixelSize = heroPx,
                        element = soul.element,
                        isEvolved = player.isEvolved,
                        frameIndex = heroFrameIdx,
                        alpha = 0.42f
                    )
                }

                drawHeroSprite(
                    center = Offset(heroX, heroCenterY),
                    pixelSize = heroPx,
                    element = soul.element,
                    isEvolved = player.isEvolved,
                    hitFlashWhite = engine.heroHitFlashTimer > 0f,
                    frameIndex = heroFrameIdx,
                    hasShield = player.shield > 0,
                    animPhase = time * 0.6f
                )

                drawEnemySprite(
                    center = Offset(enemyX, enemyCenterY),
                    pixelSize = enemyPx,
                    spriteKey = enemy.template.spriteKey,
                    element = enemy.template.element,
                    hitFlashWhite = engine.enemyHitFlashTimer > 0f,
                    isFrozen = enemy.status.frozenTurns > 0,
                    frameIndex = enemyFrameIdx,
                    isStunned = enemy.status.stunnedTurns > 0,
                    isRooted = enemy.status.rootedTurns > 0,
                    isBurning = enemy.status.burnStacks > 0,
                    isPoisoned = enemy.status.poisonStacks > 0,
                    isEnraged = enemy.isEnraged,
                    hasShield = enemy.shield > 0,
                    animPhase = time * 0.6f
                )
            }

            // 4. PASS C — FRONT HALF of Spirit Rings sweeping smoothly across character waists
            with(SerratedGearRenderer) {
                drawRingStack(
                    rings = player.activeRings,
                    baseCenter = Offset(heroX, ringBaseY),
                    minRadiusX = minRingRx,
                    maxRadiusX = maxRingRx,
                    tiltY = 0.27f,
                    totalStackHeight = ringSpanH,
                    timeSec = time,
                    activeCastRingIndex = engine.activeCastRingIndex,
                    castProgress = castProgress,
                    shatteredSlots = shatteredSlots,
                    pass = RingPass.FRONT_HALF
                )
                drawSerratedSpiritRing(
                    center = enemyRingCenter,
                    radiusX = enemyRx,
                    radiusY = enemyRx * 0.27f,
                    tier = enemyTier,
                    element = enemy.template.element,
                    timeSec = time * 0.9f,
                    ringIndex = 1,
                    alphaScale = if (enemy.template.isBoss) 0.95f else 0.78f,
                    pass = RingPass.FRONT_HALF
                )
            }

            // 5. PASS D — High-FPS Additive Particles, Lightning & Slashes
            with(engine) {
                renderOverlay()
            }
        }

        // Floating Pixel Damage & Status Popups with staggered vertical lanes
        floatingNumbers.forEach { pop ->
            val lane = ((pop.id % 3L).toInt() + 3) % 3
            val laneTop = (74 + lane * 26).dp
            val laneSidePad = (36 + (if (lane == 1) 18 else 0)).dp
            FloatingDamagePopup(
                event = pop,
                modifier = Modifier
                    .align(if (pop.isOnEnemy) Alignment.TopEnd else Alignment.TopStart)
                    .padding(
                        top = laneTop,
                        start = if (!pop.isOnEnemy) laneSidePad else 0.dp,
                        end = if (pop.isOnEnemy) laneSidePad else 0.dp
                    )
            )
        }

        // Top-left Synchronized Real-Time Protagonist Status & Live Spirit Ring Configuration HUD
        HeroLiveStatusHud(
            player = player,
            talents = talents,
            shatteredSlots = shatteredSlots,
            shatterBuffTurns = shatterBuffTurns,
            compact = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(7.dp)
                .widthIn(max = 250.dp)
        )

        // Top-right Live FPS & Particle Counter Telemetry Pill
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xC80A0F24))
                .border(1.dp, DungeonGold.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${fpsDisplay.intValue}FPS",
                color = HpGreen,
                fontSize = 9.sp,
                fontFamily = PixelDisplayFont
            )
            Text(
                text = "P:${engine.activeParticleCount}",
                color = DungeonGoldBright,
                fontSize = 9.sp,
                fontFamily = PixelDisplayFont
            )
        }
    }
}

private fun DrawScope.drawChapterBackdrop(
    chapter: Int,
    w: Float,
    h: Float,
    floorY: Float,
    time: Float
) {
    val skyTop: Color
    val skyMid: Color
    val floorTop: Color
    val floorBot: Color
    val trimCol: Color

    when (chapter) {
        0 -> { // Ch1: Notting Forest edge
            skyTop = Color(0xFF10202C)
            skyMid = Color(0xFF1B3344)
            floorTop = Color(0xFF1A2838)
            floorBot = Color(0xFF101824)
            trimCol = Color(0xFF4F8E6E)
        }
        1 -> { // Ch2: Soto Grand Arena Alley
            skyTop = Color(0xFF191938)
            skyMid = Color(0xFF282756)
            floorTop = Color(0xFF222346)
            floorBot = Color(0xFF141530)
            trimCol = Color(0xFFE0A84B)
        }
        2 -> { // Ch3: Star Dou Outskirts
            skyTop = Color(0xFF11203B)
            skyMid = Color(0xFF1B3554)
            floorTop = Color(0xFF182A44)
            floorBot = Color(0xFF0E192D)
            trimCol = Color(0xFF66B288)
        }
        3 -> { // Ch4: Ice-Fire Well & Far North
            skyTop = Color(0xFF122346)
            skyMid = Color(0xFF1E3660)
            floorTop = Color(0xFF1B2B4B)
            floorBot = Color(0xFF111A33)
            trimCol = Color(0xFF6CD6F0)
        }
        4 -> { // Ch5: Slaughter City Hell Road
            skyTop = Color(0xFF261028)
            skyMid = Color(0xFF3E1838)
            floorTop = Color(0xFF29142B)
            floorBot = Color(0xFF160B1A)
            trimCol = Color(0xFFD64566)
        }
        5 -> { // Ch6: Lake of Life
            skyTop = Color(0xFF0F2636)
            skyMid = Color(0xFF183D50)
            floorTop = Color(0xFF153445)
            floorBot = Color(0xFF0C1E2B)
            trimCol = Color(0xFF56E0B8)
        }
        else -> { // Ch7: Sea God Island Tide Sanctuary
            skyTop = Color(0xFF10214B)
            skyMid = Color(0xFF1C3A76)
            floorTop = Color(0xFF1A3163)
            floorBot = Color(0xFF0E1C3D)
            trimCol = Color(0xFFFFD866)
        }
    }

    drawRect(brush = Brush.verticalGradient(listOf(skyTop, skyMid, skyTop)))

    // Distant twilight crescent/halo or moon element
    when (chapter) {
        0, 2 -> {
            // Forest ancient tree trunks & canopy silhouettes + leaf shafts
            for (t in 0..4) {
                val tx = w * (0.04f + t * 0.22f)
                val tw = w * 0.065f
                drawRect(Color(0x2808121B), topLeft = Offset(tx, 0f), size = Size(tw, floorY))
                drawRect(Color(0x185CE092), topLeft = Offset(tx - w * 0.04f, 0f), size = Size(tw * 2.2f, h * 0.14f))
            }
            // Firefly motes drifting in forest air
            for (m in 0..5) {
                val mx = w * (0.12f + m * 0.16f) + sin(time * 1.1f + m) * 14f
                val my = floorY * (0.35f + 0.12f * (m % 3)) + cos(time * 0.9f + m) * 8f
                drawRect(Color(0x99B3FFC2), topLeft = Offset(mx, my), size = Size(3f, 3f), blendMode = BlendMode.Plus)
            }
        }
        1 -> {
            // Soto rooftops & warm swaying alley lanterns
            for (b in 0..5) {
                val bx = w * (b * 0.17f)
                val bh = floorY * (0.42f + (b % 2) * 0.16f)
                drawRect(Color(0x380B0D22), topLeft = Offset(bx, floorY - bh), size = Size(w * 0.15f, bh))
                val lx = bx + w * 0.07f + sin(time * 1.8f + b) * 3f
                val ly = floorY - bh + h * 0.06f
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x55FFBE55), Color.Transparent), Offset(lx, ly), 26f),
                    radius = 26f, center = Offset(lx, ly), blendMode = BlendMode.Plus
                )
                drawRect(Color(0xFFFFCA66), topLeft = Offset(lx - 3f, ly - 4f), size = Size(6f, 8f))
            }
        }
        3 -> {
            // Ice & Fire Yin-Yang Well dual-aura split!
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x385CE6FF), Color.Transparent), Offset(w * 0.24f, floorY * 0.55f), w * 0.34f),
                radius = w * 0.34f, center = Offset(w * 0.24f, floorY * 0.55f), blendMode = BlendMode.Plus
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x38FF6E38), Color.Transparent), Offset(w * 0.76f, floorY * 0.55f), w * 0.34f),
                radius = w * 0.34f, center = Offset(w * 0.76f, floorY * 0.55f), blendMode = BlendMode.Plus
            )
            // Crystal spire left & volcanic crag right
            drawRect(Color(0x308AEBFF), topLeft = Offset(w * 0.08f, floorY * 0.36f), size = Size(w * 0.05f, floorY * 0.64f))
            drawRect(Color(0x30FF7D4D), topLeft = Offset(w * 0.87f, floorY * 0.32f), size = Size(w * 0.06f, floorY * 0.68f))
        }
        4 -> {
            // Slaughter City blood moon & gothic crimson spires
            drawCircle(Color(0x45FF2A4D), radius = h * 0.14f, center = Offset(w * 0.52f, h * 0.26f))
            for (s in 0..5) {
                val sx = w * (0.05f + s * 0.18f)
                val sh = floorY * (0.50f + (s % 2) * 0.20f)
                drawRect(Color(0x4509040C), topLeft = Offset(sx, floorY - sh), size = Size(w * 0.06f, sh))
                drawRect(Color(0x66FF3855), topLeft = Offset(sx + w * 0.02f, floorY - sh - 6f), size = Size(4f, 6f))
            }
        }
        5 -> {
            // Lake of Life jade aura columns & drifting vitality motes
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, Color(0x2847E0B8), Color.Transparent)),
                topLeft = Offset(0f, floorY * 0.62f),
                size = Size(w, floorY * 0.38f),
                blendMode = BlendMode.Plus
            )
            for (l in 0..4) {
                val lx = w * (0.08f + l * 0.21f)
                drawRect(Color(0x2080FFE0), topLeft = Offset(lx, 0f), size = Size(w * 0.045f, floorY))
            }
        }
        else -> {
            // Sea God Island marble temple colonnade & golden sun-halo
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x44FFD859), Color.Transparent), Offset(w * 0.5f, floorY * 0.42f), w * 0.36f),
                radius = w * 0.36f, center = Offset(w * 0.5f, floorY * 0.42f), blendMode = BlendMode.Plus
            )
            for (c in 0..4) {
                val cx = w * (0.07f + c * 0.21f)
                drawRect(Color(0x1EFFFFFF), topLeft = Offset(cx, 0f), size = Size(w * 0.058f, floorY))
                drawRect(Color(0x28FFE082), topLeft = Offset(cx, floorY - 6f), size = Size(w * 0.058f, 6f))
            }
        }
    }

    // Horizon pixel ocean/mist shimmer or arena stone trim
    drawRect(
        brush = Brush.verticalGradient(colors = listOf(floorTop, floorBot), startY = floorY, endY = h),
        topLeft = Offset(0f, floorY),
        size = Size(w, h - floorY)
    )
    drawRect(
        color = trimCol.copy(alpha = 0.62f),
        topLeft = Offset(0f, floorY),
        size = Size(w, 1.5.dp.toPx())
    )

    // Stone-tiled pixel arena floor perspective ribs & horizontal stone seams
    for (i in 1..7) {
        val xTop = w * (i / 8f)
        val xBot = w * 0.5f + (xTop - w * 0.5f) * 1.48f
        drawLine(
            color = Color(0x18FFFFFF),
            start = Offset(xTop, floorY),
            end = Offset(xBot, h),
            strokeWidth = 1.dp.toPx()
        )
    }
    for (r in 1..2) {
        val ry = floorY + (h - floorY) * (r * 0.35f)
        drawLine(
            color = Color(0x12FFFFFF),
            start = Offset(0f, ry),
            end = Offset(w, ry),
            strokeWidth = 1.dp.toPx()
        )
    }
}

@Composable
private fun FloatingDamagePopup(
    event: FloatingNumberEvent,
    modifier: Modifier = Modifier
) {
    var visible by remember(event.id) { mutableStateOf(true) }
    var yOffset by remember(event.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(event.id) {
        val steps = 20
        for (i in 0 until steps) {
            yOffset = -i * 2.2f
            delay(32L)
        }
        visible = false
    }

    if (visible) {
        Text(
            text = event.text,
            style = TextStyle(
                color = Color(event.colorHex),
                fontSize = if (event.isCrit) 18.sp else 14.sp,
                fontFamily = if (event.isCrit) PixelDisplayFont else PixelMonoFont,
                fontWeight = FontWeight.ExtraBold,
                shadow = Shadow(
                    color = Color(0xFF040610),
                    offset = Offset(2f, 2f),
                    blurRadius = 3f
                )
            ),
            modifier = modifier.offset(y = yOffset.dp)
        )
    }
}
