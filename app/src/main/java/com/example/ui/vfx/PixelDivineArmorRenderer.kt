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
import com.example.model.DivineArmor
import com.example.model.SuperArtifact
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft pixel Divine Armor & Giant Super Artifact Phantom Renderer:
 * - Draws back-layer wings/halos/cloaks behind the 32x32 Hero sprite
 * - Draws front-layer divine crowns, pauldrons, breastplate emblems & aura filigree on top of Hero
 * - Draws giant animated Super Artifact phantoms during active Artifact Ultimate casts
 */
object PixelDivineArmorRenderer {

    private val scratchPath = Path()
    private val scratchPath2 = Path()

    /** Back layer drawn BEFORE the hero sprite (wings, celestial halos, flowing divine cloaks). */
    fun DrawScope.drawDivineArmorBackLayer(
        armor: DivineArmor,
        center: Offset,
        unit: Float,
        animPhase: Float,
        alpha: Float = 1f
    ) {
        if (size.width <= 1f || size.height <= 1f) return
        val primary = Color(armor.primaryHex)
        val accent = Color(armor.accentHex)
        val pulse = 0.88f + 0.12f * sin(animPhase * 3.2f)

        // Sacred divine halo disk behind hero
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.30f * alpha * pulse),
                    accent.copy(alpha = 0.14f * alpha),
                    Color.Transparent
                ),
                center = Offset(center.x, center.y - unit * 2f),
                radius = unit * 19.5f
            ),
            radius = unit * 19.5f,
            center = Offset(center.x, center.y - unit * 2f),
            blendMode = BlendMode.Plus
        )

        when (armor) {
            DivineArmor.SEA_GOD_ARMOR -> {
                // Ocean-gold halo ring + twin translucent azure tide-wing fins
                drawCircle(
                    color = accent.copy(alpha = 0.55f * alpha),
                    radius = unit * 13.8f,
                    center = Offset(center.x, center.y - unit * 4.5f),
                    style = Stroke(width = (unit * 0.9f).coerceAtLeast(1.4f)),
                    blendMode = BlendMode.Plus
                )
                val flap = sin(animPhase * 2.6f) * unit * 1.4f
                for (side in listOf(-1f, 1f)) {
                    for (fin in 0..2) {
                        val fy = center.y - unit * (6f - fin * 4.2f) + flap * (0.5f + fin * 0.2f)
                        val fw = unit * (9.5f - fin * 1.6f)
                        val fx = center.x + side * unit * 6.5f - (if (side < 0f) fw else 0f)
                        drawRect(
                            color = (if (fin % 2 == 0) primary else accent).copy(alpha = 0.68f * alpha),
                            topLeft = Offset(fx, fy),
                            size = Size(fw, unit * 2.2f),
                            blendMode = BlendMode.Plus
                        )
                    }
                }
            }

            DivineArmor.ASURA_ARMOR -> {
                // Crimson blood-moon murder halo + jagged obsidian-scarlet demon cape wings
                val haloCenter = Offset(center.x, center.y - unit * 5.0f)
                drawCircle(
                    color = primary.copy(alpha = 0.65f * alpha * pulse),
                    radius = unit * 14.5f,
                    center = haloCenter,
                    style = Stroke(width = (unit * 1.1f).coerceAtLeast(1.6f)),
                    blendMode = BlendMode.Plus
                )
                for (k in 0 until 6) {
                    val a = animPhase * 0.9f + k * (PI.toFloat() / 3f)
                    val sx = haloCenter.x + cos(a) * unit * 14.5f
                    val sy = haloCenter.y + sin(a) * unit * 14.5f
                    drawRect(
                        color = accent.copy(alpha = 0.85f * alpha),
                        topLeft = Offset(sx - unit * 0.9f, sy - unit * 0.9f),
                        size = Size(unit * 1.8f, unit * 1.8f),
                        blendMode = BlendMode.Plus
                    )
                }
                val sway = sin(animPhase * 3.0f) * unit * 1.1f
                for (side in listOf(-1f, 1f)) {
                    scratchPath.reset()
                    scratchPath.moveTo(center.x + side * unit * 4f, center.y - unit * 6f)
                    scratchPath.lineTo(center.x + side * unit * 16.5f, center.y - unit * 11f + sway)
                    scratchPath.lineTo(center.x + side * unit * 12.5f, center.y + unit * 3f + sway * 0.5f)
                    scratchPath.lineTo(center.x + side * unit * 5f, center.y + unit * 7f)
                    scratchPath.close()
                    drawPath(scratchPath, color = Color(0xFF420816).copy(alpha = 0.86f * alpha))
                    drawPath(
                        scratchPath,
                        color = primary.copy(alpha = 0.82f * alpha),
                        style = Stroke(width = (unit * 0.8f).coerceAtLeast(1.2f)),
                        blendMode = BlendMode.Plus
                    )
                }
            }

            DivineArmor.ANGEL_ARMOR -> {
                // Six animated golden-white Seraphic Wings (3 pairs) + radiant Sun Halo
                val haloY = center.y - unit * 12.5f
                drawCircle(
                    color = accent.copy(alpha = 0.82f * alpha * pulse),
                    radius = unit * 9.5f,
                    center = Offset(center.x, haloY),
                    style = Stroke(width = (unit * 1.0f).coerceAtLeast(1.4f)),
                    blendMode = BlendMode.Plus
                )
                val flap = sin(animPhase * 3.4f) * unit * 1.8f
                val wingSpecs = listOf(
                    Triple(-unit * 9.0f, unit * 17.5f, 1.0f),
                    Triple(-unit * 3.2f, unit * 15.0f, 0.72f),
                    Triple(unit * 2.5f, unit * 12.2f, 0.45f)
                )
                wingSpecs.forEachIndexed { idx, (dy, span, flapFactor) ->
                    for (side in listOf(-1f, 1f)) {
                        val tipY = center.y + dy - unit * 4.0f + flap * flapFactor
                        scratchPath.reset()
                        scratchPath.moveTo(center.x + side * unit * 3.8f, center.y + dy * 0.4f)
                        scratchPath.quadraticTo(
                            center.x + side * (span * 0.65f),
                            tipY - unit * 2.4f,
                            center.x + side * span,
                            tipY
                        )
                        scratchPath.lineTo(center.x + side * (span * 0.72f), tipY + unit * 4.2f)
                        scratchPath.lineTo(center.x + side * unit * 4.2f, center.y + dy * 0.4f + unit * 3.0f)
                        scratchPath.close()
                        drawPath(
                            scratchPath,
                            color = (if (idx == 0) accent else primary).copy(alpha = 0.88f * alpha),
                            blendMode = BlendMode.Plus
                        )
                        drawPath(
                            scratchPath,
                            color = Color.White.copy(alpha = 0.76f * alpha),
                            style = Stroke(width = (unit * 0.55f).coerceAtLeast(1.0f)),
                            blendMode = BlendMode.Plus
                        )
                    }
                }
            }

            DivineArmor.RAKSHASA_ARMOR -> {
                // Abyssal violet-emerald spirit-flame spines & floating cursed orb ring
                for (side in listOf(-1f, 1f)) {
                    for (s in 0..2) {
                        val angleDeg = (if (side < 0f) 145f else 35f) + (s - 1) * 24f * side
                        val rad = Math.toRadians(angleDeg.toDouble()).toFloat()
                        val start = Offset(center.x + side * unit * 4.5f, center.y - unit * (3f - s * 2.8f))
                        val end = Offset(
                            start.x + cos(rad) * unit * (12.5f - s * 1.8f),
                            start.y - sin(rad) * unit * (9.5f - s * 1.2f) + sin(animPhase * 3f + s) * unit
                        )
                        drawLine(
                            color = primary.copy(alpha = 0.85f * alpha),
                            start = start,
                            end = end,
                            strokeWidth = (unit * 1.9f).coerceAtLeast(2.2f),
                            cap = StrokeCap.Round,
                            blendMode = BlendMode.Plus
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.88f * alpha),
                            radius = unit * 1.4f,
                            center = end,
                            blendMode = BlendMode.Plus
                        )
                    }
                }
            }

            DivineArmor.LIFE_ARMOR -> {
                // Emerald World-Tree blossom mandala halo & orbiting jade leaves
                val haloC = Offset(center.x, center.y - unit * 3.5f)
                drawCircle(
                    color = primary.copy(alpha = 0.55f * alpha * pulse),
                    radius = unit * 14.2f,
                    center = haloC,
                    style = Stroke(width = (unit * 0.9f).coerceAtLeast(1.3f)),
                    blendMode = BlendMode.Plus
                )
                for (i in 0 until 8) {
                    val a = animPhase * 0.7f + i * (PI.toFloat() * 0.25f)
                    val px = haloC.x + cos(a) * unit * 14.2f
                    val py = haloC.y + sin(a) * unit * 14.2f
                    drawCircle(
                        color = (if (i % 2 == 0) accent else primary).copy(alpha = 0.82f * alpha),
                        radius = unit * 1.6f,
                        center = Offset(px, py),
                        blendMode = BlendMode.Plus
                    )
                }
            }

            DivineArmor.DESTRUCTION_ARMOR -> {
                // Levitating deep-purple thunder sigils & jagged violet lightning cloak
                val haloC = Offset(center.x, center.y - unit * 4.0f)
                drawCircle(
                    color = primary.copy(alpha = 0.62f * alpha * pulse),
                    radius = unit * 14.8f,
                    center = haloC,
                    style = Stroke(width = (unit * 1.1f).coerceAtLeast(1.5f)),
                    blendMode = BlendMode.Plus
                )
                for (k in 0 until 4) {
                    val a = -animPhase * 1.3f + k * (PI.toFloat() * 0.5f)
                    val p0 = Offset(haloC.x + cos(a) * unit * 11f, haloC.y + sin(a) * unit * 11f)
                    val p1 = Offset(haloC.x + cos(a + 0.25f) * unit * 16.5f, haloC.y + sin(a + 0.25f) * unit * 16.5f)
                    drawLine(
                        color = accent.copy(alpha = 0.88f * alpha),
                        start = p0,
                        end = p1,
                        strokeWidth = (unit * 1.0f).coerceAtLeast(1.4f),
                        blendMode = BlendMode.Plus
                    )
                }
            }
        }
    }

    /** Front layer drawn AFTER the hero sprite (pixel crowns, pauldrons, divine chestplate crest). */
    fun DrawScope.drawDivineArmorFrontLayer(
        armor: DivineArmor,
        center: Offset,
        unit: Float,
        animPhase: Float,
        alpha: Float = 1f
    ) {
        if (size.width <= 1f || size.height <= 1f) return
        val primary = Color(armor.primaryHex)
        val accent = Color(armor.accentHex)
        val pulse = 0.86f + 0.14f * sin(animPhase * 4.0f)

        // 1. Sculpted Pixel Divine Crown above forehead
        val crownY = center.y - 14.8f * unit
        val cpx = unit * 1.05f
        when (armor) {
            DivineArmor.SEA_GOD_ARMOR -> {
                // Golden Trident Tiara (3 prongs)
                drawRect(accent.copy(alpha = 0.96f * alpha), Offset(center.x - 3.6f * cpx, crownY), Size(7.2f * cpx, cpx * 0.9f))
                drawRect(primary.copy(alpha = 0.96f * alpha), Offset(center.x - 0.6f * cpx, crownY - 2.6f * cpx), Size(1.2f * cpx, 2.6f * cpx))
                drawRect(accent.copy(alpha = 0.96f * alpha), Offset(center.x - 3.0f * cpx, crownY - 1.9f * cpx), Size(1.0f * cpx, 1.9f * cpx))
                drawRect(accent.copy(alpha = 0.96f * alpha), Offset(center.x + 2.0f * cpx, crownY - 1.9f * cpx), Size(1.0f * cpx, 1.9f * cpx))
                // Forehead Seagod Trident Jewel
                drawRect(Color(0xFF42E5FF).copy(alpha = 0.95f * alpha), Offset(center.x - 0.5f * cpx, crownY + 0.7f * cpx), Size(cpx, cpx))
            }
            DivineArmor.ASURA_ARMOR -> {
                // Crimson-Obsidian Twin Horned War Crown
                drawRect(Color(0xFF1F0610).copy(alpha = 0.95f * alpha), Offset(center.x - 4.0f * cpx, crownY), Size(8.0f * cpx, cpx))
                drawRect(primary.copy(alpha = 0.96f * alpha), Offset(center.x - 4.4f * cpx, crownY - 2.8f * cpx), Size(1.3f * cpx, 2.8f * cpx))
                drawRect(primary.copy(alpha = 0.96f * alpha), Offset(center.x + 3.1f * cpx, crownY - 2.8f * cpx), Size(1.3f * cpx, 2.8f * cpx))
                drawRect(accent.copy(alpha = 0.95f * alpha), Offset(center.x - 0.7f * cpx, crownY - 1.3f * cpx), Size(1.4f * cpx, 1.6f * cpx))
            }
            DivineArmor.ANGEL_ARMOR -> {
                // Radiant Sun-Crest Diadem
                drawRect(primary.copy(alpha = 0.96f * alpha), Offset(center.x - 4.2f * cpx, crownY), Size(8.4f * cpx, cpx))
                listOf(-3.2f, -1.6f, 0f, 1.6f, 3.2f).forEachIndexed { idx, dx ->
                    val h = if (idx == 2) 2.6f else if (idx == 1 || idx == 3) 1.8f else 1.2f
                    drawRect(accent.copy(alpha = 0.96f * alpha), Offset(center.x + dx * cpx - 0.5f * cpx, crownY - h * cpx), Size(cpx, h * cpx))
                }
            }
            DivineArmor.RAKSHASA_ARMOR -> {
                // Jagged Violet-Emerald Demon Crown
                drawRect(Color(0xFF280B42).copy(alpha = 0.96f * alpha), Offset(center.x - 4.0f * cpx, crownY), Size(8.0f * cpx, cpx))
                drawRect(primary.copy(alpha = 0.95f * alpha), Offset(center.x - 3.6f * cpx, crownY - 2.4f * cpx), Size(1.2f * cpx, 2.4f * cpx))
                drawRect(accent.copy(alpha = 0.95f * alpha), Offset(center.x - 0.6f * cpx, crownY - 2.1f * cpx), Size(1.2f * cpx, 2.1f * cpx))
                drawRect(primary.copy(alpha = 0.95f * alpha), Offset(center.x + 2.4f * cpx, crownY - 2.4f * cpx), Size(1.2f * cpx, 2.4f * cpx))
            }
            DivineArmor.LIFE_ARMOR -> {
                // Emerald Laurel Leaf Crown
                drawRect(primary.copy(alpha = 0.96f * alpha), Offset(center.x - 4.0f * cpx, crownY), Size(8.0f * cpx, cpx))
                drawRect(accent.copy(alpha = 0.96f * alpha), Offset(center.x - 2.8f * cpx, crownY - 1.5f * cpx), Size(1.6f * cpx, 1.5f * cpx))
                drawRect(accent.copy(alpha = 0.96f * alpha), Offset(center.x + 1.2f * cpx, crownY - 1.5f * cpx), Size(1.6f * cpx, 1.5f * cpx))
                drawRect(Color.White.copy(alpha = 0.95f * alpha), Offset(center.x - 0.6f * cpx, crownY - 2.2f * cpx), Size(1.2f * cpx, 2.2f * cpx))
            }
            DivineArmor.DESTRUCTION_ARMOR -> {
                // Purple Thunder-Spire Crown
                drawRect(Color(0xFF1D0D38).copy(alpha = 0.96f * alpha), Offset(center.x - 4.2f * cpx, crownY), Size(8.4f * cpx, cpx))
                drawRect(primary.copy(alpha = 0.96f * alpha), Offset(center.x - 0.7f * cpx, crownY - 2.9f * cpx), Size(1.4f * cpx, 2.9f * cpx))
                drawRect(accent.copy(alpha = 0.94f * alpha), Offset(center.x - 3.4f * cpx, crownY - 1.9f * cpx), Size(1.1f * cpx, 1.9f * cpx))
                drawRect(accent.copy(alpha = 0.94f * alpha), Offset(center.x + 2.3f * cpx, crownY - 1.9f * cpx), Size(1.1f * cpx, 1.9f * cpx))
            }
        }

        // 2. Sculpted Divine Shoulder Pauldrons
        val shoulderY = center.y - 3.6f * unit
        for (side in listOf(-1f, 1f)) {
            val px = center.x + side * 6.2f * unit - (if (side < 0f) 3.4f * unit else 0f)
            drawRect(
                color = primary.copy(alpha = 0.92f * alpha),
                topLeft = Offset(px, shoulderY),
                size = Size(3.6f * unit, 2.6f * unit)
            )
            drawRect(
                color = accent.copy(alpha = 0.92f * alpha * pulse),
                topLeft = Offset(px + 0.4f * unit, shoulderY - 0.7f * unit),
                size = Size(2.8f * unit, 1.0f * unit)
            )
        }

        // 3. Glowing Divine Breastplate Core Gem & Waist Trim
        val chestY = center.y - 1.6f * unit
        drawRect(
            color = primary.copy(alpha = 0.88f * alpha),
            topLeft = Offset(center.x - 3.2f * unit, chestY),
            size = Size(6.4f * unit, 3.6f * unit)
        )
        drawRect(
            color = accent.copy(alpha = 0.96f * alpha * pulse),
            topLeft = Offset(center.x - 1.1f * unit, chestY + 0.8f * unit),
            size = Size(2.2f * unit, 2.0f * unit),
            blendMode = BlendMode.Plus
        )
        drawRect(
            color = accent.copy(alpha = 0.86f * alpha),
            topLeft = Offset(center.x - 4.0f * unit, center.y + 3.4f * unit),
            size = Size(8.0f * unit, 1.1f * unit)
        )
    }

    /**
     * Renders a dramatic, unmistakable giant phantom of the active Super Artifact striking [targetPos]
     * during [com.example.engine.VfxKind.SUPER_ARTIFACT_SKILL].
     */
    fun DrawScope.drawSuperArtifactPhantom(
        artifact: SuperArtifact,
        targetPos: Offset,
        progress: Float, // 0f -> 1f over ~0.68s
        scale: Float = 1f
    ) {
        if (size.width <= 1f || size.height <= 1f) return
        val fadeIn = (progress / 0.18f).coerceIn(0f, 1f)
        val fadeOut = ((1f - progress) / 0.34f).coerceIn(0f, 1f)
        val alpha = (fadeIn * fadeOut).coerceIn(0f, 1f)
        if (alpha <= 0.01f) return

        val col = Color(artifact.accentHex)
        val s = (size.minDimension * 0.28f * scale).coerceIn(48f, 150f)
        val dropOffset = (1f - fadeIn) * s * 0.85f

        when (artifact) {
            SuperArtifact.SEA_GOD_TRIDENT -> {
                // Golden Three-Pronged Sea God Trident descending vertically onto enemy
                val cx = targetPos.x
                val tipY = targetPos.y + s * 0.25f - dropOffset
                val shaftTop = tipY - s * 1.45f
                drawLine(col.copy(alpha = alpha * 0.45f), Offset(cx, shaftTop), Offset(cx, tipY), strokeWidth = s * 0.16f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                drawLine(Color(0xFFFFF5B8).copy(alpha = alpha), Offset(cx, shaftTop), Offset(cx, tipY), strokeWidth = s * 0.06f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                // Three prongs
                val headY = tipY - s * 0.35f
                drawLine(col.copy(alpha = alpha), Offset(cx - s * 0.34f, headY), Offset(cx + s * 0.34f, headY), strokeWidth = s * 0.07f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                for (dx in listOf(-0.34f, 0f, 0.34f)) {
                    val prongLen = if (dx == 0f) 0.55f else 0.40f
                    drawLine(
                        color = Color(0xFF42E5FF).copy(alpha = alpha * 0.85f),
                        start = Offset(cx + s * dx, headY),
                        end = Offset(cx + s * dx, headY + s * prongLen),
                        strokeWidth = s * 0.08f,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Plus
                    )
                    drawLine(
                        color = Color.White.copy(alpha = alpha),
                        start = Offset(cx + s * dx, headY),
                        end = Offset(cx + s * dx, headY + s * prongLen),
                        strokeWidth = s * 0.035f,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Plus
                    )
                }
            }

            SuperArtifact.ASURA_DEMON_SWORD -> {
                // Colossal Crimson Asura Demon Greatsword cleaving diagonally
                val rot = -38f + progress * 24f
                withTransform({
                    translate(targetPos.x, targetPos.y - dropOffset * 0.5f)
                    rotate(rot, Offset.Zero)
                }) {
                    scratchPath.reset()
                    scratchPath.moveTo(0f, -s * 0.95f)
                    scratchPath.lineTo(s * 0.16f, -s * 0.55f)
                    scratchPath.lineTo(s * 0.11f, s * 0.45f)
                    scratchPath.lineTo(-s * 0.11f, s * 0.45f)
                    scratchPath.lineTo(-s * 0.16f, -s * 0.55f)
                    scratchPath.close()
                    drawPath(scratchPath, color = col.copy(alpha = alpha * 0.72f), blendMode = BlendMode.Plus)
                    drawPath(scratchPath, color = Color.White.copy(alpha = alpha * 0.90f), style = Stroke(width = 2.6f), blendMode = BlendMode.Plus)
                    // Crossguard & hilt
                    drawLine(Color(0xFFFFD859).copy(alpha = alpha), Offset(-s * 0.36f, s * 0.45f), Offset(s * 0.36f, s * 0.45f), strokeWidth = s * 0.09f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                    drawLine(col.copy(alpha = alpha), Offset(0f, s * 0.45f), Offset(0f, s * 0.85f), strokeWidth = s * 0.07f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                }
            }

            SuperArtifact.ANGEL_HOLY_SWORD -> {
                // Radiant Golden Winged Angel Holy Sword descending from heaven
                val cx = targetPos.x
                val cy = targetPos.y - dropOffset * 0.7f
                // Winged crossguard
                for (side in listOf(-1f, 1f)) {
                    scratchPath.reset()
                    scratchPath.moveTo(cx, cy - s * 0.25f)
                    scratchPath.quadraticTo(cx + side * s * 0.48f, cy - s * 0.56f, cx + side * s * 0.72f, cy - s * 0.20f)
                    scratchPath.lineTo(cx + side * s * 0.32f, cy - s * 0.12f)
                    scratchPath.close()
                    drawPath(scratchPath, color = col.copy(alpha = alpha * 0.80f), blendMode = BlendMode.Plus)
                }
                // Radiant blade
                scratchPath2.reset()
                scratchPath2.moveTo(cx, cy + s * 0.80f)
                scratchPath2.lineTo(cx + s * 0.13f, cy - s * 0.25f)
                scratchPath2.lineTo(cx - s * 0.13f, cy - s * 0.25f)
                scratchPath2.close()
                drawPath(scratchPath2, color = Color(0xFFFFF8CC).copy(alpha = alpha * 0.88f), blendMode = BlendMode.Plus)
                drawPath(scratchPath2, color = col.copy(alpha = alpha), style = Stroke(width = 3.2f), blendMode = BlendMode.Plus)
            }

            SuperArtifact.RAKSHASA_SCYTHE -> {
                // Sweeping Dark-Violet & Emerald Crescent Scythe reaping across enemy
                val sweep = -52f + progress * 65f
                withTransform({
                    translate(targetPos.x, targetPos.y)
                    rotate(sweep, Offset.Zero)
                }) {
                    // Long curved shaft
                    drawLine(Color(0xFF42186B).copy(alpha = alpha * 0.90f), Offset(-s * 0.65f, s * 0.65f), Offset(s * 0.25f, -s * 0.62f), strokeWidth = s * 0.08f, cap = StrokeCap.Round)
                    // Giant crescent blade
                    scratchPath.reset()
                    scratchPath.moveTo(s * 0.22f, -s * 0.62f)
                    scratchPath.quadraticTo(s * 0.85f, -s * 0.15f, s * 0.35f, s * 0.48f)
                    scratchPath.quadraticTo(s * 0.48f, -s * 0.08f, s * 0.08f, -s * 0.42f)
                    scratchPath.close()
                    drawPath(scratchPath, color = col.copy(alpha = alpha * 0.78f), blendMode = BlendMode.Plus)
                    drawPath(scratchPath, color = Color(0xFF72FF9A).copy(alpha = alpha * 0.92f), style = Stroke(width = 2.5f), blendMode = BlendMode.Plus)
                }
            }

            SuperArtifact.LIFE_ANCIENT_TREE -> {
                // Towering Emerald Ancient Tree of Life blooming over battlefield
                val cx = targetPos.x
                val baseY = targetPos.y + s * 0.55f
                // Glowing trunk
                drawLine(Color(0xFF4CE68A).copy(alpha = alpha * 0.80f), Offset(cx, baseY), Offset(cx, baseY - s * 0.95f), strokeWidth = s * 0.14f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                // Layered radiant emerald canopy ovals
                val canopyCenter = Offset(cx, baseY - s * 1.05f)
                drawOval(
                    color = col.copy(alpha = alpha * 0.48f),
                    topLeft = Offset(canopyCenter.x - s * 0.68f, canopyCenter.y - s * 0.38f),
                    size = Size(s * 1.36f, s * 0.76f),
                    blendMode = BlendMode.Plus
                )
                drawOval(
                    color = Color(0xFFB3FFC2).copy(alpha = alpha * 0.72f),
                    topLeft = Offset(canopyCenter.x - s * 0.46f, canopyCenter.y - s * 0.28f),
                    size = Size(s * 0.92f, s * 0.56f),
                    style = Stroke(width = 2.6f),
                    blendMode = BlendMode.Plus
                )
            }

            SuperArtifact.DESTRUCTION_SCEPTER -> {
                // Deep-Violet Imperial Destruction Scepter channeling purple lightning orb
                val cx = targetPos.x
                val cy = targetPos.y - dropOffset * 0.6f
                drawLine(col.copy(alpha = alpha * 0.88f), Offset(cx, cy - s * 0.65f), Offset(cx, cy + s * 0.80f), strokeWidth = s * 0.09f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                // Crowned orb head
                val orbCenter = Offset(cx, cy - s * 0.68f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = alpha), col.copy(alpha = alpha * 0.75f), Color.Transparent),
                        center = orbCenter,
                        radius = s * 0.38f
                    ),
                    radius = s * 0.38f,
                    center = orbCenter,
                    blendMode = BlendMode.Plus
                )
                drawCircle(
                    color = Color(0xFFE0B8FF).copy(alpha = alpha),
                    radius = s * 0.24f,
                    center = orbCenter,
                    style = Stroke(width = 2.8f, join = StrokeJoin.Round),
                    blendMode = BlendMode.Plus
                )
            }
        }
    }
}
