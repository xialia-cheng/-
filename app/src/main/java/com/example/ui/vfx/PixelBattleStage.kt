package com.example.ui.vfx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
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
import com.example.ui.theme.*
import kotlinx.coroutines.launch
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
    activeDomain: GodPosition? = null,
    heroAvatarTurns: Int = 0,
    enemyAvatarTurns: Int = 0,
    luanPiFengStacks: Int = 0,
    evasionBoostTurns: Int = 0,
    endlessRun: EndlessRunState? = null,
    divineArmor: DivineArmor? = null,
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
        val resolvedArmor = divineArmor ?: (if (player.godhood.unlocked) (player.godhood.divineArmor ?: DivineArmor.forPosition(player.godhood.primaryPosition)) else null)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { sz ->
                    if (sz.width > 0 && sz.height > 0) {
                        lastCanvasSize.value = Size(sz.width.toFloat(), sz.height.toFloat())
                    }
                }
        ) {
            val unusedTick = frameTick.longValue
            if (unusedTick < 0L || size.width <= 1f || size.height <= 1f) return@Canvas
            engine.scaleFactor = density / 2.2f

            val time = elapsedSec.floatValue
            val w = size.width
            val h = size.height
            val floorY = h * 0.72f

            // Stepped pixel screen shake on heavy impact
            val shakeX = if (engine.shakeTimer > 0f) {
                floor(((Random.nextFloat() - 0.5f) * 2f * engine.shakeMagnitude) / 3f) * 3f
            } else 0f
            val shakeY = if (engine.shakeTimer > 0f) {
                floor(((Random.nextFloat() - 0.5f) * 2f * engine.shakeMagnitude) / 3f) * 3f
            } else 0f

            // 1. Chapter-Specific Parallax Pixel Stage Backdrop
            drawChapterBackdrop(stageIndex.coerceIn(0, 6), w, h, floorY, time)

            // 1.5 Bespoke 6-God Sustained Divine Domain Stage Backdrops (background layer only — zero sprite occlusion!)
            if (activeDomain != null) {
                drawDivineDomainBackdrop(activeDomain, w, h, floorY, time)
            }

            // Poised character coordinates + attack lunge arc
            val heroLungeT = (engine.heroLungeTimer / 0.26f).coerceIn(0f, 1f)
            val heroLungeX = if (engine.heroLungeTimer > 0f) {
                sin(heroLungeT * PI).toFloat() * (w * 0.13f)
            } else 0f
            val enemyLungeT = (engine.enemyLungeTimer / 0.25f).coerceIn(0f, 1f)
            val enemyLungeX = if (engine.enemyLungeTimer > 0f) {
                -sin(enemyLungeT * PI).toFloat() * (w * 0.13f)
            } else 0f

            // Grounded pixel proportions anchored to heroFootY / enemyFootY
            val heroPx = (h * 0.0195f).coerceIn(1.6f * density, 3.6f * density)
            val enemyPx = heroPx * (if (enemy.template.isBoss) 1.22f else 1.06f)

            val heroBaseX = w * 0.28f + shakeX
            val heroX = heroBaseX + heroLungeX
            val heroFootY = h * 0.85f + shakeY
            val heroCenterY = heroFootY - heroPx * 11.8f

            val enemyX = w * 0.74f + enemyLungeX + shakeX
            val enemyFootY = h * 0.84f + shakeY
            val enemyCenterY = enemyFootY - enemyPx * 10.6f

            val castProgress = if (engine.castRingTimer > 0f) {
                1f - (engine.castRingTimer / engine.castRingDuration)
            } else 0f
            val ringCount = player.activeRings.size
            val ringBaseY = heroFootY - heroPx * 0.6f
            val ringSpanH = heroPx * when {
                ringCount <= 2 -> 8.8f
                ringCount <= 5 -> 14.5f
                else -> 19.2f
            }
            val minRingRx = (heroPx * 9.2f).coerceIn(w * 0.082f, w * 0.118f)
            val maxRingRx = (heroPx * 11.4f).coerceIn(w * 0.102f, w * 0.138f)
            val heroRingTilt = 0.24f

            val enemyTier = RingTier.fromYears(enemy.ringYears)
            val enemyRx = (enemyPx * 10.2f * enemyTier.visualScale.coerceIn(0.90f, 1.18f)).coerceIn(w * 0.092f, w * 0.145f)
            val enemyRingCenter = Offset(enemyX, enemyFootY - enemyPx * 1.1f)
            val enemyRingCount = enemy.rings.size
            val enemyRingSpanH = enemyPx * when {
                enemyRingCount <= 2 -> 8.8f
                enemyRingCount <= 5 -> 14.5f
                else -> 19.2f
            }
            val enemyMinRingRx = (enemyPx * 9.2f).coerceIn(w * 0.082f, w * 0.118f)
            val enemyMaxRingRx = (enemyPx * 11.4f).coerceIn(w * 0.102f, w * 0.138f)

            // Grounded shadow + projected ring/soul light directly under Hero & Enemy feet
            val auraLightCol = player.activeRings.maxByOrNull { it.years }?.tier?.glowColor ?: soul.element.glowColor
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(auraLightCol.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(heroX, heroFootY),
                    radius = heroPx * 13.0f
                ),
                topLeft = Offset(heroX - heroPx * 13.0f, heroFootY - 7.dp.toPx()),
                size = Size(heroPx * 26f, 15.dp.toPx()),
                blendMode = BlendMode.Plus
            )
            if (enemy.isSpiritMaster) {
                val eGlow = enemy.rings.maxByOrNull { it.years }?.tier?.glowColor ?: enemy.template.element.glowColor
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(eGlow.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(enemyX, enemyFootY),
                        radius = enemyPx * 13.0f
                    ),
                    topLeft = Offset(enemyX - enemyPx * 13.0f, enemyFootY - 7.dp.toPx()),
                    size = Size(enemyPx * 26f, 15.dp.toPx()),
                    blendMode = BlendMode.Plus
                )
            }
            drawOval(
                color = Color(0x52050712),
                topLeft = Offset(heroX - heroPx * 8.5f, heroFootY - 3.5.dp.toPx()),
                size = Size(heroPx * 17f, 9.dp.toPx())
            )
            drawOval(
                color = Color(0x52050712),
                topLeft = Offset(enemyX - enemyPx * 9.5f, enemyFootY - 3.5.dp.toPx()),
                size = Size(enemyPx * 19f, 9.dp.toPx())
            )

            // 2. PASS A — Martial Soul Phantoms (clamped safely inside canvas; 1.65x glowing during Avatar!) + BACK HALF of Spirit Rings
            val heroAvatarScale = if (heroAvatarTurns > 0) 1.65f else 1f
            val soulUnit = heroPx * 0.88f * heroAvatarScale
            val soulRenderSize = soulUnit * 16.5f
            val soulCenterX = (heroX - heroPx * (if (heroAvatarTurns > 0) 7.5f else 10.5f))
                .coerceIn(soulRenderSize * 0.52f + 4.dp.toPx(), w * 0.36f)
            val soulCenterY = (heroCenterY - heroPx * 5.8f)
                .coerceAtLeast((soulRenderSize * 0.52f + 6.dp.toPx()).coerceAtMost(h * 0.45f))
            if (heroAvatarTurns > 0) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(soul.element.glowColor.copy(alpha = 0.42f), Color(0x28FFAE2B), Color.Transparent),
                        center = Offset(soulCenterX, soulCenterY),
                        radius = soulRenderSize * 0.78f
                    ),
                    center = Offset(soulCenterX, soulCenterY),
                    radius = soulRenderSize * 0.78f,
                    blendMode = BlendMode.Plus
                )
            }
            with(PixelSprites) {
                drawMartialSoulPhantom(
                    center = Offset(soulCenterX, soulCenterY),
                    pixelSize = soulUnit,
                    spriteKey = soul.spriteKey,
                    element = soul.element,
                    alpha = if (heroAvatarTurns > 0) 1.0f else 0.94f,
                    soulId = soul.id,
                    isEvolved = player.isEvolved || heroAvatarTurns > 0,
                    animPhase = time * (if (heroAvatarTurns > 0) 0.75f else 0.45f)
                )
                if (enemy.isSpiritMaster && !enemy.martialSoulId.isNullOrBlank()) {
                    val enemySoul = GameData.soulById(enemy.martialSoulId)
                    val eAvatarScale = if (enemyAvatarTurns > 0) 1.55f else 1f
                    val eSoulUnit = heroPx * 0.88f * 0.92f * eAvatarScale
                    val eRenderSize = eSoulUnit * 16.5f
                    val eSoulX = (enemyX + enemyPx * 10.0f).coerceIn(w * 0.64f, w - eRenderSize * 0.52f - 4.dp.toPx())
                    val eSoulY = (enemyCenterY - enemyPx * 5.6f)
                        .coerceAtLeast((eRenderSize * 0.52f + 6.dp.toPx()).coerceAtMost(h * 0.45f))
                    if (enemyAvatarTurns > 0) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(enemy.template.element.glowColor.copy(alpha = 0.36f), Color.Transparent),
                                center = Offset(eSoulX, eSoulY),
                                radius = eRenderSize * 0.75f
                            ),
                            center = Offset(eSoulX, eSoulY),
                            radius = eRenderSize * 0.75f,
                            blendMode = BlendMode.Plus
                        )
                    }
                    drawMartialSoulPhantom(
                        center = Offset(eSoulX, eSoulY),
                        pixelSize = eSoulUnit,
                        spriteKey = enemySoul.spriteKey,
                        element = enemy.template.element,
                        alpha = if (enemyAvatarTurns > 0) 0.98f else 0.84f,
                        soulId = enemySoul.id,
                        isEvolved = enemy.rings.size >= 7 || enemyAvatarTurns > 0,
                        animPhase = time * 0.45f + 1.5f
                    )
                }
            }

            with(SerratedGearRenderer) {
                drawRingStack(
                    rings = player.activeRings,
                    baseCenter = Offset(heroX, ringBaseY),
                    minRadiusX = minRingRx,
                    maxRadiusX = maxRingRx,
                    tiltY = heroRingTilt,
                    totalStackHeight = ringSpanH,
                    timeSec = time,
                    activeCastRingIndex = engine.activeCastRingIndex,
                    castProgress = castProgress,
                    shatteredSlots = shatteredSlots,
                    pass = RingPass.BACK_HALF
                )
                if (enemy.isSpiritMaster && enemy.rings.isNotEmpty()) {
                    drawRingStack(
                        rings = enemy.rings,
                        baseCenter = Offset(enemyX, enemyFootY - enemyPx * 0.8f),
                        minRadiusX = enemyMinRingRx,
                        maxRadiusX = enemyMaxRingRx,
                        tiltY = heroRingTilt,
                        totalStackHeight = enemyRingSpanH,
                        timeSec = time * 0.92f,
                        activeCastRingIndex = if (engine.enemyLungeTimer > 0.04f) enemy.lastCastRingIndex else -1,
                        castProgress = if (engine.enemyLungeTimer > 0.04f) (engine.enemyLungeTimer / 0.34f).coerceIn(0f, 1f) else 0f,
                        shatteredSlots = emptySet(),
                        pass = RingPass.BACK_HALF
                    )
                } else {
                    drawSerratedSpiritRing(
                        center = enemyRingCenter,
                        radiusX = enemyRx,
                        radiusY = enemyRx * 0.22f,
                        tier = enemyTier,
                        element = enemy.template.element,
                        timeSec = time * 0.9f,
                        ringIndex = 1,
                        alphaScale = if (enemy.template.isBoss) 0.95f else 0.80f,
                        pass = RingPass.BACK_HALF
                    )
                }
            }

            // 3. PASS B — 2-layer Lunge Afterimages + 32x32 4-frame Hero (+ Divine Armor) + 32x32 Human / 28x28 Beast Enemy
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
                        alpha = 0.24f,
                        divineArmor = resolvedArmor
                    )
                    drawHeroSprite(
                        center = Offset(heroX - heroLungeX * 0.30f, heroCenterY),
                        pixelSize = heroPx,
                        element = soul.element,
                        isEvolved = player.isEvolved,
                        frameIndex = heroFrameIdx,
                        alpha = 0.42f,
                        divineArmor = resolvedArmor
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
                    animPhase = time * 0.6f,
                    divineArmor = resolvedArmor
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

            // 4. PASS C — FRONT HALF of Spirit Rings sweeping smoothly across character lower bodies
            with(SerratedGearRenderer) {
                drawRingStack(
                    rings = player.activeRings,
                    baseCenter = Offset(heroX, ringBaseY),
                    minRadiusX = minRingRx,
                    maxRadiusX = maxRingRx,
                    tiltY = heroRingTilt,
                    totalStackHeight = ringSpanH,
                    timeSec = time,
                    activeCastRingIndex = engine.activeCastRingIndex,
                    castProgress = castProgress,
                    shatteredSlots = shatteredSlots,
                    pass = RingPass.FRONT_HALF
                )
                if (enemy.isSpiritMaster && enemy.rings.isNotEmpty()) {
                    drawRingStack(
                        rings = enemy.rings,
                        baseCenter = Offset(enemyX, enemyFootY - enemyPx * 0.8f),
                        minRadiusX = enemyMinRingRx,
                        maxRadiusX = enemyMaxRingRx,
                        tiltY = heroRingTilt,
                        totalStackHeight = enemyRingSpanH,
                        timeSec = time * 0.92f,
                        activeCastRingIndex = if (engine.enemyLungeTimer > 0.04f) enemy.lastCastRingIndex else -1,
                        castProgress = if (engine.enemyLungeTimer > 0.04f) (engine.enemyLungeTimer / 0.34f).coerceIn(0f, 1f) else 0f,
                        shatteredSlots = emptySet(),
                        pass = RingPass.FRONT_HALF
                    )
                } else {
                    drawSerratedSpiritRing(
                        center = enemyRingCenter,
                        radiusX = enemyRx,
                        radiusY = enemyRx * 0.22f,
                        tier = enemyTier,
                        element = enemy.template.element,
                        timeSec = time * 0.9f,
                        ringIndex = 1,
                        alphaScale = if (enemy.template.isBoss) 0.95f else 0.80f,
                        pass = RingPass.FRONT_HALF
                    )
                }
            }

            // 5. PASS D — High-FPS Additive Particles, Pillars, Speed-Lines, Lightning & Slashes
            with(engine) {
                renderOverlay()
            }
        }

        // Fleeting Ultimate Skill / Signature Art Callout Banner (upper-center safe zone)
        if (engine.calloutTimer > 0f && engine.calloutText.isNotBlank()) {
            val calloutAlpha = (engine.calloutTimer / 0.35f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xDC080C1C).copy(alpha = calloutAlpha * 0.92f))
                    .border(1.2.dp, engine.calloutAccent.copy(alpha = calloutAlpha), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "✦ ${engine.calloutText} ✦",
                    color = engine.calloutAccent.copy(alpha = calloutAlpha),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = PixelMonoFont
                )
            }
        }

        // Floating Pixel Damage & Status Popups with keyed Animatable + graphicsLayer
        floatingNumbers.forEach { pop ->
            key(pop.id) {
                val lane = ((pop.id % 3L).toInt() + 3) % 3
                val laneTop = (38 + lane * 24).dp
                val laneSidePad = (26 + (if (lane == 1) 16 else 0)).dp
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
        }

        // Slim Single-Line Top Stage Strip (dynamically synchronized with Avatar/Endless/LuanPiFeng buffs!)
        val derivedAtk = remember(player, talents, shatterBuffTurns, luanPiFengStacks, evasionBoostTurns, endlessRun, heroAvatarTurns) {
            com.example.engine.CombatEngine.computeDerivedStats(
                player = player,
                talents = talents,
                shatterBuffTurns = shatterBuffTurns,
                luanPiFengStacks = luanPiFengStacks,
                evasionBoostTurns = evasionBoostTurns,
                endless = endlessRun?.takeIf { it.active },
                avatarActive = heroAvatarTurns > 0
            ).atk
        }
        val soulName = if (player.isEvolved) soul.evolvedName else soul.name
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(Color(0xB8080D1F))
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = soulName,
                    color = DungeonGoldBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PixelMonoFont,
                    maxLines = 1
                )
                Text(
                    text = "Lv.${player.level}",
                    color = if (player.isLevelLocked) DangerRedBright else ParchmentWhite,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PixelMonoFont
                )
                Text(
                    text = "攻$derivedAtk",
                    color = ElemFire,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = PixelMonoFont
                )
                if (player.activeRings.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        player.activeRings.forEach { ring ->
                            val shattered = ring.slotIndex in shatteredSlots
                            val dotCol = if (shattered) Color(0xFF4A2535) else if (ring.tier == RingTier.TEN_THOUSAND_YEAR) ring.tier.edgeColor else ring.tier.primaryColor
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(dotCol)
                                    .border(0.8.dp, if (shattered) DangerRed else ring.tier.glowColor.copy(alpha = 0.85f), androidx.compose.foundation.shape.CircleShape)
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (player.isLevelLocked) "待猎环" else "0/9环",
                        color = if (player.isLevelLocked) DungeonGold else ParchmentMuted,
                        fontSize = 9.sp,
                        fontFamily = PixelMonoFont
                    )
                }
            }
            Text(
                text = "${fpsDisplay.intValue}FPS",
                color = HpGreen,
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

/**
 * Bespoke 6-God Sustained Divine Domain Stage Backdrops (restrained background layer only, zero sprite occlusion).
 */
private fun DrawScope.drawDivineDomainBackdrop(
    domain: GodPosition,
    w: Float,
    h: Float,
    floorY: Float,
    time: Float
) {
    val domainTint = Color(domain.domainTintHex)
    val accent = Color(domain.accentHex)
    val pulse = 0.85f + 0.15f * sin(time * 2.1f)

    // Atmospheric tint wash over sky
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                domainTint.copy(alpha = 0.30f * pulse),
                domainTint.copy(alpha = 0.16f),
                Color.Transparent
            ),
            startY = 0f,
            endY = floorY * 1.05f
        ),
        topLeft = Offset.Zero,
        size = Size(w, floorY * 1.05f)
    )

    // Bespoke domain architectural/elemental motif
    when (domain) {
        GodPosition.SEA_GOD -> {
            // Luminous ocean swells along horizon + sacred golden trident constellation in sky
            for (wave in 0..2) {
                val wy = floorY - (wave * 7f) + sin(time * 2.2f + wave * 1.3f) * 3f
                drawLine(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.36f), Color.Transparent)),
                    start = Offset(w * 0.05f, wy),
                    end = Offset(w * 0.95f, wy),
                    strokeWidth = 2.0f,
                    blendMode = BlendMode.Plus
                )
            }
            val cx = w * 0.50f
            val cy = floorY * 0.34f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x32FFE57F), Color.Transparent), Offset(cx, cy), w * 0.16f),
                radius = w * 0.16f, center = Offset(cx, cy), blendMode = BlendMode.Plus
            )
            drawLine(Color(0x55FFE57F), Offset(cx, cy - 22f), Offset(cx, cy + 26f), strokeWidth = 2.4f, blendMode = BlendMode.Plus)
            drawLine(Color(0x5542E5FF), Offset(cx - 14f, cy - 12f), Offset(cx - 14f, cy + 4f), strokeWidth = 2.0f, blendMode = BlendMode.Plus)
            drawLine(Color(0x5542E5FF), Offset(cx + 14f, cy - 12f), Offset(cx + 14f, cy + 4f), strokeWidth = 2.0f, blendMode = BlendMode.Plus)
        }
        GodPosition.ASURA_GOD -> {
            // Crimson Blood Moon + faint hovering murder-sword silhouettes in the distant sky
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x42FF2A4D), Color(0x18FF2A4D), Color.Transparent), Offset(w * 0.50f, floorY * 0.30f), h * 0.22f),
                radius = h * 0.22f, center = Offset(w * 0.50f, floorY * 0.30f), blendMode = BlendMode.Plus
            )
            for (s in 0..3) {
                val sx = w * (0.16f + s * 0.22f)
                val sy = floorY * 0.28f + sin(time * 2.0f + s) * 5f
                drawLine(Color(0x45FF4260), Offset(sx, sy), Offset(sx, sy + 30f), strokeWidth = 2.4f, blendMode = BlendMode.Plus)
                drawLine(Color(0x45FFD859), Offset(sx - 6f, sy + 20f), Offset(sx + 6f, sy + 20f), strokeWidth = 1.8f, blendMode = BlendMode.Plus)
            }
        }
        GodPosition.ANGEL_GOD -> {
            // Cathedral sunbeams angling down + warm golden halo arch
            for (ray in 0..3) {
                val rx = w * (0.20f + ray * 0.20f)
                drawLine(
                    color = Color(0x28FFF4B8),
                    start = Offset(rx - 14f, 0f),
                    end = Offset(rx + 20f, floorY),
                    strokeWidth = 14f,
                    blendMode = BlendMode.Plus
                )
            }
            drawOval(
                color = Color(0x38FFE57F),
                topLeft = Offset(w * 0.32f, floorY * 0.14f),
                size = Size(w * 0.36f, floorY * 0.42f),
                style = Stroke(width = 1.8f),
                blendMode = BlendMode.Plus
            )
        }
        GodPosition.RAKSHASA_GOD -> {
            // Abyssal violet magic circle on floor + floating spectral venom orbs
            drawOval(
                color = accent.copy(alpha = 0.28f * pulse),
                topLeft = Offset(w * 0.14f, floorY - 6f),
                size = Size(w * 0.72f, (h - floorY) * 0.65f),
                style = Stroke(width = 2.2f),
                blendMode = BlendMode.Plus
            )
            for (i in 0 until 8) {
                val a = time * 0.6f + i * (PI.toFloat() * 0.25f)
                val ox = w * 0.50f + cos(a) * w * 0.34f
                val oy = floorY * 0.44f + sin(a * 1.4f) * floorY * 0.22f
                drawCircle(Color(0x4872FF9A), radius = 3.2f, center = Offset(ox, oy), blendMode = BlendMode.Plus)
            }
        }
        GodPosition.LIFE_GOD -> {
            // Emerald World-Tree light canopy glow + rising jade vitality fireflies
            drawOval(
                brush = Brush.radialGradient(listOf(Color(0x344CE68A), Color.Transparent), Offset(w * 0.50f, floorY * 0.20f), w * 0.42f),
                topLeft = Offset(w * 0.12f, 0f),
                size = Size(w * 0.76f, floorY * 0.55f),
                blendMode = BlendMode.Plus
            )
        }
        GodPosition.DESTRUCTION_GOD -> {
            // Deep-purple storm horizon + intermittent jagged distant violet thunderbolts
            val boltFlash = ((sin(time * 7.5f) + 1f) * 0.5f).coerceIn(0f, 1f)
            if (boltFlash > 0.65f) {
                val bx = w * (0.28f + ((time.toInt() % 3) * 0.22f))
                drawLine(Color(0x66D066FF), Offset(bx, 0f), Offset(bx - 12f, floorY * 0.45f), strokeWidth = 2.2f, blendMode = BlendMode.Plus)
                drawLine(Color(0x66FFFFFF), Offset(bx - 12f, floorY * 0.45f), Offset(bx + 8f, floorY * 0.90f), strokeWidth = 1.6f, blendMode = BlendMode.Plus)
            }
        }
    }

    // Horizon energy line & rising ambient motes
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, accent.copy(alpha = 0.45f * pulse), Color.Transparent)
        ),
        start = Offset(w * 0.08f, floorY),
        end = Offset(w * 0.92f, floorY),
        strokeWidth = 2f
    )
    for (i in 0 until 10) {
        val phase = (time * 0.18f + i * 0.37f) % 1f
        val mx = w * (0.08f + ((i * 89) % 84) / 100f) + sin(time * 1.4f + i) * 6f
        val my = floorY * (0.95f - phase * 0.82f)
        val ma = sin(phase * PI).toFloat().coerceIn(0f, 1f) * 0.38f
        drawCircle(
            color = accent.copy(alpha = ma),
            radius = 2.1f + (i % 2) * 1.0f,
            center = Offset(mx, my),
            blendMode = BlendMode.Plus
        )
    }
}

@Composable
private fun FloatingDamagePopup(
    event: FloatingNumberEvent,
    modifier: Modifier = Modifier
) {
    val scale = remember(event.id) { Animatable(0.72f) }
    val riseProgress = remember(event.id) { Animatable(0f) }

    LaunchedEffect(event.id) {
        launch {
            scale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = 0.52f,
                    stiffness = 480f
                )
            )
        }
        riseProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 660, easing = FastOutSlowInEasing)
        )
    }

    val p = riseProgress.value
    if (p < 0.995f) {
        val alpha = if (p > 0.72f) ((1f - p) / 0.28f).coerceIn(0f, 1f) else 1f
        Text(
            text = event.text,
            style = TextStyle(
                color = Color(event.colorHex),
                fontSize = if (event.isCrit) 20.sp else 15.sp,
                fontFamily = if (event.isCrit) PixelDisplayFont else PixelMonoFont,
                fontWeight = FontWeight.ExtraBold,
                shadow = Shadow(
                    color = Color(0xF502040A),
                    offset = Offset(2f, 2f),
                    blurRadius = if (event.isCrit) 5f else 3f
                )
            ),
            modifier = modifier.graphicsLayer {
                translationY = -p * 44.dp.toPx()
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha
            }
        )
    }
}
