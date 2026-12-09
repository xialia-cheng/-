package com.example.ui.vfx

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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.engine.VfxBurstEvent
import com.example.engine.VfxKind
import com.example.model.ElementType
import com.example.model.GodPosition
import com.example.model.RingTier
import com.example.model.SuperArtifact
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-allocation high-framerate (60-120 FPS) pixel particle & shockwave engine.
 * Driven by withFrameNanos delta-time inside Canvas draw phase without triggering Compose recomposition.
 */
class HighFpsParticleEngine {

    enum class ParticleShape {
        PIXEL_SQUARE,
        PIXEL_SPARK_STREAK,
        PIXEL_RING_BUBBLE,
        GEAR_TOOTH_SHARD,
        ICE_CRYSTAL,
        FEATHER_PIXEL,
        PIXEL_DIAMOND_STAR,
        PIXEL_PETAL_LEAF
    }

    class Particle {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var ax = 0f
        var ay = 0f
        var drag = 0.98f
        var size = 4f
        var life = 0f
        var maxLife = 1f
        var color = Color.White
        var glowColor = Color.White
        var rotation = 0f
        var rotSpeed = 0f
        var shape = ParticleShape.PIXEL_SQUARE
        var snapToGrid = true
    }

    class GearShockwave {
        var active = false
        var x = 0f
        var y = 0f
        var radius = 10f
        var maxRadius = 140f
        var tiltY = 0.45f
        var life = 0f
        var maxLife = 0.45f
        var color = Color.White
        var glowColor = Color.White
        var teeth = 16
        var rot = 0f
    }

    class LightningArc {
        var active = false
        var points = ArrayList<Offset>(12)
        var life = 0f
        var maxLife = 0.24f
        var color = Color(0xFF9E8CFF)
    }

    class SlashBeam {
        var active = false
        var x0 = 0f
        var y0 = 0f
        var x1 = 0f
        var y1 = 0f
        var width = 8f
        var life = 0f
        var maxLife = 0.28f
        var color = Color(0xFFFFE082)
    }

    private val maxParticles = 520
    private val particles = Array(maxParticles) { Particle() }
    private var nextCursor = 0

    private val shockwaves = Array(24) { GearShockwave() }
    private val lightningArcs = Array(14) { LightningArc() }
    private val slashBeams = Array(14) { SlashBeam() }
    private val scratchPath = Path()
    private val scratchArcPath = Path()

    // Stage feedback timers (stepped pixel shake, flash, speed-lines, dual pillars, cast rise, callout)
    var shakeTimer = 0f
    var shakeMagnitude = 0f
    var enemyHitFlashTimer = 0f
    var heroHitFlashTimer = 0f
    var heroLungeTimer = 0f
    var enemyLungeTimer = 0f
    var darkVignetteTimer = 0f
    var darkVignetteColor = Color(0xFF140524)
    var lightPillarTimer = 0f
    var lightPillarX = 0f
    var lightPillarColor = Color(0xFFFFEC8C)
    var secondaryPillarTimer = 0f
    var secondaryPillarX = 0f
    var secondaryPillarColor = Color(0xFFFF4260)
    var screenFlashTimer = 0f
    var screenFlashMax = 0.24f
    var screenFlashColor = Color.White
    var speedLinesTimer = 0f
    var speedLinesColor = Color(0xFFFF4260)
    var speedLinesCenterX = 0f
    var speedLinesCenterY = 0f
    var calloutTimer by mutableFloatStateOf(0f)
    var calloutText by mutableStateOf("")
    var calloutAccent by mutableStateOf(Color(0xFFFFD859))

    // Giant Super Artifact Phantom overlay state
    var artifactPhantomTimer = 0f
    var artifactPhantomMax = 0.72f
    var artifactPhantomKind: SuperArtifact? = null
    var artifactPhantomPos = Offset.Zero

    var activeCastRingIndex = -1
    var castRingTimer = 0f
    val castRingDuration = 0.65f
    var scaleFactor = 1f

    var activeParticleCount = 0
        private set

    private fun acquireParticle(): Particle {
        for (i in 0 until maxParticles) {
            val idx = (nextCursor + i) % maxParticles
            if (!particles[idx].active) {
                nextCursor = (idx + 1) % maxParticles
                return particles[idx]
            }
        }
        val p = particles[nextCursor]
        nextCursor = (nextCursor + 1) % maxParticles
        return p
    }

    private fun spawnShockwave(
        x: Float,
        y: Float,
        maxRadius: Float,
        tiltY: Float,
        color: Color,
        glowColor: Color,
        teeth: Int = 20,
        duration: Float = 0.42f
    ) {
        val sw = shockwaves.firstOrNull { !it.active } ?: shockwaves[0]
        sw.active = true
        sw.x = x
        sw.y = y
        sw.radius = maxRadius * scaleFactor * 0.15f
        sw.maxRadius = maxRadius * scaleFactor
        sw.tiltY = tiltY
        sw.life = 0f
        sw.maxLife = duration
        sw.color = color
        sw.glowColor = glowColor
        sw.teeth = teeth
        sw.rot = Random.nextFloat() * 6.28f
    }

    private fun spawnLightning(from: Offset, to: Offset, color: Color) {
        val arc = lightningArcs.firstOrNull { !it.active } ?: lightningArcs[0]
        arc.active = true
        arc.life = 0f
        arc.maxLife = 0.26f
        arc.color = color
        arc.points.clear()
        val segments = 8
        for (i in 0..segments) {
            val t = i.toFloat() / segments
            val bx = from.x + (to.x - from.x) * t
            val by = from.y + (to.y - from.y) * t
            val jitter = if (i == 0 || i == segments) 0f else (Random.nextFloat() - 0.5f) * 44f
            val jitterY = if (i == 0 || i == segments) 0f else (Random.nextFloat() - 0.5f) * 34f
            // Step snap for authentic 16-bit zig-zag lightning
            arc.points.add(Offset(floor((bx + jitter) / 4f) * 4f, floor((by + jitterY) / 4f) * 4f))
        }
    }

    private fun spawnSlash(x0: Float, y0: Float, x1: Float, y1: Float, color: Color, width: Float = 10f) {
        val b = slashBeams.firstOrNull { !it.active } ?: slashBeams[0]
        b.active = true
        b.x0 = x0
        b.y0 = y0
        b.x1 = x1
        b.y1 = y1
        b.width = width
        b.life = 0f
        b.maxLife = 0.25f
        b.color = color
    }

    /**
     * Continuous lightweight ambient particles rising off the hero's spinning serrated gear rings.
     */
    fun emitAmbientRingSpark(heroFoot: Offset, radiusX: Float, tier: RingTier, element: ElementType) {
        if (activeParticleCount > 310) return
        val angle = Random.nextFloat() * 2f * PI.toFloat()
        val p = acquireParticle()
        p.active = true
        val ringSpread = 0.78f + Random.nextFloat() * 0.42f
        p.x = heroFoot.x + cos(angle) * radiusX * ringSpread
        p.y = heroFoot.y + sin(angle) * radiusX * 0.36f - Random.nextFloat() * 48f
        p.vx = cos(angle) * (16f + Random.nextFloat() * 28f)
        p.vy = -(55f + Random.nextFloat() * 95f)
        p.ax = 0f
        p.ay = -22f
        p.drag = 0.982f
        p.size = if (tier.ordinal >= RingTier.TEN_THOUSAND_YEAR.ordinal) 5.5f else 4.0f
        p.life = 0f
        p.maxLife = 0.50f + Random.nextFloat() * 0.55f
        p.color = if (Random.nextInt(3) == 0) Color.White else if (Random.nextBoolean()) tier.glowColor else element.color
        p.glowColor = tier.glowColor
        p.shape = when {
            tier == RingTier.MILLION_YEAR || tier == RingTier.GOD_RING || element == ElementType.LIGHT -> ParticleShape.PIXEL_DIAMOND_STAR
            element == ElementType.GRASS -> ParticleShape.PIXEL_PETAL_LEAF
            Random.nextInt(3) == 0 -> ParticleShape.PIXEL_SPARK_STREAK
            else -> ParticleShape.PIXEL_SQUARE
        }
        p.rotation = Random.nextFloat() * 360f
        p.rotSpeed = if (p.shape == ParticleShape.PIXEL_PETAL_LEAF || p.shape == ParticleShape.PIXEL_DIAMOND_STAR) 90f else 0f
    }

    fun triggerEvent(event: VfxBurstEvent, heroPos: Offset, enemyPos: Offset) {
        val target = if (event.toEnemy) enemyPos else heroPos
        val source = if (event.toEnemy) heroPos else enemyPos

        when (event.kind) {
            VfxKind.RING_CAST_RISE -> {
                activeCastRingIndex = event.ringSlotIndex
                castRingTimer = castRingDuration
                heroLungeTimer = 0.26f
                enemyHitFlashTimer = 0.18f
                val tier = event.ringTier ?: RingTier.HUNDRED_YEAR
                // Twin expanding serrated gear shockwaves around hero + target!
                spawnShockwave(heroPos.x, heroPos.y + 18f, 130f, 0.36f, tier.primaryColor, tier.glowColor, tier.toothCount, 0.48f)
                spawnShockwave(target.x, target.y, 115f, 0.85f, event.element.color, tier.glowColor, tier.toothCount, 0.40f)
                emitRingRiseColumn(heroPos, tier, event.element)
                emitElementalImpact(event.element, source, target, intensity = 1.25f * event.intensity)
                triggerShake(8f * event.intensity, 0.22f)

                // Dedicated 100,000-Year Crimson & 1,000,000-Year Divine Gold Ultimate Skill VFX!
                if (tier == RingTier.HUNDRED_THOUSAND_YEAR) {
                    darkVignetteColor = Color(0xFF2B0612)
                    darkVignetteTimer = 0.42f
                    screenFlashColor = Color(0xFFFF5C77)
                    screenFlashMax = 0.22f
                    screenFlashTimer = 0.22f
                    lightPillarColor = Color(0xFFFF4260)
                    lightPillarX = heroPos.x
                    lightPillarTimer = 0.44f
                    secondaryPillarColor = event.element.glowColor
                    secondaryPillarX = target.x
                    secondaryPillarTimer = 0.38f
                    speedLinesColor = Color(0xFFFF5C77)
                    speedLinesCenterX = target.x
                    speedLinesCenterY = target.y
                    speedLinesTimer = 0.36f
                    if (event.skillLabel.isNotBlank()) {
                        calloutText = "十万年魂技 · ${event.skillLabel}"
                        calloutAccent = Color(0xFFFF6B86)
                        calloutTimer = 1.15f
                    }
                    spawnShockwave(heroPos.x, heroPos.y, 195f, 0.42f, Color(0xFFFF3855), Color(0xFFFFB3C1), 28, 0.56f)
                    spawnShockwave(target.x, target.y, 175f, 0.88f, Color(0xFFFF3855), Color.White, 28, 0.50f)
                    spawnSlash(source.x + 12f, source.y - 44f, target.x + 32f, target.y + 38f, Color(0xFFFF4260), width = 14f)
                    spawnLightning(source, target, Color(0xFFFF7590))
                    triggerShake(15f, 0.36f)
                    for (i in 0 until 78) {
                        val p = acquireParticle()
                        val a = Random.nextFloat() * 2f * PI.toFloat()
                        val spd = 95f + Random.nextFloat() * 290f
                        p.active = true
                        p.x = target.x + cos(a) * 14f
                        p.y = target.y + sin(a) * 12f
                        p.vx = cos(a) * spd
                        p.vy = sin(a) * spd - 45f
                        p.ax = 0f
                        p.ay = 140f
                        p.drag = 0.96f
                        p.size = 5.5f + Random.nextFloat() * 6f
                        p.life = 0f
                        p.maxLife = 0.48f + Random.nextFloat() * 0.44f
                        p.color = if (i % 3 == 0) Color.White else if (i % 2 == 0) Color(0xFFFF4260) else event.element.glowColor
                        p.glowColor = Color(0xFFFF8CA0)
                        p.shape = if (i % 2 == 0) ParticleShape.PIXEL_DIAMOND_STAR else ParticleShape.GEAR_TOOTH_SHARD
                        p.rotation = Random.nextFloat() * 360f
                        p.rotSpeed = (Random.nextFloat() - 0.5f) * 480f
                    }
                } else if (tier == RingTier.MILLION_YEAR || tier == RingTier.GOD_RING) {
                    val isCelestial = (tier == RingTier.GOD_RING)
                    darkVignetteColor = if (isCelestial) Color(0xFF0A1432) else Color(0xFF1F1606)
                    darkVignetteTimer = if (isCelestial) 0.56f else 0.50f
                    screenFlashColor = if (isCelestial) Color(0xFFE0FAFF) else Color(0xFFFFF4C2)
                    screenFlashMax = 0.28f
                    screenFlashTimer = 0.28f
                    lightPillarColor = if (isCelestial) Color(0xFF80F4FF) else Color(0xFFFFD859)
                    lightPillarX = heroPos.x
                    lightPillarTimer = 0.54f
                    secondaryPillarColor = Color(0xFFFFE57F)
                    secondaryPillarX = target.x
                    secondaryPillarTimer = 0.54f
                    speedLinesColor = if (isCelestial) Color(0xFF80F4FF) else Color(0xFFFFD859)
                    speedLinesCenterX = target.x
                    speedLinesCenterY = target.y
                    speedLinesTimer = 0.46f
                    if (event.skillLabel.isNotBlank()) {
                        calloutText = if (isCelestial) "第十神环 · ${event.skillLabel}" else "百万年魂技 · ${event.skillLabel}"
                        calloutAccent = if (isCelestial) Color(0xFF9AF4FF) else Color(0xFFFFE57F)
                        calloutTimer = 1.25f
                    }
                    spawnShockwave(heroPos.x, heroPos.y, 235f, 0.42f, Color(0xFFFFD23F), Color.White, 36, 0.62f)
                    spawnShockwave(target.x, target.y, 215f, 0.85f, if (isCelestial) Color(0xFF80F4FF) else Color(0xFFFFD23F), Color(0xFFFFF8CC), 36, 0.56f)
                    spawnShockwave(target.x, target.y, 150f, 0.55f, event.element.color, Color.White, 28, 0.45f)
                    spawnSlash(target.x - 68f, target.y - 68f, target.x + 68f, target.y + 68f, Color(0xFFFFD859), width = 16f)
                    spawnSlash(target.x + 64f, target.y - 60f, target.x - 64f, target.y + 60f, if (isCelestial) Color(0xFF80F4FF) else Color(0xFFFFF4C2), width = 14f)
                    spawnLightning(Offset(target.x, 0f), target, Color(0xFFFFE082))
                    spawnLightning(source, target, event.element.glowColor)
                    triggerShake(19f, 0.44f)
                    for (i in 0 until 110) {
                        val p = acquireParticle()
                        val a = Random.nextFloat() * 2f * PI.toFloat()
                        val spd = 115f + Random.nextFloat() * 340f
                        p.active = true
                        p.x = target.x + cos(a) * 18f
                        p.y = target.y + sin(a) * 16f
                        p.vx = cos(a) * spd
                        p.vy = sin(a) * spd - 60f
                        p.ax = 0f
                        p.ay = 110f
                        p.drag = 0.965f
                        p.size = 6f + Random.nextFloat() * 6.5f
                        p.life = 0f
                        p.maxLife = 0.54f + Random.nextFloat() * 0.50f
                        p.color = if (i % 3 == 0) Color.White else if (i % 2 == 0) (if (isCelestial) Color(0xFF80F4FF) else Color(0xFFFFD23F)) else event.element.glowColor
                        p.glowColor = Color(0xFFFFF8CC)
                        p.shape = when (i % 3) {
                            0 -> ParticleShape.PIXEL_DIAMOND_STAR
                            1 -> ParticleShape.FEATHER_PIXEL
                            else -> ParticleShape.GEAR_TOOTH_SHARD
                        }
                        p.rotation = Random.nextFloat() * 360f
                        p.rotSpeed = (Random.nextFloat() - 0.5f) * 520f
                    }
                }
            }

            VfxKind.RING_SHATTER -> {
                val tier = event.ringTier ?: RingTier.TEN_THOUSAND_YEAR
                heroLungeTimer = 0.36f
                enemyHitFlashTimer = 0.30f
                triggerShake(20f, 0.50f)
                // Full-stage crimson/white impact flash + speed-lines + dual pillars + hammer cleave
                darkVignetteColor = Color(0xFF2B040E)
                darkVignetteTimer = 0.52f
                screenFlashColor = Color(0xFFFFE0E6)
                screenFlashMax = 0.28f
                screenFlashTimer = 0.28f
                lightPillarColor = Color(0xFFFF4260)
                lightPillarX = heroPos.x
                lightPillarTimer = 0.52f
                secondaryPillarColor = Color(0xFFFFD859)
                secondaryPillarX = enemyPos.x
                secondaryPillarTimer = 0.44f
                speedLinesColor = Color(0xFFFF4260)
                speedLinesCenterX = heroPos.x
                speedLinesCenterY = heroPos.y
                speedLinesTimer = 0.46f
                calloutText = "昊天秘技 · ${event.skillLabel.ifBlank { "大须弥炸环" }}"
                calloutAccent = Color(0xFFFF6B86)
                calloutTimer = 1.20f

                // Colossal Clear Sky Hammer diagonal cleave & crimson lightning bridge
                spawnSlash(heroPos.x + 8f, heroPos.y - 64f, enemyPos.x + 42f, enemyPos.y + 44f, Color(0xFFFF4260), width = 18f)
                spawnSlash(enemyPos.x - 58f, enemyPos.y - 68f, enemyPos.x + 58f, enemyPos.y + 52f, Color(0xFFFFD859), width = 14f)
                spawnLightning(heroPos, enemyPos, Color(0xFFFF5C77))
                spawnLightning(Offset(enemyPos.x, 0f), enemyPos, Color(0xFFFFD859))

                // Quadruple cataclysmic serrated shockwaves
                spawnShockwave(heroPos.x, heroPos.y, 220f, 0.52f, tier.primaryColor, Color.White, tier.toothCount, 0.58f)
                spawnShockwave(heroPos.x, heroPos.y, 165f, 0.34f, Color(0xFFFFD859), tier.glowColor, tier.toothCount, 0.46f)
                spawnShockwave(enemyPos.x, enemyPos.y, 185f, 0.88f, Color(0xFFFF3855), Color.White, tier.toothCount, 0.52f)
                spawnShockwave(enemyPos.x, enemyPos.y, 130f, 0.45f, Color(0xFFFFD859), Color.White, 24, 0.40f)

                // 145 spinning serrated gear-tooth shards & blazing streaks exploding outward!
                for (i in 0 until 145) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val fromEnemy = i >= 100
                    val origin = if (fromEnemy) enemyPos else heroPos
                    val spd = 120f + Random.nextFloat() * 380f
                    p.active = true
                    p.x = origin.x + cos(a) * 18f
                    p.y = origin.y + sin(a) * 14f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd - 70f
                    p.ax = 0f
                    p.ay = 250f
                    p.drag = 0.96f
                    p.size = 6f + Random.nextFloat() * 7.5f
                    p.life = 0f
                    p.maxLife = 0.55f + Random.nextFloat() * 0.55f
                    p.color = when (i % 4) {
                        0 -> Color.White
                        1 -> Color(0xFFFF4260)
                        2 -> Color(0xFFFFD859)
                        else -> tier.glowColor
                    }
                    p.glowColor = Color(0xFFFF94A8)
                    p.shape = when (i % 3) {
                        0 -> ParticleShape.GEAR_TOOTH_SHARD
                        1 -> ParticleShape.PIXEL_SPARK_STREAK
                        else -> ParticleShape.PIXEL_DIAMOND_STAR
                    }
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 680f
                }
            }

            VfxKind.SIGNATURE_ART -> {
                heroLungeTimer = 0.30f
                enemyHitFlashTimer = 0.24f
                if (event.skillLabel.isNotBlank()) {
                    calloutText = "武魂秘技 · ${event.skillLabel}"
                    calloutAccent = event.element.glowColor
                    calloutTimer = 1.15f
                }
                emitSignatureArtVfx(event.soulId, event.element, heroPos, enemyPos, event.intensity)
            }

            VfxKind.ELEMENT_STRIKE -> {
                if (event.toEnemy) {
                    heroLungeTimer = 0.22f
                    enemyHitFlashTimer = 0.14f
                } else {
                    enemyLungeTimer = 0.22f
                    heroHitFlashTimer = 0.14f
                }
                emitElementalImpact(event.element, source, target, intensity = event.intensity)
                triggerShake(6f * event.intensity, 0.16f)
            }

            VfxKind.ENEMY_ATTACK -> {
                enemyLungeTimer = 0.25f
                heroHitFlashTimer = 0.16f
                emitElementalImpact(event.element, enemyPos, heroPos, intensity = 0.9f)
                triggerShake(7f, 0.18f)
            }

            VfxKind.HEAL_BURST -> {
                spawnShockwave(heroPos.x, heroPos.y + 16f, 88f, 0.4f, Color(0xFF47D967), Color(0xFFB3FFC2), 14, 0.45f)
                for (i in 0 until 36) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = heroPos.x + (Random.nextFloat() - 0.5f) * 76f
                    p.y = heroPos.y + 30f - Random.nextFloat() * 20f
                    p.vx = (Random.nextFloat() - 0.5f) * 28f
                    p.vy = -(75f + Random.nextFloat() * 110f)
                    p.ax = 0f
                    p.ay = -20f
                    p.drag = 0.98f
                    p.size = 5f + Random.nextFloat() * 3f
                    p.life = 0f
                    p.maxLife = 0.55f + Random.nextFloat() * 0.35f
                    p.color = if (i % 3 == 0) Color.White else Color(0xFF47D967)
                    p.glowColor = Color(0xFFB3FFC2)
                    p.shape = ParticleShape.PIXEL_SQUARE
                }
            }

            VfxKind.SHIELD_UP -> {
                spawnShockwave(heroPos.x, heroPos.y, 95f, 0.85f, Color(0xFFF29D38), Color(0xFFFFE082), 16, 0.42f)
                for (i in 0 until 32) {
                    val a = (2f * PI.toFloat() * i) / 32f
                    val p = acquireParticle()
                    p.active = true
                    p.x = heroPos.x + cos(a) * 52f
                    p.y = heroPos.y + sin(a) * 52f
                    p.vx = cos(a) * 35f
                    p.vy = sin(a) * 35f
                    p.ax = 0f
                    p.ay = 0f
                    p.drag = 0.94f
                    p.size = 6f
                    p.life = 0f
                    p.maxLife = 0.45f
                    p.color = Color(0xFFF29D38)
                    p.glowColor = Color(0xFFFFE082)
                    p.shape = ParticleShape.PIXEL_SQUARE
                }
            }

            VfxKind.STATUS_TICK -> {
                emitElementalImpact(event.element, target, target, intensity = 0.65f)
            }

            VfxKind.LEVEL_UP -> {
                spawnShockwave(heroPos.x, heroPos.y + 15f, 155f, 0.38f, Color(0xFFFFD53D), Color.White, 24, 0.60f)
                for (i in 0 until 65) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = heroPos.x + (Random.nextFloat() - 0.5f) * 84f
                    p.y = heroPos.y + 36f
                    p.vx = (Random.nextFloat() - 0.5f) * 65f
                    p.vy = -(130f + Random.nextFloat() * 190f)
                    p.ax = 0f
                    p.ay = -35f
                    p.drag = 0.985f
                    p.size = 5f + Random.nextFloat() * 4f
                    p.life = 0f
                    p.maxLife = 0.65f + Random.nextFloat() * 0.45f
                    p.color = if (i % 2 == 0) Color(0xFFFFD53D) else Color.White
                    p.glowColor = Color(0xFFFFF5A8)
                    p.shape = ParticleShape.PIXEL_SQUARE
                }
            }

            VfxKind.DIVINE_SKILL -> {
                val godPos = event.godPosition
                val accentCol = godPos?.let { Color(it.accentHex) } ?: event.element.glowColor
                heroLungeTimer = 0.28f
                enemyHitFlashTimer = 0.24f
                speedLinesCenterX = target.x
                speedLinesCenterY = target.y
                darkVignetteColor = godPos?.let { Color(it.domainTintHex) } ?: event.element.color
                darkVignetteTimer = 0.42f
                screenFlashColor = accentCol
                screenFlashMax = 0.20f
                screenFlashTimer = 0.20f
                lightPillarColor = accentCol
                lightPillarX = target.x
                lightPillarTimer = 0.48f
                secondaryPillarColor = Color(0xFFFFE57F)
                secondaryPillarX = heroPos.x
                secondaryPillarTimer = 0.38f
                if (event.skillLabel.isNotBlank()) {
                    calloutText = "${godPos?.displayName ?: "神祇"}神技 · ${event.skillLabel}"
                    calloutAccent = accentCol
                    calloutTimer = 1.20f
                }
                // Bespoke 6-God Divine Skill choreography
                when (godPos) {
                    GodPosition.SEA_GOD -> {
                        spawnShockwave(target.x, target.y, 195f, 0.36f, Color(0xFF42E5FF), Color.White, 28, 0.52f)
                        spawnShockwave(target.x, target.y, 138f, 0.85f, Color(0xFFFFE57F), Color(0xFF42E5FF), 20, 0.42f)
                        spawnSlash(target.x, 0f, target.x, target.y + 32f, Color(0xFF42E5FF), width = 16f)
                        spawnSlash(source.x + 16f, source.y - 24f, target.x + 28f, target.y + 24f, Color(0xFFFFE57F), width = 13f)
                    }
                    GodPosition.ASURA_GOD -> {
                        spawnSlash(target.x - 76f, target.y - 68f, target.x + 76f, target.y + 68f, Color(0xFFFF3855), width = 18f)
                        spawnSlash(target.x + 74f, target.y - 64f, target.x - 74f, target.y + 64f, Color(0xFFFF90A4), width = 15f)
                        spawnLightning(source, target, Color(0xFFFF3855))
                        spawnShockwave(target.x, target.y, 185f, 0.80f, Color(0xFFFF3855), Color.White, 28, 0.50f)
                    }
                    GodPosition.ANGEL_GOD -> {
                        spawnSlash(target.x, 0f, target.x, target.y + 40f, Color(0xFFFFF4B8), width = 20f)
                        spawnSlash(target.x - 62f, target.y - 38f, target.x + 62f, target.y + 38f, Color(0xFFFFD859), width = 13f)
                        spawnShockwave(target.x, target.y, 190f, 0.40f, Color(0xFFFFD859), Color.White, 28, 0.52f)
                        spawnShockwave(heroPos.x, heroPos.y, 130f, 0.36f, Color(0xFFFFF4B8), Color.White, 18, 0.42f)
                    }
                    GodPosition.RAKSHASA_GOD -> {
                        spawnSlash(target.x - 68f, target.y + 42f, target.x + 68f, target.y - 46f, Color(0xFFD678FF), width = 16f)
                        spawnSlash(source.x + 14f, source.y - 16f, target.x + 24f, target.y + 18f, Color(0xFF72FF9A), width = 12f)
                        spawnShockwave(target.x, target.y, 180f, 0.88f, Color(0xFFC25EFF), Color(0xFF72FF9A), 24, 0.50f)
                    }
                    GodPosition.LIFE_GOD -> {
                        spawnShockwave(heroPos.x, heroPos.y + 12f, 180f, 0.34f, Color(0xFF4CE68A), Color.White, 24, 0.52f)
                        spawnShockwave(target.x, target.y, 170f, 0.45f, Color(0xFF7FFFD4), Color(0xFF4CE68A), 20, 0.48f)
                        spawnSlash(heroPos.x + 12f, heroPos.y - 20f, target.x + 22f, target.y + 22f, Color(0xFF7FFFD4), width = 13f)
                    }
                    GodPosition.DESTRUCTION_GOD -> {
                        spawnLightning(Offset(target.x - 42f, 0f), target, Color(0xFFD066FF))
                        spawnLightning(Offset(target.x + 42f, 0f), target, Color(0xFFFFFFFF))
                        spawnLightning(source, target, Color(0xFFAE8CFF))
                        spawnShockwave(target.x, target.y, 200f, 0.50f, Color(0xFFD066FF), Color.White, 28, 0.52f)
                    }
                    null -> {
                        spawnSlash(source.x + 10f, source.y - 36f, target.x + 28f, target.y + 32f, Color(0xFFFFE57F), width = 14f)
                        spawnSlash(target.x - 42f, target.y - 46f, target.x + 42f, target.y + 42f, event.element.glowColor, width = 11f)
                        spawnShockwave(target.x, target.y, 175f, 0.42f, Color(0xFFFFD859), Color.White, 24, 0.48f)
                    }
                }
                triggerShake(6.5f, 0.16f)
                val partShape = when (godPos) {
                    GodPosition.SEA_GOD -> ParticleShape.ICE_CRYSTAL
                    GodPosition.ASURA_GOD -> ParticleShape.PIXEL_SPARK_STREAK
                    GodPosition.ANGEL_GOD -> ParticleShape.FEATHER_PIXEL
                    GodPosition.RAKSHASA_GOD -> ParticleShape.PIXEL_RING_BUBBLE
                    GodPosition.LIFE_GOD -> ParticleShape.PIXEL_PETAL_LEAF
                    GodPosition.DESTRUCTION_GOD -> ParticleShape.GEAR_TOOTH_SHARD
                    null -> ParticleShape.PIXEL_DIAMOND_STAR
                }
                for (i in 0 until 76) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 95f + Random.nextFloat() * 255f
                    p.active = true
                    p.x = target.x + cos(a) * 16f
                    p.y = target.y + sin(a) * 14f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd - 42f
                    p.ax = 0f
                    p.ay = 95f
                    p.drag = 0.96f
                    p.size = 4.8f + Random.nextFloat() * 4.8f
                    p.life = 0f
                    p.maxLife = 0.46f + Random.nextFloat() * 0.40f
                    p.color = if (i % 3 == 0) Color.White else if (i % 2 == 0) accentCol else Color(0xFFFFE57F)
                    p.glowColor = accentCol
                    p.shape = if (i % 2 == 0) partShape else ParticleShape.PIXEL_DIAMOND_STAR
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 340f
                }
            }

            VfxKind.SUPER_ARTIFACT_SKILL -> {
                val artifact = event.superArtifact ?: SuperArtifact.SEA_GOD_TRIDENT
                val accentCol = Color(artifact.accentHex)
                heroLungeTimer = 0.30f
                enemyHitFlashTimer = 0.28f
                speedLinesCenterX = target.x
                speedLinesCenterY = target.y
                darkVignetteColor = event.godPosition?.let { Color(it.domainTintHex) } ?: accentCol
                darkVignetteTimer = 0.48f
                screenFlashColor = accentCol
                screenFlashMax = 0.24f
                screenFlashTimer = 0.24f
                lightPillarColor = accentCol
                lightPillarX = target.x
                lightPillarTimer = 0.56f
                secondaryPillarColor = Color.White
                secondaryPillarX = heroPos.x
                secondaryPillarTimer = 0.42f

                // Summon Giant Super Artifact Phantom on battlefield!
                artifactPhantomKind = artifact
                artifactPhantomPos = target
                artifactPhantomMax = 0.72f
                artifactPhantomTimer = 0.72f

                if (event.skillLabel.isNotBlank()) {
                    calloutText = "超神器解放 · ${event.skillLabel}"
                    calloutAccent = accentCol
                    calloutTimer = 1.30f
                }
                spawnShockwave(target.x, target.y, 210f, 0.42f, accentCol, Color.White, 32, 0.56f)
                spawnShockwave(target.x, target.y, 150f, 0.85f, Color(0xFFFFE57F), accentCol, 24, 0.46f)
                spawnSlash(target.x - 74f, target.y - 62f, target.x + 74f, target.y + 62f, accentCol, width = 18f)
                spawnSlash(target.x + 70f, target.y - 58f, target.x - 70f, target.y + 58f, Color.White, width = 14f)
                if (artifact == SuperArtifact.DESTRUCTION_SCEPTER || artifact == SuperArtifact.ASURA_DEMON_SWORD) {
                    spawnLightning(Offset(target.x, 0f), target, accentCol)
                    spawnLightning(source, target, Color.White)
                }
                triggerShake(6.5f, 0.16f)
                for (i in 0 until 92) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 110f + Random.nextFloat() * 310f
                    p.active = true
                    p.x = target.x + cos(a) * 18f
                    p.y = target.y + sin(a) * 16f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd - 52f
                    p.ax = 0f
                    p.ay = 110f
                    p.drag = 0.96f
                    p.size = 5.5f + Random.nextFloat() * 5.5f
                    p.life = 0f
                    p.maxLife = 0.50f + Random.nextFloat() * 0.44f
                    p.color = if (i % 3 == 0) Color.White else if (i % 2 == 0) accentCol else Color(0xFFFFE57F)
                    p.glowColor = accentCol
                    p.shape = when (i % 3) {
                        0 -> ParticleShape.PIXEL_DIAMOND_STAR
                        1 -> ParticleShape.PIXEL_SPARK_STREAK
                        else -> ParticleShape.GEAR_TOOTH_SHARD
                    }
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 420f
                }
            }

            VfxKind.SUPER_ARTIFACT_FOLLOWUP -> {
                enemyHitFlashTimer = 0.16f
                speedLinesCenterX = target.x
                speedLinesCenterY = target.y
                lightPillarColor = Color(0xFFFFD859)
                lightPillarX = target.x
                lightPillarTimer = 0.34f
                if (event.skillLabel.isNotBlank()) {
                    calloutText = "超神器追击 · ${event.skillLabel}"
                    calloutAccent = Color(0xFFFFD859)
                    calloutTimer = 1.0f
                }
                spawnSlash(source.x + 28f, source.y - 28f, target.x + 18f, target.y + 24f, Color(0xFFFFD859), width = 11f)
                spawnShockwave(target.x, target.y, 130f, 0.40f, Color(0xFFFFD859), Color.White, 18, 0.34f)
                triggerShake(5.0f, 0.12f)
                emitElementalImpact(event.element, source, target, intensity = 0.85f)
            }

            VfxKind.DOMAIN_EXPAND -> {
                val godPos = event.godPosition
                val accentCol = godPos?.let { Color(it.accentHex) } ?: event.element.glowColor
                speedLinesCenterX = heroPos.x
                speedLinesCenterY = heroPos.y
                darkVignetteColor = godPos?.let { Color(it.domainTintHex) } ?: event.element.color
                darkVignetteTimer = 0.46f
                lightPillarColor = accentCol
                lightPillarX = heroPos.x
                lightPillarTimer = 0.48f
                if (event.skillLabel.isNotBlank()) {
                    calloutText = "展开神域 · ${event.skillLabel}"
                    calloutAccent = accentCol
                    calloutTimer = 1.15f
                }
                spawnShockwave(heroPos.x, heroPos.y + 12f, 210f, 0.36f, accentCol, Color.White, 28, 0.56f)
                spawnShockwave(heroPos.x, heroPos.y + 12f, 148f, 0.36f, Color(0xFFFFE57F), Color.White, 20, 0.44f)
                triggerShake(4.5f, 0.14f)
                for (i in 0 until 54) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    p.active = true
                    p.x = heroPos.x + cos(a) * 48f
                    p.y = heroPos.y + 24f + sin(a) * 18f
                    p.vx = cos(a) * 32f
                    p.vy = -(75f + Random.nextFloat() * 125f)
                    p.ax = 0f
                    p.ay = -20f
                    p.drag = 0.98f
                    p.size = 4.2f + Random.nextFloat() * 3.5f
                    p.life = 0f
                    p.maxLife = 0.55f + Random.nextFloat() * 0.42f
                    p.color = if (i % 2 == 0) accentCol else Color(0xFFFFE57F)
                    p.glowColor = Color.White
                    p.shape = ParticleShape.PIXEL_DIAMOND_STAR
                }
            }
        }
    }

    private fun emitRingRiseColumn(heroPos: Offset, tier: RingTier, element: ElementType) {
        for (i in 0 until 44) {
            val p = acquireParticle()
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val rad = 32f + Random.nextFloat() * 34f
            p.active = true
            p.x = heroPos.x + cos(angle) * rad
            p.y = heroPos.y + 28f + sin(angle) * rad * 0.34f
            p.vx = cos(angle) * 26f
            p.vy = -(115f + Random.nextFloat() * 155f)
            p.ax = 0f
            p.ay = -30f
            p.drag = 0.97f
            p.size = 4.5f + Random.nextFloat() * 4f
            p.life = 0f
            p.maxLife = 0.48f + Random.nextFloat() * 0.38f
            p.color = if (i % 3 == 0) Color.White else if (i % 2 == 0) tier.primaryColor else element.color
            p.glowColor = tier.glowColor
            p.shape = if (i % 4 == 0) ParticleShape.GEAR_TOOTH_SHARD else ParticleShape.PIXEL_SQUARE
            p.rotation = Random.nextFloat() * 360f
            p.rotSpeed = 240f
        }
    }

    private fun emitElementalImpact(element: ElementType, from: Offset, target: Offset, intensity: Float) {
        val count = (52 * intensity).toInt().coerceIn(24, 90)
        when (element) {
            ElementType.GRASS -> {
                // Rising vine pillars + fluttering emerald 4x4 pixel leaves
                for (i in 0 until count) {
                    val p = acquireParticle()
                    p.active = true
                    val isVine = i < count / 3
                    p.x = target.x + (Random.nextFloat() - 0.5f) * 86f
                    p.y = if (isVine) target.y + 42f else target.y + (Random.nextFloat() - 0.5f) * 60f
                    p.vx = if (isVine) (Random.nextFloat() - 0.5f) * 25f else (Random.nextFloat() - 0.5f) * 190f
                    p.vy = if (isVine) -(150f + Random.nextFloat() * 110f) else -(40f + Random.nextFloat() * 130f)
                    p.ax = (Random.nextFloat() - 0.5f) * 110f
                    p.ay = if (isVine) 40f else 110f
                    p.drag = 0.96f
                    p.size = if (isVine) 6f else 5f
                    p.life = 0f
                    p.maxLife = 0.55f + Random.nextFloat() * 0.35f
                    p.color = if (i % 3 == 0) Color(0xFFB3FFC2) else element.color
                    p.glowColor = element.glowColor
                    p.shape = if (isVine) ParticleShape.PIXEL_SQUARE else ParticleShape.PIXEL_PETAL_LEAF
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = if (isVine) 0f else (Random.nextFloat() - 0.5f) * 200f
                }
            }

            ElementType.EARTH -> {
                // Heavy boulder rock chunks + ground quake fissures
                spawnShockwave(target.x, target.y + 34f, 125f, 0.32f, element.color, element.glowColor, 12, 0.42f)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    val a = -PI.toFloat() * Random.nextFloat()
                    val spd = 110f + Random.nextFloat() * 210f
                    p.active = true
                    p.x = target.x + (Random.nextFloat() - 0.5f) * 60f
                    p.y = target.y + 26f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd - 45f
                    p.ax = 0f
                    p.ay = 520f
                    p.drag = 0.98f
                    p.size = 6f + Random.nextFloat() * 6f
                    p.life = 0f
                    p.maxLife = 0.52f + Random.nextFloat() * 0.34f
                    p.color = if (i % 3 == 0) Color(0xFF7A5329) else element.color
                    p.glowColor = element.glowColor
                    p.shape = ParticleShape.PIXEL_SQUARE
                }
            }

            ElementType.FIRE -> {
                // Turbulent blazing firestorm embers + flame shockwave
                spawnShockwave(target.x, target.y, 115f, 0.85f, Color(0xFFFF5729), Color(0xFFFFE082), 18, 0.38f)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 65f + Random.nextFloat() * 195f
                    p.active = true
                    p.x = target.x + cos(a) * 18f
                    p.y = target.y + sin(a) * 18f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd - 95f
                    p.ax = (Random.nextFloat() - 0.5f) * 90f
                    p.ay = -180f
                    p.drag = 0.96f
                    p.size = 5f + Random.nextFloat() * 5.5f
                    p.life = 0f
                    p.maxLife = 0.44f + Random.nextFloat() * 0.40f
                    p.color = when (i % 4) {
                        0 -> Color(0xFFFFFFB3)
                        1 -> Color(0xFFFFB733)
                        else -> Color(0xFFFF4D1A)
                    }
                    p.glowColor = Color(0xFFFFD580)
                    p.shape = ParticleShape.PIXEL_SQUARE
                }
            }

            ElementType.ICE -> {
                // Six-fold crystalline frost burst + sparkling ice shards
                spawnShockwave(target.x, target.y, 110f, 0.92f, element.color, Color.White, 6, 0.44f)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    val sector = (i % 6) * (PI.toFloat() / 3f) + (Random.nextFloat() - 0.5f) * 0.25f
                    val spd = 90f + Random.nextFloat() * 210f
                    p.active = true
                    p.x = target.x
                    p.y = target.y
                    p.vx = cos(sector) * spd
                    p.vy = sin(sector) * spd
                    p.ax = 0f
                    p.ay = 65f
                    p.drag = 0.95f
                    p.size = 5.5f + Random.nextFloat() * 4.5f
                    p.life = 0f
                    p.maxLife = 0.50f + Random.nextFloat() * 0.35f
                    p.color = if (i % 3 == 0) Color.White else element.color
                    p.glowColor = Color(0xFFE0FAFF)
                    p.shape = ParticleShape.ICE_CRYSTAL
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = 180f
                }
            }

            ElementType.THUNDER -> {
                // Jagged stepped pixel lightning chains + high-speed ionized sparks
                repeat(3) { spawnLightning(from, target, Color(0xFFA78BFA)) }
                spawnLightning(from, target, Color.White)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 140f + Random.nextFloat() * 260f
                    p.active = true
                    p.x = target.x + (Random.nextFloat() - 0.5f) * 24f
                    p.y = target.y + (Random.nextFloat() - 0.5f) * 24f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd
                    p.ax = 0f
                    p.ay = 0f
                    p.drag = 0.92f
                    p.size = 5f + Random.nextFloat() * 3.5f
                    p.life = 0f
                    p.maxLife = 0.28f + Random.nextFloat() * 0.26f
                    p.color = if (i % 2 == 0) Color.White else element.color
                    p.glowColor = element.glowColor
                    p.shape = ParticleShape.PIXEL_SPARK_STREAK
                }
            }

            ElementType.WIND -> {
                // Horizontal slicing pixel wind blades + cyclone trails
                repeat(3) { idx ->
                    val dy = (idx - 1) * 26f
                    spawnSlash(target.x - 75f, target.y + dy + 14f, target.x + 75f, target.y + dy - 14f, element.color, 6f)
                }
                for (i in 0 until count) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = target.x - 70f + Random.nextFloat() * 50f
                    p.y = target.y + (Random.nextFloat() - 0.5f) * 75f
                    p.vx = 250f + Random.nextFloat() * 220f
                    p.vy = (Random.nextFloat() - 0.5f) * 65f
                    p.ax = 0f
                    p.ay = 0f
                    p.drag = 0.96f
                    p.size = 5f + Random.nextFloat() * 4f
                    p.life = 0f
                    p.maxLife = 0.34f + Random.nextFloat() * 0.26f
                    p.color = if (i % 3 == 0) Color.White else element.color
                    p.glowColor = element.glowColor
                    p.shape = ParticleShape.PIXEL_SPARK_STREAK
                }
            }

            ElementType.METAL -> {
                // Massive diagonal golden sword-qi slash beams + molten metal ricochet sparks
                spawnSlash(target.x - 68f, target.y - 64f, target.x + 68f, target.y + 64f, Color(0xFFFFE082), 11f)
                spawnSlash(target.x + 62f, target.y - 52f, target.x - 62f, target.y + 52f, Color.White, 7f)
                triggerShake(11f * intensity, 0.24f)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 160f + Random.nextFloat() * 290f
                    p.active = true
                    p.x = target.x
                    p.y = target.y
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd
                    p.ax = 0f
                    p.ay = 290f
                    p.drag = 0.95f
                    p.size = 5f + Random.nextFloat() * 4f
                    p.life = 0f
                    p.maxLife = 0.36f + Random.nextFloat() * 0.28f
                    p.color = if (i % 2 == 0) Color(0xFFFFE082) else Color.White
                    p.glowColor = element.glowColor
                    p.shape = ParticleShape.PIXEL_SPARK_STREAK
                }
            }

            ElementType.POISON -> {
                // Bubbling toxic emerald/violet spheres + acid splash
                spawnShockwave(target.x, target.y + 24f, 105f, 0.38f, Color(0xFF9B4DFF), Color(0xFF47D967), 14, 0.46f)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = target.x + (Random.nextFloat() - 0.5f) * 86f
                    p.y = target.y + 28f - Random.nextFloat() * 32f
                    p.vx = (Random.nextFloat() - 0.5f) * 60f
                    p.vy = -(55f + Random.nextFloat() * 115f)
                    p.ax = 0f
                    p.ay = -25f
                    p.drag = 0.97f
                    p.size = 6f + Random.nextFloat() * 6f
                    p.life = 0f
                    p.maxLife = 0.55f + Random.nextFloat() * 0.42f
                    p.color = if (i % 2 == 0) Color(0xFF9B4DFF) else Color(0xFF39C96E)
                    p.glowColor = Color(0xFFD9FF80)
                    p.shape = ParticleShape.PIXEL_RING_BUBBLE
                }
            }

            ElementType.LIGHT -> {
                // Descending golden holy pillar + drifting luminous pixel feathers
                lightPillarTimer = 0.36f
                lightPillarX = target.x
                spawnShockwave(target.x, target.y + 30f, 130f, 0.35f, Color(0xFFFFEC8C), Color.White, 20, 0.48f)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = target.x + (Random.nextFloat() - 0.5f) * 90f
                    p.y = target.y - 80f + Random.nextFloat() * 110f
                    p.vx = (Random.nextFloat() - 0.5f) * 95f
                    p.vy = -(20f + Random.nextFloat() * 85f)
                    p.ax = 0f
                    p.ay = 45f
                    p.drag = 0.97f
                    p.size = 5.5f + Random.nextFloat() * 4f
                    p.life = 0f
                    p.maxLife = 0.58f + Random.nextFloat() * 0.36f
                    p.color = if (i % 2 == 0) Color(0xFFFFF4B3) else Color.White
                    p.glowColor = Color(0xFFFFD859)
                    p.shape = if (i % 3 == 0) ParticleShape.PIXEL_DIAMOND_STAR else ParticleShape.FEATHER_PIXEL
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 180f
                }
            }

            ElementType.DARK -> {
                // Black-violet vortex implosion + retro CRT shadow vignette
                darkVignetteTimer = 0.38f
                spawnShockwave(target.x, target.y, 120f, 0.9f, Color(0xFF7B2CBF), Color(0xFFE0AAFF), 22, 0.45f)
                for (i in 0 until count) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val rad = 25f + Random.nextFloat() * 75f
                    p.active = true
                    p.x = target.x + cos(a) * rad
                    p.y = target.y + sin(a) * rad
                    // Tangential swirl + pull
                    p.vx = -sin(a) * 165f - cos(a) * 65f
                    p.vy = cos(a) * 165f - sin(a) * 65f
                    p.ax = 0f
                    p.ay = 0f
                    p.drag = 0.95f
                    p.size = 6f + Random.nextFloat() * 4f
                    p.life = 0f
                    p.maxLife = 0.45f + Random.nextFloat() * 0.32f
                    p.color = if (i % 3 == 0) Color(0xFF1A0933) else Color(0xFFB566FF)
                    p.glowColor = Color(0xFFE5B3FF)
                    p.shape = ParticleShape.PIXEL_SQUARE
                }
            }
        }
    }

    private fun emitSignatureArtVfx(
        soulId: String,
        element: ElementType,
        heroPos: Offset,
        enemyPos: Offset,
        intensity: Float
    ) {
        emitElementalImpact(element, heroPos, enemyPos, intensity = intensity)
        when (soulId) {
            "blue_silver_grass" -> {
                // Blue Silver Domain: verdant ground waves + rising vine petals + emerald bind pillar + hero heal halo
                screenFlashColor = Color(0xFFB3FFC2)
                screenFlashMax = 0.20f
                screenFlashTimer = 0.20f
                lightPillarColor = Color(0xFF4CE68A)
                lightPillarX = enemyPos.x
                lightPillarTimer = 0.44f
                secondaryPillarColor = Color(0xFFB3FFC2)
                secondaryPillarX = heroPos.x
                secondaryPillarTimer = 0.36f
                spawnShockwave(heroPos.x, heroPos.y + 18f, 210f, 0.32f, Color(0xFF4CE68A), Color(0xFFB3FFC2), 20, 0.54f)
                spawnShockwave(enemyPos.x, enemyPos.y + 14f, 155f, 0.40f, Color(0xFF4CE68A), Color.White, 24, 0.48f)
                triggerShake(10f, 0.26f)
                for (i in 0 until 72) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = heroPos.x + (enemyPos.x - heroPos.x) * Random.nextFloat() + (Random.nextFloat() - 0.5f) * 60f
                    p.y = enemyPos.y + 42f - Random.nextFloat() * 32f
                    p.vx = (Random.nextFloat() - 0.5f) * 75f
                    p.vy = -(95f + Random.nextFloat() * 190f)
                    p.ax = 0f
                    p.ay = -28f
                    p.drag = 0.98f
                    p.size = 5f + Random.nextFloat() * 5.5f
                    p.life = 0f
                    p.maxLife = 0.55f + Random.nextFloat() * 0.48f
                    p.color = if (i % 3 == 0) Color.White else if (i % 2 == 0) Color(0xFF5CE884) else Color(0xFFB3FFC2)
                    p.glowColor = Color(0xFF5CE884)
                    p.shape = if (i % 2 == 0) ParticleShape.PIXEL_PETAL_LEAF else ParticleShape.PIXEL_DIAMOND_STAR
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 260f
                }
            }
            "titan_ape" -> {
                // Titan Sky-Shatter: amber gravity crush vignette + meteor slam pillar + triple tectonic shockwaves
                darkVignetteColor = Color(0xFF1F1205)
                darkVignetteTimer = 0.42f
                lightPillarColor = Color(0xFFFFB85C)
                lightPillarX = enemyPos.x
                lightPillarTimer = 0.42f
                speedLinesColor = Color(0xFFFFB85C)
                speedLinesCenterX = enemyPos.x
                speedLinesCenterY = enemyPos.y
                speedLinesTimer = 0.36f
                spawnSlash(enemyPos.x, 0f, enemyPos.x, enemyPos.y + 28f, Color(0xFFFFB85C), width = 18f)
                spawnShockwave(enemyPos.x, enemyPos.y + 22f, 210f, 0.36f, Color(0xFFEBB05C), Color.White, 16, 0.54f)
                spawnShockwave(enemyPos.x, enemyPos.y + 22f, 145f, 0.36f, Color(0xFFFFD599), Color.White, 12, 0.42f)
                spawnShockwave(heroPos.x, heroPos.y, 130f, 0.80f, Color(0xFFFFB85C), Color(0xFFFFF0A8), 16, 0.40f)
                triggerShake(18f, 0.40f)
                for (i in 0 until 78) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * PI.toFloat() // upward hemisphere rock debris
                    val spd = 110f + Random.nextFloat() * 280f
                    p.active = true
                    p.x = enemyPos.x + (Random.nextFloat() - 0.5f) * 44f
                    p.y = enemyPos.y + 18f
                    p.vx = cos(a) * spd * (if (Random.nextBoolean()) 1f else -1f)
                    p.vy = -sin(a) * spd - 60f
                    p.ax = 0f
                    p.ay = 420f
                    p.drag = 0.97f
                    p.size = 6f + Random.nextFloat() * 7f
                    p.life = 0f
                    p.maxLife = 0.50f + Random.nextFloat() * 0.45f
                    p.color = if (i % 3 == 0) Color(0xFFFFE082) else Color(0xFFEBB05C)
                    p.glowColor = Color(0xFFFFD599)
                    p.shape = if (i % 2 == 0) ParticleShape.GEAR_TOOTH_SHARD else ParticleShape.PIXEL_SQUARE
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 420f
                }
            }
            "evil_phoenix" -> {
                // Phoenix Roar Strike: crimson flash + crossed phoenix-wing fire slashes + magma pillar + fire feathers
                screenFlashColor = Color(0xFFFF7A4D)
                screenFlashMax = 0.24f
                screenFlashTimer = 0.24f
                lightPillarColor = Color(0xFFFF5729)
                lightPillarX = enemyPos.x
                lightPillarTimer = 0.46f
                speedLinesColor = Color(0xFFFF7A4D)
                speedLinesCenterX = enemyPos.x
                speedLinesCenterY = enemyPos.y
                speedLinesTimer = 0.36f
                spawnSlash(enemyPos.x - 74f, enemyPos.y - 54f, enemyPos.x + 74f, enemyPos.y + 54f, Color(0xFFFF5729), width = 16f)
                spawnSlash(enemyPos.x + 74f, enemyPos.y - 54f, enemyPos.x - 74f, enemyPos.y + 54f, Color(0xFFFFD859), width = 14f)
                spawnShockwave(enemyPos.x, enemyPos.y, 190f, 0.82f, Color(0xFFFF5729), Color(0xFFFFE082), 24, 0.50f)
                spawnShockwave(heroPos.x, heroPos.y, 135f, 0.45f, Color(0xFFFF7A4D), Color.White, 20, 0.42f)
                triggerShake(15f, 0.35f)
                for (i in 0 until 88) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 90f + Random.nextFloat() * 270f
                    p.active = true
                    p.x = enemyPos.x + cos(a) * 16f
                    p.y = enemyPos.y + sin(a) * 16f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd - 120f
                    p.ax = 0f
                    p.ay = -65f
                    p.drag = 0.96f
                    p.size = 5.5f + Random.nextFloat() * 6f
                    p.life = 0f
                    p.maxLife = 0.50f + Random.nextFloat() * 0.45f
                    p.color = if (i % 3 == 0) Color(0xFFFFF0A8) else if (i % 2 == 0) Color(0xFFFF5729) else Color(0xFFFF9800)
                    p.glowColor = Color(0xFFFFB28A)
                    p.shape = if (i % 2 == 0) ParticleShape.FEATHER_PIXEL else ParticleShape.PIXEL_SPARK_STREAK
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 320f
                }
            }
            "ice_scorpion" -> {
                // Eternal Permafrost Domain: arctic ice flash + glacial pillar + frost cross-slash + crystal storm
                screenFlashColor = Color(0xFFC2F3FF)
                screenFlashMax = 0.24f
                screenFlashTimer = 0.24f
                lightPillarColor = Color(0xFF6BE8FF)
                lightPillarX = enemyPos.x
                lightPillarTimer = 0.48f
                spawnSlash(heroPos.x + 10f, heroPos.y - 20f, enemyPos.x + 40f, enemyPos.y + 18f, Color(0xFF6BE8FF), width = 14f)
                spawnShockwave(enemyPos.x, enemyPos.y, 185f, 0.85f, Color(0xFF6BE8FF), Color.White, 18, 0.52f)
                spawnShockwave(enemyPos.x, enemyPos.y + 16f, 140f, 0.36f, Color(0xFFC2F3FF), Color.White, 12, 0.44f)
                triggerShake(13f, 0.30f)
                for (i in 0 until 84) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 85f + Random.nextFloat() * 240f
                    p.active = true
                    p.x = enemyPos.x + cos(a) * 18f
                    p.y = enemyPos.y + sin(a) * 18f
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd - 20f
                    p.ax = 0f
                    p.ay = 90f
                    p.drag = 0.96f
                    p.size = 5.5f + Random.nextFloat() * 6f
                    p.life = 0f
                    p.maxLife = 0.52f + Random.nextFloat() * 0.46f
                    p.color = if (i % 3 == 0) Color.White else Color(0xFF6BE8FF)
                    p.glowColor = Color(0xFFC2F3FF)
                    p.shape = if (i % 2 == 0) ParticleShape.ICE_CRYSTAL else ParticleShape.PIXEL_DIAMOND_STAR
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 340f
                }
            }
            "blue_lightning_dragon" -> {
                // True Dragon Wrath Thunder: storm vignette + 4 heavenly zig-zag thunderbolts + triple shockwaves
                darkVignetteColor = Color(0xFF120A2E)
                darkVignetteTimer = 0.44f
                screenFlashColor = Color(0xFFD1C4FF)
                screenFlashMax = 0.22f
                screenFlashTimer = 0.22f
                speedLinesColor = Color(0xFFB59CFF)
                speedLinesCenterX = enemyPos.x
                speedLinesCenterY = enemyPos.y
                speedLinesTimer = 0.36f
                spawnLightning(Offset(enemyPos.x - 36f, 0f), enemyPos, Color(0xFFB59CFF))
                spawnLightning(Offset(enemyPos.x + 36f, 0f), enemyPos, Color(0xFFFFFFFF))
                spawnLightning(heroPos, enemyPos, Color(0xFF9E8CFF))
                spawnLightning(Offset(enemyPos.x, 0f), Offset(enemyPos.x, enemyPos.y + 20f), Color(0xFF6BE8FF))
                spawnShockwave(enemyPos.x, enemyPos.y, 190f, 0.84f, Color(0xFFB59CFF), Color.White, 24, 0.50f)
                spawnShockwave(enemyPos.x, enemyPos.y + 18f, 150f, 0.36f, Color(0xFF6BE8FF), Color.White, 20, 0.42f)
                triggerShake(16f, 0.38f)
                for (i in 0 until 82) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 120f + Random.nextFloat() * 310f
                    p.active = true
                    p.x = enemyPos.x
                    p.y = enemyPos.y
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd
                    p.ax = 0f
                    p.ay = 60f
                    p.drag = 0.95f
                    p.size = 5f + Random.nextFloat() * 5.5f
                    p.life = 0f
                    p.maxLife = 0.40f + Random.nextFloat() * 0.36f
                    p.color = if (i % 3 == 0) Color.White else if (i % 2 == 0) Color(0xFFB59CFF) else Color(0xFF6BE8FF)
                    p.glowColor = Color(0xFFD1C4FF)
                    p.shape = if (i % 2 == 0) ParticleShape.PIXEL_SPARK_STREAK else ParticleShape.PIXEL_DIAMOND_STAR
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 480f
                }
            }
            "swift_swallow" -> {
                // Gale Afterimage: 5 crisscrossing cyan-gold hyper-slashes + speed-lines + hero evasion aura
                speedLinesColor = Color(0xFF5AF0D6)
                speedLinesCenterX = enemyPos.x
                speedLinesCenterY = enemyPos.y
                speedLinesTimer = 0.38f
                spawnSlash(enemyPos.x - 82f, enemyPos.y - 46f, enemyPos.x + 82f, enemyPos.y + 42f, Color(0xFF5AF0D6), width = 12f)
                spawnSlash(enemyPos.x + 78f, enemyPos.y - 52f, enemyPos.x - 78f, enemyPos.y + 46f, Color(0xFFB5FFF0), width = 12f)
                spawnSlash(enemyPos.x - 88f, enemyPos.y + 6f, enemyPos.x + 88f, enemyPos.y - 12f, Color(0xFFFFECA8), width = 11f)
                spawnSlash(heroPos.x, heroPos.y - 10f, enemyPos.x, enemyPos.y - 26f, Color(0xFF5AF0D6), width = 9f)
                spawnSlash(heroPos.x, heroPos.y + 12f, enemyPos.x, enemyPos.y + 24f, Color(0xFFB5FFF0), width = 9f)
                spawnShockwave(heroPos.x, heroPos.y, 130f, 0.42f, Color(0xFF5AF0D6), Color.White, 20, 0.44f)
                spawnShockwave(enemyPos.x, enemyPos.y, 165f, 0.86f, Color(0xFF5AF0D6), Color(0xFFB5FFF0), 24, 0.44f)
                triggerShake(11f, 0.26f)
                for (i in 0 until 72) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = heroPos.x + (enemyPos.x - heroPos.x) * Random.nextFloat()
                    p.y = enemyPos.y + (Random.nextFloat() - 0.5f) * 76f
                    p.vx = 240f + Random.nextFloat() * 260f
                    p.vy = (Random.nextFloat() - 0.5f) * 90f
                    p.ax = 0f
                    p.ay = 0f
                    p.drag = 0.96f
                    p.size = 5f + Random.nextFloat() * 4.5f
                    p.life = 0f
                    p.maxLife = 0.36f + Random.nextFloat() * 0.30f
                    p.color = if (i % 3 == 0) Color.White else Color(0xFF5AF0D6)
                    p.glowColor = Color(0xFFB5FFF0)
                    p.shape = if (i % 2 == 0) ParticleShape.PIXEL_SPARK_STREAK else ParticleShape.FEATHER_PIXEL
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 320f
                }
            }
            "jade_phosphor_serpent" -> {
                // Jade Phosphor Venom Array: toxic purple-green vignette + corrosive fountain bubbles + venom beam
                darkVignetteColor = Color(0xFF160826)
                darkVignetteTimer = 0.44f
                lightPillarColor = Color(0xFFC68BFF)
                lightPillarX = enemyPos.x
                lightPillarTimer = 0.44f
                spawnSlash(heroPos.x + 14f, heroPos.y - 16f, enemyPos.x, enemyPos.y, Color(0xFFC68BFF), width = 14f)
                spawnShockwave(enemyPos.x, enemyPos.y + 14f, 185f, 0.40f, Color(0xFFC68BFF), Color(0xFF5CE884), 20, 0.52f)
                spawnShockwave(enemyPos.x, enemyPos.y, 130f, 0.85f, Color(0xFF5CE884), Color(0xFFE0B8FF), 16, 0.44f)
                triggerShake(12f, 0.30f)
                for (i in 0 until 82) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = enemyPos.x + (Random.nextFloat() - 0.5f) * 68f
                    p.y = enemyPos.y + 26f - Random.nextFloat() * 24f
                    p.vx = (Random.nextFloat() - 0.5f) * 140f
                    p.vy = -(80f + Random.nextFloat() * 220f)
                    p.ax = 0f
                    p.ay = 70f
                    p.drag = 0.97f
                    p.size = 6f + Random.nextFloat() * 7f
                    p.life = 0f
                    p.maxLife = 0.55f + Random.nextFloat() * 0.45f
                    p.color = if (i % 3 == 0) Color(0xFF5CE884) else Color(0xFFC68BFF)
                    p.glowColor = Color(0xFFE0B8FF)
                    p.shape = if (i % 2 == 0) ParticleShape.PIXEL_RING_BUBBLE else ParticleShape.PIXEL_DIAMOND_STAR
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 240f
                }
            }
            "six_winged_angel" -> {
                // Angel Domain: golden divine flash + heavenly judgment pillar + falling golden feathers + hero sanctuary halo
                screenFlashColor = Color(0xFFFFF8CC)
                screenFlashMax = 0.26f
                screenFlashTimer = 0.26f
                lightPillarColor = Color(0xFFFFF3A8)
                lightPillarX = enemyPos.x
                lightPillarTimer = 0.54f
                secondaryPillarColor = Color(0xFFFFD859)
                secondaryPillarX = heroPos.x
                secondaryPillarTimer = 0.44f
                spawnSlash(enemyPos.x, 0f, enemyPos.x, enemyPos.y + 34f, Color(0xFFFFF3A8), width = 18f)
                spawnShockwave(enemyPos.x, enemyPos.y, 195f, 0.85f, Color(0xFFFFD859), Color.White, 28, 0.54f)
                spawnShockwave(heroPos.x, heroPos.y + 14f, 150f, 0.36f, Color(0xFFFFF3A8), Color.White, 20, 0.48f)
                triggerShake(13f, 0.32f)
                for (i in 0 until 88) {
                    val p = acquireParticle()
                    p.active = true
                    p.x = (if (i < 60) enemyPos.x else heroPos.x) + (Random.nextFloat() - 0.5f) * 90f
                    p.y = Random.nextFloat() * (enemyPos.y + 20f)
                    p.vx = (Random.nextFloat() - 0.5f) * 85f
                    p.vy = 55f + Random.nextFloat() * 140f
                    p.ax = 0f
                    p.ay = 25f
                    p.drag = 0.98f
                    p.size = 6f + Random.nextFloat() * 5.5f
                    p.life = 0f
                    p.maxLife = 0.58f + Random.nextFloat() * 0.52f
                    p.color = if (i % 3 == 0) Color.White else Color(0xFFFFE57F)
                    p.glowColor = Color(0xFFFFF8CC)
                    p.shape = if (i % 2 == 0) ParticleShape.FEATHER_PIXEL else ParticleShape.PIXEL_DIAMOND_STAR
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 200f
                }
            }
            else -> { // spirit_eyes — Soul Shock
                darkVignetteColor = Color(0xFF140529)
                darkVignetteTimer = 0.48f
                screenFlashColor = Color(0xFFDFB8FF)
                screenFlashMax = 0.22f
                screenFlashTimer = 0.22f
                speedLinesColor = Color(0xFFC291FF)
                speedLinesCenterX = enemyPos.x
                speedLinesCenterY = enemyPos.y
                speedLinesTimer = 0.40f
                spawnSlash(heroPos.x + 12f, heroPos.y - 16f, enemyPos.x + 24f, enemyPos.y - 8f, Color(0xFFC291FF), width = 16f)
                spawnLightning(heroPos, enemyPos, Color(0xFFDFB8FF))
                spawnShockwave(enemyPos.x, enemyPos.y, 195f, 0.88f, Color(0xFFC291FF), Color.White, 24, 0.52f)
                spawnShockwave(enemyPos.x, enemyPos.y, 125f, 0.48f, Color(0xFFFFD859), Color.White, 16, 0.42f)
                triggerShake(15f, 0.34f)
                for (i in 0 until 82) {
                    val p = acquireParticle()
                    val a = Random.nextFloat() * 2f * PI.toFloat()
                    val spd = 95f + Random.nextFloat() * 270f
                    p.active = true
                    p.x = enemyPos.x
                    p.y = enemyPos.y
                    p.vx = cos(a) * spd
                    p.vy = sin(a) * spd
                    p.ax = 0f
                    p.ay = 0f
                    p.drag = 0.95f
                    p.size = 5.5f + Random.nextFloat() * 6f
                    p.life = 0f
                    p.maxLife = 0.48f + Random.nextFloat() * 0.42f
                    p.color = if (i % 3 == 0) Color(0xFFFFECA8) else Color(0xFFC291FF)
                    p.glowColor = Color(0xFFDFB8FF)
                    p.shape = if (i % 2 == 0) ParticleShape.PIXEL_DIAMOND_STAR else ParticleShape.PIXEL_RING_BUBBLE
                    p.rotation = Random.nextFloat() * 360f
                    p.rotSpeed = (Random.nextFloat() - 0.5f) * 420f
                }
            }
        }
    }

    fun triggerShake(magnitude: Float, duration: Float) {
        shakeMagnitude = maxOf(shakeMagnitude, magnitude.coerceAtMost(6.5f))
        shakeTimer = maxOf(shakeTimer, duration.coerceAtMost(0.16f))
    }

    fun update(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)

        if (shakeTimer > 0f) {
            shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)
            if (shakeTimer == 0f) shakeMagnitude = 0f
        }
        if (enemyHitFlashTimer > 0f) enemyHitFlashTimer = (enemyHitFlashTimer - dt).coerceAtLeast(0f)
        if (heroHitFlashTimer > 0f) heroHitFlashTimer = (heroHitFlashTimer - dt).coerceAtLeast(0f)
        if (heroLungeTimer > 0f) heroLungeTimer = (heroLungeTimer - dt).coerceAtLeast(0f)
        if (enemyLungeTimer > 0f) enemyLungeTimer = (enemyLungeTimer - dt).coerceAtLeast(0f)
        if (darkVignetteTimer > 0f) darkVignetteTimer = (darkVignetteTimer - dt).coerceAtLeast(0f)
        if (lightPillarTimer > 0f) lightPillarTimer = (lightPillarTimer - dt).coerceAtLeast(0f)
        if (secondaryPillarTimer > 0f) secondaryPillarTimer = (secondaryPillarTimer - dt).coerceAtLeast(0f)
        if (screenFlashTimer > 0f) screenFlashTimer = (screenFlashTimer - dt).coerceAtLeast(0f)
        if (speedLinesTimer > 0f) speedLinesTimer = (speedLinesTimer - dt).coerceAtLeast(0f)
        if (calloutTimer > 0f) calloutTimer = (calloutTimer - dt).coerceAtLeast(0f)
        if (artifactPhantomTimer > 0f) {
            artifactPhantomTimer = (artifactPhantomTimer - dt).coerceAtLeast(0f)
            if (artifactPhantomTimer == 0f) artifactPhantomKind = null
        }
        if (castRingTimer > 0f) {
            castRingTimer = (castRingTimer - dt).coerceAtLeast(0f)
            if (castRingTimer == 0f) activeCastRingIndex = -1
        }

        var count = 0
        for (p in particles) {
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
                continue
            }
            p.vx += p.ax * dt
            p.vy += p.ay * dt
            // Frame-rate independent exponential damping normalized to 60Hz
            val damp = p.drag.toDouble().pow((dt * 60f).toDouble()).toFloat()
            p.vx *= damp
            p.vy *= damp
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rotation += p.rotSpeed * dt
            count++
        }
        activeParticleCount = count

        for (sw in shockwaves) {
            if (!sw.active) continue
            sw.life += dt
            if (sw.life >= sw.maxLife) {
                sw.active = false
            } else {
                val t = sw.life / sw.maxLife
                val eased = 1f - (1f - t) * (1f - t)
                sw.radius = sw.maxRadius * (0.15f + 0.85f * eased)
                sw.rot += dt * 4.5f
            }
        }

        for (arc in lightningArcs) {
            if (!arc.active) continue
            arc.life += dt
            if (arc.life >= arc.maxLife) arc.active = false
        }

        for (b in slashBeams) {
            if (!b.active) continue
            b.life += dt
            if (b.life >= b.maxLife) b.active = false
        }
    }

    fun DrawScope.renderOverlay() {
        if (size.width <= 1f || size.height <= 1f) return
        // Giant Super Artifact Phantom overlay (when active)
        val activeArtifact = artifactPhantomKind
        if (activeArtifact != null && artifactPhantomTimer > 0f) {
            val progress = 1f - (artifactPhantomTimer / artifactPhantomMax.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            with(PixelDivineArmorRenderer) {
                drawSuperArtifactPhantom(
                    artifact = activeArtifact,
                    targetPos = artifactPhantomPos,
                    progress = progress,
                    scale = scaleFactor
                )
            }
        }

        // Primary & Secondary Feathered Light Shafts (soft horizontal edge falloff, no hard rectangles)
        if (lightPillarTimer > 0f) {
            val a = (lightPillarTimer / 0.44f).coerceIn(0f, 1f)
            val w = 68f * (0.65f + 0.35f * a)
            val shaftBrush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    lightPillarColor.copy(alpha = 0.22f * a),
                    Color.White.copy(alpha = 0.34f * a),
                    lightPillarColor.copy(alpha = 0.22f * a),
                    Color.Transparent
                ),
                startX = lightPillarX - w / 2f,
                endX = lightPillarX + w / 2f
            )
            drawRect(
                brush = shaftBrush,
                topLeft = Offset(lightPillarX - w / 2f, 0f),
                size = Size(w, size.height),
                blendMode = BlendMode.Plus
            )
        }
        if (secondaryPillarTimer > 0f) {
            val a = (secondaryPillarTimer / 0.44f).coerceIn(0f, 1f)
            val w = 54f * (0.65f + 0.35f * a)
            val shaftBrush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    secondaryPillarColor.copy(alpha = 0.18f * a),
                    Color.White.copy(alpha = 0.28f * a),
                    secondaryPillarColor.copy(alpha = 0.18f * a),
                    Color.Transparent
                ),
                startX = secondaryPillarX - w / 2f,
                endX = secondaryPillarX + w / 2f
            )
            drawRect(
                brush = shaftBrush,
                topLeft = Offset(secondaryPillarX - w / 2f, 0f),
                size = Size(w, size.height),
                blendMode = BlendMode.Plus
            )
        }

        // Refined radial corner vignette (keeps center crisp and free of dark scanlines)
        if (darkVignetteTimer > 0f) {
            val a = (darkVignetteTimer / 0.44f).coerceIn(0f, 1f)
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val radius = (size.maxDimension * 0.76f).coerceAtLeast(1f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        darkVignetteColor.copy(alpha = 0.28f * a)
                    ),
                    center = center,
                    radius = radius
                )
            )
        }

        // Localized soft impact glow near strike target (no harsh full-screen white wash or stick speedlines)
        if (screenFlashTimer > 0f) {
            val a = (screenFlashTimer / screenFlashMax.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
            val fx = if (speedLinesCenterX > 1f) speedLinesCenterX else size.width * 0.70f
            val fy = if (speedLinesCenterY > 1f) speedLinesCenterY else size.height * 0.52f
            val glowRadius = (size.minDimension * 0.52f).coerceAtLeast(1f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        screenFlashColor.copy(alpha = 0.18f * a * a),
                        screenFlashColor.copy(alpha = 0.06f * a * a),
                        Color.Transparent
                    ),
                    center = Offset(fx, fy),
                    radius = glowRadius
                ),
                blendMode = BlendMode.Plus
            )
        }

        // Smooth thin elliptical expanding shockwave ripples (replaces coarse sawtooth polygons)
        for (sw in shockwaves) {
            if (!sw.active) continue
            val alpha = (1f - sw.life / sw.maxLife).coerceIn(0f, 1f)
            val rx = sw.radius.coerceAtLeast(1f)
            val ry = (sw.radius * sw.tiltY).coerceAtLeast(1f)
            val topLeft = Offset(sw.x - rx, sw.y - ry)
            val ovalSize = Size(rx * 2f, ry * 2f)
            drawOval(
                color = sw.glowColor.copy(alpha = alpha * 0.42f),
                topLeft = topLeft,
                size = ovalSize,
                style = Stroke(width = 4.8f * alpha + 1.1f),
                blendMode = BlendMode.Plus
            )
            drawOval(
                color = sw.color.copy(alpha = alpha * 0.88f),
                topLeft = topLeft,
                size = ovalSize,
                style = Stroke(width = 1.9f * alpha + 0.7f),
                blendMode = BlendMode.Plus
            )
        }

        // Crisp lightning arcs reusing scratchArcPath (zero Path allocation)
        for (arc in lightningArcs) {
            if (!arc.active || arc.points.size < 2) continue
            val alpha = (1f - arc.life / arc.maxLife).coerceIn(0f, 1f)
            scratchArcPath.reset()
            scratchArcPath.moveTo(arc.points[0].x, arc.points[0].y)
            for (i in 1 until arc.points.size) {
                scratchArcPath.lineTo(arc.points[i].x, arc.points[i].y)
            }
            drawPath(
                scratchArcPath,
                color = arc.color.copy(alpha = alpha * 0.55f),
                style = Stroke(width = 6.5f * alpha + 1f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                blendMode = BlendMode.Plus
            )
            drawPath(
                scratchArcPath,
                color = Color.White.copy(alpha = alpha * 0.92f),
                style = Stroke(width = 2.2f * alpha + 0.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                blendMode = BlendMode.Plus
            )
        }

        // Sleek tapered curved crescent blade slashes reusing scratchPath (replaces flat square bars)
        for (b in slashBeams) {
            if (!b.active) continue
            val progress = (b.life / b.maxLife).coerceIn(0f, 1f)
            val alpha = (1f - progress * progress).coerceIn(0f, 1f)
            val dx = b.x1 - b.x0
            val dy = b.y1 - b.y0
            val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len
            val bow = (len * 0.19f).coerceIn(10f, 36f)
            val midX = (b.x0 + b.x1) * 0.5f + nx * bow
            val midY = (b.y0 + b.y1) * 0.5f + ny * bow
            val innerMidX = (b.x0 + b.x1) * 0.5f + nx * (bow * 0.42f)
            val innerMidY = (b.y0 + b.y1) * 0.5f + ny * (bow * 0.42f)

            scratchPath.reset()
            scratchPath.moveTo(b.x0, b.y0)
            scratchPath.quadraticTo(midX, midY, b.x1, b.y1)
            scratchPath.quadraticTo(innerMidX, innerMidY, b.x0, b.y0)
            scratchPath.close()

            drawPath(
                path = scratchPath,
                color = b.color.copy(alpha = alpha * 0.48f),
                blendMode = BlendMode.Plus
            )
            drawPath(
                path = scratchPath,
                color = b.color.copy(alpha = alpha * 0.72f),
                style = Stroke(width = (b.width * 0.55f * alpha).coerceAtLeast(1.2f), cap = StrokeCap.Round, join = StrokeJoin.Round),
                blendMode = BlendMode.Plus
            )
            scratchArcPath.reset()
            scratchArcPath.moveTo(b.x0, b.y0)
            scratchArcPath.quadraticTo(midX, midY, b.x1, b.y1)
            drawPath(
                path = scratchArcPath,
                color = Color.White.copy(alpha = alpha * 0.94f),
                style = Stroke(width = (b.width * 0.28f * alpha).coerceAtLeast(1.0f), cap = StrokeCap.Round),
                blendMode = BlendMode.Plus
            )
        }

        // High-FPS pixel particles (additive dual-pass bloom + sharp radiant core)
        for (p in particles) {
            if (!p.active) continue
            val progress = (p.life / p.maxLife).coerceIn(0f, 1f)
            val alpha = (1f - progress * progress).coerceIn(0f, 1f)
            val s = p.size * scaleFactor * (1f - progress * 0.32f)
            val px = if (p.snapToGrid) floor(p.x / 2f) * 2f else p.x
            val py = if (p.snapToGrid) floor(p.y / 2f) * 2f else p.y

            when (p.shape) {
                ParticleShape.PIXEL_SQUARE -> {
                    drawRect(
                        color = p.glowColor.copy(alpha = alpha * 0.42f),
                        topLeft = Offset(px - s * 1.15f, py - s * 1.15f),
                        size = Size(s * 2.3f, s * 2.3f),
                        blendMode = BlendMode.Plus
                    )
                    drawRect(
                        color = p.color.copy(alpha = alpha),
                        topLeft = Offset(px - s / 2f, py - s / 2f),
                        size = Size(s, s),
                        blendMode = BlendMode.Plus
                    )
                }

                ParticleShape.PIXEL_SPARK_STREAK -> {
                    val tx = px - p.vx * 0.032f
                    val ty = py - p.vy * 0.032f
                    drawLine(
                        color = p.glowColor.copy(alpha = alpha * 0.55f),
                        start = Offset(px, py),
                        end = Offset(tx, ty),
                        strokeWidth = s * 1.45f,
                        cap = StrokeCap.Square,
                        blendMode = BlendMode.Plus
                    )
                    drawLine(
                        color = p.color.copy(alpha = alpha),
                        start = Offset(px, py),
                        end = Offset(tx, ty),
                        strokeWidth = (s * 0.65f).coerceAtLeast(2f),
                        cap = StrokeCap.Square,
                        blendMode = BlendMode.Plus
                    )
                }

                ParticleShape.PIXEL_RING_BUBBLE -> {
                    drawRect(
                        color = p.color.copy(alpha = alpha * 0.92f),
                        topLeft = Offset(px - s / 2f, py - s / 2f),
                        size = Size(s, s),
                        style = Stroke(width = 2.2f),
                        blendMode = BlendMode.Plus
                    )
                    drawRect(
                        color = p.glowColor.copy(alpha = alpha * 0.7f),
                        topLeft = Offset(px - s * 0.25f, py - s * 0.25f),
                        size = Size(s * 0.3f, s * 0.3f),
                        blendMode = BlendMode.Plus
                    )
                }

                ParticleShape.GEAR_TOOTH_SHARD -> {
                    withTransform({
                        translate(px, py)
                        rotate(p.rotation, Offset.Zero)
                    }) {
                        scratchPath.reset()
                        scratchPath.moveTo(-s * 0.65f, s * 0.55f)
                        scratchPath.lineTo(0f, -s * 0.92f)
                        scratchPath.lineTo(s * 0.72f, s * 0.15f)
                        scratchPath.lineTo(s * 0.2f, s * 0.65f)
                        scratchPath.close()
                        drawPath(scratchPath, color = p.glowColor.copy(alpha = alpha * 0.55f), style = Stroke(width = 3.5f), blendMode = BlendMode.Plus)
                        drawPath(scratchPath, color = p.color.copy(alpha = alpha), blendMode = BlendMode.Plus)
                    }
                }

                ParticleShape.ICE_CRYSTAL -> {
                    drawRect(
                        color = p.glowColor.copy(alpha = alpha * 0.52f),
                        topLeft = Offset(px - s, py - s * 0.3f),
                        size = Size(s * 2f, s * 0.6f),
                        blendMode = BlendMode.Plus
                    )
                    drawRect(
                        color = p.color.copy(alpha = alpha),
                        topLeft = Offset(px - s * 0.3f, py - s),
                        size = Size(s * 0.6f, s * 2f),
                        blendMode = BlendMode.Plus
                    )
                    drawRect(
                        color = Color.White.copy(alpha = alpha),
                        topLeft = Offset(px - s * 0.35f, py - s * 0.35f),
                        size = Size(s * 0.7f, s * 0.7f),
                        blendMode = BlendMode.Plus
                    )
                }

                ParticleShape.FEATHER_PIXEL -> {
                    withTransform({
                        translate(px, py)
                        rotate(p.rotation, Offset.Zero)
                    }) {
                        drawRect(
                            color = p.glowColor.copy(alpha = alpha * 0.50f),
                            topLeft = Offset(-s * 0.9f, -s * 0.35f),
                            size = Size(s * 1.8f, s * 0.7f),
                            blendMode = BlendMode.Plus
                        )
                        drawRect(
                            color = p.color.copy(alpha = alpha),
                            topLeft = Offset(-s * 0.7f, -s * 0.25f),
                            size = Size(s * 1.4f, s * 0.5f),
                            blendMode = BlendMode.Plus
                        )
                    }
                }

                ParticleShape.PIXEL_DIAMOND_STAR -> {
                    withTransform({
                        translate(px, py)
                        rotate(p.rotation, Offset.Zero)
                    }) {
                        scratchPath.reset()
                        scratchPath.moveTo(0f, -s * 1.15f)
                        scratchPath.lineTo(s * 0.68f, 0f)
                        scratchPath.lineTo(0f, s * 1.15f)
                        scratchPath.lineTo(-s * 0.68f, 0f)
                        scratchPath.close()
                        drawPath(scratchPath, color = p.glowColor.copy(alpha = alpha * 0.58f), style = Stroke(width = 2.6f), blendMode = BlendMode.Plus)
                        drawPath(scratchPath, color = p.color.copy(alpha = alpha), blendMode = BlendMode.Plus)
                    }
                }

                ParticleShape.PIXEL_PETAL_LEAF -> {
                    withTransform({
                        translate(px, py)
                        rotate(p.rotation, Offset.Zero)
                    }) {
                        drawRect(
                            color = p.glowColor.copy(alpha = alpha * 0.44f),
                            topLeft = Offset(-s * 0.85f, -s * 0.30f),
                            size = Size(s * 1.7f, s * 0.60f),
                            blendMode = BlendMode.Plus
                        )
                        drawRect(
                            color = p.color.copy(alpha = alpha),
                            topLeft = Offset(-s * 0.55f, -s * 0.20f),
                            size = Size(s * 1.1f, s * 0.40f),
                            blendMode = BlendMode.Plus
                        )
                        drawRect(
                            color = Color.White.copy(alpha = alpha * 0.75f),
                            topLeft = Offset(s * 0.20f, -s * 0.14f),
                            size = Size(s * 0.32f, s * 0.28f),
                            blendMode = BlendMode.Plus
                        )
                    }
                }
            }
        }
    }
}
