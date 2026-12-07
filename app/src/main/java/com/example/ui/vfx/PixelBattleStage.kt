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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.engine.FloatingNumberEvent
import com.example.engine.VfxBurstEvent
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-Contrast, High-Framerate (60-120 FPS) Pixel Battle Stage:
 * - Atmospheric deep-contrast gothic dungeon hall with luminous floor reflections
 * - True 3D Spirit Ring Encirclement: BACK_HALF of every serrated rune-gear ring renders BEHIND the hero's body,
 *   24x24 shaded Soul Master stands poised in the center, and FRONT_HALF sweeps cleanly IN FRONT of the hero!
 * - Pure rotation ONLY (zero distracting vertical bobbing on rings or sprites!)
 * - Zero-allocation additive particle, lightning chain, slash beam, and shockwave engine
 */
@Composable
fun PixelBattleStage(
    player: PlayerState,
    enemy: CombatEnemy,
    stageIndex: Int,
    shatteredSlots: Set<Int>,
    latestVfx: VfxBurstEvent?,
    floatingNumbers: List<FloatingNumberEvent>,
    modifier: Modifier = Modifier
) {
    val engine = remember { HighFpsParticleEngine() }
    val soul = remember(player.activeSoulId) { GameData.soulById(player.activeSoulId) }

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

                // Subtle luminous ambient sparks drifting from the hero's encircling rings (calm idle, zero clutter)
                ambientAccum += dt
                val activeRings = player.activeRings
                if (activeRings.isNotEmpty() && ambientAccum >= 0.055f) {
                    ambientAccum = 0f
                    val sz = lastCanvasSize.value
                    val heroOrbit = Offset(sz.width * 0.27f, sz.height * 0.66f)
                    val sampleRing = activeRings[Random.nextInt(activeRings.size)]
                    if (sampleRing.tier != RingTier.TEN_THOUSAND_YEAR) {
                        engine.emitAmbientRingSpark(
                            heroFoot = heroOrbit,
                            radiusX = sz.width * 0.16f,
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

    // Refined twilight atmospheric palettes across all 7 chapters — cleanly lifted for high contrast!
    val stageTop = remember(stageIndex) {
        when (stageIndex) {
            0 -> Color(0xFF172736) // Ch1: Notting Forest twilight slate-teal
            1 -> Color(0xFF232242) // Ch2: Soto Grand Arena midnight indigo-violet
            2 -> Color(0xFF1A2A48) // Ch3: Star Dou Outskirts twilight slate-blue
            3 -> Color(0xFF162C50) // Ch4: Ice-Fire Well glacial indigo
            4 -> Color(0xFF301B36) // Ch5: Slaughter City dusk crimson-plum
            5 -> Color(0xFF152E42) // Ch6: Lake of Life emerald-twilight
            else -> Color(0xFF192754) // Ch7: Sea God Island / God Realm celestial twilight
        }
    }
    val stageMid = remember(stageIndex) {
        when (stageIndex) {
            0 -> Color(0xFF21374B)
            1 -> Color(0xFF302E5C)
            2 -> Color(0xFF253A63)
            3 -> Color(0xFF203F6E)
            4 -> Color(0xFF42234B)
            5 -> Color(0xFF1F445E)
            else -> Color(0xFF243975)
        }
    }

    val stageShape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(stageShape)
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(listOf(DungeonGold.copy(alpha = 0.85f), DungeonBorderDim.copy(alpha = 0.5f))),
                shape = stageShape
            )
            .background(Color(0xFF18203E))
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

            // Stepped pixel screen shake on heavy impact
            val shakeX = if (engine.shakeTimer > 0f) {
                floor(((Random.nextFloat() - 0.5f) * 2f * engine.shakeMagnitude) / 3f) * 3f
            } else 0f
            val shakeY = if (engine.shakeTimer > 0f) {
                floor(((Random.nextFloat() - 0.5f) * 2f * engine.shakeMagnitude) / 3f) * 3f
            } else 0f

            // =========================================================================
            // 1. CLEAN ATMOSPHERIC TWILIGHT ARENA BACKDROP (HIGH CONTRAST FOR ALL RINGS!)
            // =========================================================================
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(stageTop, stageMid, stageTop)
                )
            )

            val floorY = h * 0.70f
            // Soft architectural silhouette pillars in deep background (low contrast, clean depth)
            val pillarW = w * 0.065f
            for (p in 0..4) {
                val px = w * (0.06f + p * 0.22f)
                drawRect(
                    color = Color(0x10FFFFFF),
                    topLeft = Offset(px, 0f),
                    size = Size(pillarW, floorY)
                )
                drawRect(
                    color = Color(0x16000000),
                    topLeft = Offset(px + pillarW * 0.65f, 0f),
                    size = Size(pillarW * 0.35f, floorY)
                )
            }

            // Sleek twilight slate arena floor + thin horizon trim
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF1E284D), Color(0xFF141B36)),
                    startY = floorY,
                    endY = h
                ),
                topLeft = Offset(0f, floorY),
                size = Size(w, h - floorY)
            )
            drawRect(
                color = DungeonGoldDeep.copy(alpha = 0.65f),
                topLeft = Offset(0f, floorY),
                size = Size(w, 1.5.dp.toPx())
            )

            // Subtle floor perspective guide lines
            for (i in 1..7) {
                val xTop = w * (i / 8f)
                val xBot = w * 0.5f + (xTop - w * 0.5f) * 1.48f
                drawLine(
                    color = Color(0x14FFFFFF),
                    start = Offset(xTop, floorY),
                    end = Offset(xBot, h),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Poised character coordinates (ZERO vertical bobbing; only brief horizontal attack lunge!)
            val heroLungeX = if (engine.heroLungeTimer > 0f) {
                sin((engine.heroLungeTimer / 0.26f).coerceIn(0f, 1f) * Math.PI).toFloat() * (w * 0.13f)
            } else 0f
            val enemyLungeX = if (engine.enemyLungeTimer > 0f) {
                -sin((engine.enemyLungeTimer / 0.25f).coerceIn(0f, 1f) * Math.PI).toFloat() * (w * 0.13f)
            } else 0f

            val heroX = w * 0.27f + heroLungeX + shakeX
            val heroFootY = h * 0.78f + shakeY
            val heroCenterY = h * 0.54f + shakeY

            val enemyX = w * 0.74f + enemyLungeX + shakeX
            val enemyFootY = h * 0.77f + shakeY
            val enemyCenterY = h * 0.53f + shakeY

            // Properly sized 24x24 pixel sprites scaling cleanly with canvas height
            val heroPx = (h * 0.0205f).coerceIn(1.8f * density, 4.2f * density)
            val enemyPx = heroPx * (if (enemy.template.isBoss) 1.24f else 1.06f)

            // Hero & Enemy ring stack geometry — wide, flat horizontal rings encircling shins/knees/waist!
            // Leaves the hero's head, face, and upper torso completely crisp & unobstructed!
            val castProgress = if (engine.castRingTimer > 0f) {
                1f - (engine.castRingTimer / engine.castRingDuration)
            } else 0f
            val ringBaseY = heroCenterY + heroPx * 10.2f
            val ringSpanH = heroPx * 10.5f
            val minRingRx = w * 0.145f
            val maxRingRx = w * (if (player.activeRings.size >= 4) 0.205f else 0.175f)

            val enemyTier = RingTier.fromYears(enemy.ringYears)
            val enemyRx = w * (if (enemy.template.isBoss) 0.18f else 0.145f)
            val enemyRingCenter = Offset(enemyX, enemyCenterY + enemyPx * 8.5f)

            // Subtle grounded shadow under feet (clean, zero loud neon floor clutter)
            drawOval(
                color = Color(0x40050712),
                topLeft = Offset(heroX - heroPx * 9f, heroFootY - 4.dp.toPx()),
                size = Size(heroPx * 18f, 10.dp.toPx())
            )
            drawOval(
                color = Color(0x40050712),
                topLeft = Offset(enemyX - enemyPx * 9f, enemyFootY - 4.dp.toPx()),
                size = Size(enemyPx * 18f, 10.dp.toPx())
            )

            // =========================================================================
            // 2. PASS A — FLOATING MARTIAL SOUL WEAPON + BACK HALF OF ALL SPIRIT RINGS
            //    (Occluded naturally BEHIND the character's and enemy's silhouettes!)
            // =========================================================================
            with(PixelSprites) {
                drawMartialSoulPhantom(
                    center = Offset(heroX - heroPx * 13f, heroCenterY - heroPx * 6.5f),
                    pixelSize = heroPx * 0.90f,
                    spriteKey = soul.spriteKey,
                    element = soul.element,
                    alpha = 0.92f
                )
            }

            with(SerratedGearRenderer) {
                // Hero's encircling rings — BACK HALF (behind legs/body)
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
                // Enemy's encircling ring — BACK HALF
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

            // =========================================================================
            // 3. PASS B — CRISP 24x24 SHADED HERO & ENEMY SPRITES (IN THE MIDDLE!)
            // =========================================================================
            val capeAlt = (floor(time * 2.6f).toInt() % 2) == 1
            with(PixelSprites) {
                drawHeroSprite(
                    center = Offset(heroX, heroCenterY),
                    pixelSize = heroPx,
                    element = soul.element,
                    isEvolved = player.isEvolved,
                    capeFrameAlt = capeAlt,
                    hitFlashWhite = engine.heroHitFlashTimer > 0f
                )
                drawEnemySprite(
                    center = Offset(enemyX, enemyCenterY),
                    pixelSize = enemyPx,
                    spriteKey = enemy.template.spriteKey,
                    element = enemy.template.element,
                    hitFlashWhite = engine.enemyHitFlashTimer > 0f,
                    isFrozen = enemy.status.frozenTurns > 0
                )
            }

            // =========================================================================
            // 4. PASS C — FRONT HALF OF ALL SPIRIT RINGS SWEEPING IN FRONT OF LEGS/WAIST!
            //    (Creates unmistakable 3D encirclement floating cleanly around the character!)
            // =========================================================================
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

            // =========================================================================
            // 5. PASS D — HIGH-FPS ADDITIVE PARTICLE, LIGHTNING & SLASH OVERLAY
            // =========================================================================
            with(engine) {
                renderOverlay()
            }
        }

        // Floating Pixel Damage & Status Popups
        floatingNumbers.forEach { pop ->
            FloatingDamagePopup(
                event = pop,
                modifier = Modifier
                    .align(if (pop.isOnEnemy) Alignment.TopEnd else Alignment.TopStart)
                    .padding(
                        top = 46.dp,
                        start = if (!pop.isOnEnemy) 44.dp else 0.dp,
                        end = if (pop.isOnEnemy) 44.dp else 0.dp
                    )
            )
        }

        // Top-left Soul Master Pill Banner
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xB80E142B))
                .border(1.dp, DungeonBorderDim.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (player.isEvolved) soul.evolvedName else soul.name,
                color = soul.element.glowColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = PixelMonoFont
            )
            Text(
                text = "${player.activeRings.size}环",
                color = DungeonGoldBright,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = PixelMonoFont
            )
            Text(
                text = "· ${player.difficulty.badge}",
                color = player.difficulty.accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = PixelMonoFont
            )
        }

        // Top-right Live FPS & Particle Counter Telemetry Pill
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xB80E142B))
                .border(1.dp, DungeonGold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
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
            color = Color(event.colorHex),
            fontSize = if (event.isCrit) 18.sp else 14.sp,
            fontFamily = if (event.isCrit) PixelDisplayFont else PixelMonoFont,
            fontWeight = FontWeight.ExtraBold,
            modifier = modifier.offset(y = yOffset.dp)
        )
    }
}
