package com.example.ui.vfx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.model.ElementType

/**
 * High-craft 24x24 multi-tone shaded 16-bit JRPG pixel art renderer for the Soul Master hero,
 * distinct Martial Soul weapons/wings, and iconic Douluo Spirit Beasts & Bosses.
 * Uses 3-tone shading, crisp 1px dark outlines, glowing eyes, and cape-flutter animation.
 */
object PixelSprites {

    // Palette keys:
    // '.' transparent, 'O' obsidian outline (#08070F)
    // 'H' dark hair, 'h' hair highlight
    // 'S' warm skin, 's' skin shadow
    // 'R' robe/body mid, 'r' robe dark shadow, 'L' robe light/trim
    // 'G' molten gold armor/trim, 'g' deep gold shadow
    // 'A' element primary accent, 'a' element bright glow
    // 'W' pure white specular / eye glint, 'E' glowing eye accent
    private val HERO_FRAME_A = arrayOf(
        ".........OOOOOO.........",
        ".......OOHHHHHHOO.......",
        "......OHHhhHHHhHHO......",
        ".....OHHhhHHHHHHhHO.....",
        ".....OHHHHOOOOHHHHO.....",
        ".....OHHSSssssSSHHO.....",
        "......OHSWESSEWSHO......",
        "......O.OSSSSSSO.O......",
        ".......O.OsSSsO.O.......",
        ".....OOOGGAAAAGGOOO.....",
        "....OGRRGgGaaGgGRRGO....",
        "...OGRLLRGGGGGGLLRGO....",
        "...OGrRRRROaaORRRrGO....",
        "...O.ORRRGAAAAARRO.O....",
        "....O.ORrGGGGGGrrO......",
        ".....OORrRRaaRRrRO......",
        "....OORrRRRaaRRRrRO.....",
        "....ORrrRRROORRRrrO.....",
        "...OORrRRRO..ORRRrRO....",
        "...OrrRRRO....ORRRrO....",
        "....OOrRRO....ORRrO.....",
        ".....OGGGO....OGGGO.....",
        ".....OOOOO....OOOOO.....",
        "........................"
    )

    private val HERO_FRAME_B = arrayOf(
        ".........OOOOOO.........",
        ".......OOHHHHHHOO.......",
        "......OHHhhHHHhHHO......",
        ".....OHHhhHHHHHHhHO.....",
        ".....OHHHHOOOOHHHHO.....",
        ".....OHHSSssssSSHHO.....",
        "......OHSWESSEWSHO......",
        "......O.OSSSSSSO.O......",
        ".......O.OsSSsO.O.......",
        ".....OOOGGAAAAGGOOO.....",
        "....OGRRGgGaaGgGRRGO....",
        "...OGRLLRGGGGGGLLRGO....",
        "...OGrRRRROaaORRRrGO....",
        "...O.ORRRGAAAAARRO.O....",
        "....O.ORrGGGGGGrrO......",
        "....OORrRRRaaRRrRO......",
        "...OORrRRRRaaRRRrRO.....",
        "...ORrrRRRROORRRrrO.....",
        "..OORrRRRRO..ORRRrRO....",
        "..OrrRRRRO....ORRRrO....",
        "...OOrRRRO....ORRrO.....",
        ".....OGGGO....OGGGO.....",
        ".....OOOOO....OOOOO.....",
        "........................"
    )

    // 24x24 Man-Faced Demon Spider Boss
    private val SPIDER_BOSS = arrayOf(
        "........................",
        "...OO..............OO...",
        "..OAAO............OAAO..",
        ".OAaO..OO......OO..OaAO.",
        ".OAO..OAO..OO..OAO..OAO.",
        "OAO..OAO.OrrrrO.OAO..OAO",
        "OO..OAO.OrRRRRrO.OAO..OO",
        "....OO.OrRWWWWrrO.OO....",
        "......OrRWOOOOwRrO......",
        ".....OrRREEOOEERRrO.....",
        "...OOOrRRrAAAArRRrOOO...",
        "..OAAORrRRAaaARRrROAAO..",
        ".OAaO.ORrrRRRRrrRO.OaAO.",
        ".OAO...OrrRRRRrrO...OAO.",
        "OAO...OAOOrRRRROAO...OAO",
        "OO...OAO..OOOO..OAO...OO",
        "....OAO..OAOOAO..OAO....",
        "...OAO..OAO..OAO..OAO...",
        "..OAO..OAO....OAO..OAO..",
        "..OO...OO......OO...OO..",
        "........................",
        "........................",
        "........................",
        "........................"
    )

    // 24x24 Dark Gold Direclaw Bear / Titan Boss
    private val BEAR_BOSS = arrayOf(
        "....OOO..........OOO....",
        "...OGGGO........OGGGO...",
        "...OGrGOOOOOOOOOOGrGO...",
        "..OGRRRRRRRRRRRRRRRRGO..",
        "..ORRrRLLLLLLLLLLRrRRO..",
        ".ORrRRREEOORRRREEOORRrO.",
        ".ORrRRRRRRRRRRRRRRRRRrO.",
        ".ORrrRRROGGGGGGORRRrrRO.",
        "..ORrrRROGGWWGGORRrrRO..",
        "..OORrrRROOOOOORRrRROO..",
        ".OGGGRrRRAAAAAAARrRGGGO.",
        "OGGGGRrRRAaaaaAARrRGGGGO",
        "OGaaGRrRRRAAAARRRrRGaaGO",
        "OGGGORrRRRRRRRRRRrROGGGO",
        ".OO.OrrRRRRRRRRRRrrO.OO.",
        "....OrrRRRROORRRRrrO....",
        "....OrrRRRO..ORRRrrO....",
        "....OrrRRRO..ORRRrrO....",
        "...OGrRRRRO..ORRRRrGO...",
        "...OGGGRRRO..ORRRGGGO...",
        "...OGWGGGO....OGGGWGO...",
        "....OOOOO......OOOOO....",
        "........................",
        "........................"
    )

    // 24x24 Ancient Azure Dragon / Sky Python / Whale Leviathan
    private val DRAGON_BOSS = arrayOf(
        "......OO........OO......",
        ".....OaaO......OaaO.....",
        "....OAAaO..OO..OaAAO....",
        "....OAAAO.OaaO.OAAAO....",
        ".....OAAOOAAAAOOAAO.....",
        "....OGRRRRRRRRRRRRGO....",
        "...OGRrRLLLLLLLLRrRGO...",
        "..OGRrREEOORRRREEOORGO..",
        "..ORrRRRRRRRRRRRRRRRrO..",
        ".OAAORrrRRGGGGGRRrrOAAO.",
        "OAaaO.OrrRGGGGGRrrO.OaaO",
        "OAAO...OrRRAAARRrO...OAO",
        ".OO....OrRRAaARRrO....OO",
        "......OrrRRAAARRrrO.....",
        ".....OrrRRRRRRRRrrO.....",
        "....OrrRRRGaaGRRRrrO....",
        "...OrrRRRGO..OGRRRrrO...",
        "...OrRRRGO....OGRRRrO...",
        "....ORRRGO....OGRRRO....",
        "....OAAAGO....OGAAAO....",
        ".....OOOO......OOOO.....",
        "........................",
        "........................",
        "........................"
    )

    // 24x24 Celestial Ice Empress / Seraphic God Trial Boss
    private val EMPRESS_BOSS = arrayOf(
        ".........O.GG.O.........",
        "........OAGaaGAO........",
        ".......OAAWWWWAAO.......",
        "......OOHHHHHHHHOO......",
        ".....OHHSSssssSSHHO.....",
        ".....OHSWESSSSEWSHO.....",
        "..OO..OOSSSSSSSSOO..OO..",
        ".OaaO..OOGGaaGGOO..OaaO.",
        "OAaaAO.OGRRaaRRGO.OAaaAO",
        "OAAaAAOORrRaaRrROOAAaAAO",
        "OAAaAAOORrGaaGrROOAAaAAO",
        ".OAAAO.ORrrAArrRO.OAAAO.",
        "..OAO..ORrRRRRrRO..OAO..",
        "...O..OOrRRRRRRrOO..O...",
        ".....OOrRRRaaRRRrOO.....",
        "....OOrRRRRaaRRRRrOO....",
        "....OrrRRRROORRRRrrO....",
        "....OrrRRRO..ORRRrrO....",
        ".....OrRRO....ORRrO.....",
        ".....OAAO......OAAO.....",
        "......OO........OO......",
        "........................",
        "........................",
        "........................"
    )

    // 24x24 Shadow Wolf / Tiger Spirit Beast
    private val BEAST_WOLF = arrayOf(
        "........................",
        "....OO............OO....",
        "...OAO............OAO...",
        "..OARO............ORAO..",
        "..OARROOOOOOOOOOORRAO...",
        "..ORRRRRRRRRRRRRRRRRO...",
        ".ORrRRREEOORRRREEOORrO..",
        ".ORrRRRRRRLLLLRRRRRRrO..",
        "..ORrrRRROWWWWORRRrrO...",
        "...ORrRRRRRRRRRRRRrO....",
        "...OGRrRRRAAAARRRrGO....",
        "..OGRrRRRAaaaaARRRrGO...",
        "..ORrRRRRRAAAARRRRRrO...",
        "..ORrrRRRRRRRRRRRRrrO...",
        "...OrrRRROOOOOORRRrrO...",
        "...OrrRRO......ORRrrO...",
        "...OrrRRO......ORRrrO...",
        "..OAAARRO......ORRAAAO..",
        "..OOOOOO........OOOOOO..",
        "........................",
        "........................",
        "........................",
        "........................",
        "........................"
    )

    // 24x24 Venom Serpent / Spirit Plant
    private val BEAST_SERPENT = arrayOf(
        ".........OOOOOO.........",
        ".......OORRRRRROO.......",
        "......ORrRLLLLRrRO......",
        ".....ORrREEOOEERRrO.....",
        ".....ORrRRRRRRRRRrO.....",
        "......ORrrROORrrRO......",
        ".......OOrAWWArOO.......",
        "........OORaaROO........",
        ".......OOrRaaRrOO.......",
        "......OrrRRaaRRrrO......",
        ".....OrrRRROORRRrrO.....",
        ".....OrrRRO..ORRrrO.....",
        "......OrrRRO..ORrRO.....",
        ".......OrrRROOORrRO.....",
        ".......OrrRRRRRRrrO.....",
        "......OrrRRAAAARRrrO....",
        ".....OrrRRAaaaaARrrO....",
        ".....OrrRRROOOORRrRO....",
        "......OOOOO....OOOOO....",
        "........................",
        "........................",
        "........................",
        "........................",
        "........................"
    )

    // Sleek 14x14 Floating Martial Soul Weapon/Emblem behind the hero's shoulder
    private val PHANTOM_HAMMER = arrayOf(
        "..OOOOOOOOOO..",
        ".OGGGGGGGGGGO.",
        ".OGGAAAAAAAGO.",
        ".OGaAWWWWWAaO.",
        ".OGGAAAAAAAGO.",
        ".OGGGGGGGGGGO.",
        "..OOOOOOOOOO..",
        "......OG......",
        ".....OGGO.....",
        ".....OGGO.....",
        ".....OGGO.....",
        ".....OGGO.....",
        ".....OAAO.....",
        "......OO......"
    )

    private val PHANTOM_WINGS = arrayOf(
        "OO..........OO",
        "OAO........OAO",
        "OAaO......OaAO",
        "OAAaO....OaAAO",
        ".OAAaO..OaAAO.",
        ".OAAAaOOaAAAO.",
        "..OAAaWWaAAO..",
        "..OAGaWWaGAO..",
        "...OAAaaAAO...",
        "..OAAO..OAAO..",
        ".OAaO....OaAO.",
        ".OAO......OAO.",
        ".OO........OO.",
        ".............."
    )

    private val PHANTOM_VINE = arrayOf(
        "......OO......",
        "....OOaaOO....",
        "...OaaWWaaO...",
        "..OaaWGGWaaO..",
        "...OaaWWaaO...",
        "....OOaaOO....",
        "..OO..OA..OO..",
        ".OaaO.OA.OaaO.",
        "..OaaOOAOOaaO.",
        "....OOAAOO....",
        ".....OAAO.....",
        "....OAAO......",
        ".....OO.......",
        ".............."
    )

    private val PHANTOM_EYE = arrayOf(
        "..............",
        "....OOOOOO....",
        "..OOAAAAAAOO..",
        ".OAAaWWWWaAAO.",
        "OAAaWWOOOWaAAO",
        "OAaWWOaaOWWaAO",
        "OAaWWOGGOWWaAO",
        "OAAaWWOOOWaAAO",
        ".OAAaWWWWaAAO.",
        "..OOAAAAAAOO..",
        "....OOOOOO....",
        "..............",
        "..............",
        ".............."
    )

    fun DrawScope.drawHeroSprite(
        center: Offset,
        pixelSize: Float,
        element: ElementType,
        isEvolved: Boolean,
        capeFrameAlt: Boolean = false,
        hitFlashWhite: Boolean = false
    ) {
        val accent = if (isEvolved) Color(0xFFFFD859) else element.color
        val glow = if (isEvolved) Color(0xFFFFF8CC) else element.glowColor
        // Subtle luminous rim aura behind hero silhouette so hero stands out cleanly against rings
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                center = center,
                radius = pixelSize * 14f
            ),
            radius = pixelSize * 14f,
            center = center,
            blendMode = BlendMode.Plus
        )
        drawMatrix(
            matrix = if (capeFrameAlt) HERO_FRAME_B else HERO_FRAME_A,
            center = center,
            pixelSize = pixelSize,
            robeMid = Color(0xFF282442),
            robeDark = Color(0xFF151226),
            robeLight = Color(0xFF4C4575),
            accent = accent,
            accentGlow = glow,
            eyeColor = glow,
            hitFlashWhite = hitFlashWhite,
            flipX = false
        )
    }

    fun DrawScope.drawMartialSoulPhantom(
        center: Offset,
        pixelSize: Float,
        spriteKey: String,
        element: ElementType,
        alpha: Float = 0.90f
    ) {
        val mat = when (spriteKey) {
            "metal" -> PHANTOM_HAMMER
            "fire", "wind", "light", "thunder" -> PHANTOM_WINGS
            "grass", "poison" -> PHANTOM_VINE
            else -> PHANTOM_EYE
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(element.glowColor.copy(alpha = 0.30f * alpha), Color.Transparent),
                center = center,
                radius = pixelSize * 10f
            ),
            radius = pixelSize * 10f,
            center = center,
            blendMode = BlendMode.Plus
        )
        drawMatrix(
            matrix = mat,
            center = center,
            pixelSize = pixelSize,
            robeMid = element.color,
            robeDark = Color(0xFF1A152C),
            robeLight = element.glowColor,
            accent = element.color,
            accentGlow = element.glowColor,
            eyeColor = Color.White,
            hitFlashWhite = false,
            flipX = false,
            globalAlpha = alpha
        )
    }

    fun DrawScope.drawEnemySprite(
        center: Offset,
        pixelSize: Float,
        spriteKey: String,
        element: ElementType,
        hitFlashWhite: Boolean = false,
        isFrozen: Boolean = false
    ) {
        val mat = when (spriteKey) {
            "spider" -> SPIDER_BOSS
            "bear", "golem" -> BEAR_BOSS
            "dragon", "whale" -> DRAGON_BOSS
            "empress", "angel" -> EMPRESS_BOSS
            "snake", "scorpion", "plant" -> BEAST_SERPENT
            else -> BEAST_WOLF
        }
        val midTone = Color(
            red = (element.color.red * 0.42f + 0.16f).coerceIn(0f, 1f),
            green = (element.color.green * 0.42f + 0.13f).coerceIn(0f, 1f),
            blue = (element.color.blue * 0.42f + 0.22f).coerceIn(0f, 1f)
        )
        val darkTone = Color(
            red = (midTone.red * 0.52f).coerceIn(0f, 1f),
            green = (midTone.green * 0.52f).coerceIn(0f, 1f),
            blue = (midTone.blue * 0.58f).coerceIn(0f, 1f)
        )
        val lightTone = Color(
            red = (midTone.red * 1.38f + 0.08f).coerceIn(0f, 1f),
            green = (midTone.green * 1.38f + 0.08f).coerceIn(0f, 1f),
            blue = (midTone.blue * 1.38f + 0.08f).coerceIn(0f, 1f)
        )
        drawMatrix(
            matrix = mat,
            center = center,
            pixelSize = pixelSize,
            robeMid = midTone,
            robeDark = darkTone,
            robeLight = lightTone,
            accent = element.color,
            accentGlow = element.glowColor,
            eyeColor = Color(0xFFFF3855),
            hitFlashWhite = hitFlashWhite,
            flipX = true
        )
        if (isFrozen) {
            val boxW = mat[0].length * pixelSize * 0.88f
            val boxH = mat.size * pixelSize * 0.88f
            drawRect(
                color = Color(0x554DD9FF),
                topLeft = Offset(center.x - boxW / 2f, center.y - boxH / 2f),
                size = Size(boxW, boxH)
            )
            drawRect(
                color = Color(0xCCDCFAFF),
                topLeft = Offset(center.x - boxW / 2f, center.y - boxH / 2f),
                size = Size(boxW, pixelSize * 1.4f)
            )
        }
    }

    private fun DrawScope.drawMatrix(
        matrix: Array<String>,
        center: Offset,
        pixelSize: Float,
        robeMid: Color,
        robeDark: Color,
        robeLight: Color,
        accent: Color,
        accentGlow: Color,
        eyeColor: Color,
        hitFlashWhite: Boolean,
        flipX: Boolean,
        globalAlpha: Float = 1f
    ) {
        val rows = matrix.size
        val cols = matrix[0].length
        val startX = center.x - (cols * pixelSize) / 2f
        val startY = center.y - (rows * pixelSize) / 2f

        for (r in 0 until rows) {
            val rowStr = matrix[r]
            for (c in 0 until cols) {
                val ch = rowStr[c]
                if (ch == '.') continue
                val drawCol = if (flipX) (cols - 1 - c) else c
                val pxColor = if (hitFlashWhite) {
                    Color.White.copy(alpha = globalAlpha)
                } else {
                    when (ch) {
                        'O' -> Color(0xFF07060E).copy(alpha = globalAlpha)
                        'H' -> Color(0xFF1A182E).copy(alpha = globalAlpha)
                        'h' -> Color(0xFF3E3B66).copy(alpha = globalAlpha)
                        'S' -> Color(0xFFF6CBB0).copy(alpha = globalAlpha)
                        's' -> Color(0xFFD69F82).copy(alpha = globalAlpha)
                        'R' -> robeMid.copy(alpha = globalAlpha)
                        'r' -> robeDark.copy(alpha = globalAlpha)
                        'L' -> robeLight.copy(alpha = globalAlpha)
                        'G' -> Color(0xFFF0C050).copy(alpha = globalAlpha)
                        'g' -> Color(0xFF9E6E1E).copy(alpha = globalAlpha)
                        'A' -> accent.copy(alpha = globalAlpha)
                        'a' -> accentGlow.copy(alpha = globalAlpha)
                        'W' -> Color(0xFFFFFFFF).copy(alpha = globalAlpha)
                        'E' -> eyeColor.copy(alpha = globalAlpha)
                        else -> accent.copy(alpha = globalAlpha)
                    }
                }
                drawRect(
                    color = pxColor,
                    topLeft = Offset(startX + drawCol * pixelSize, startY + r * pixelSize),
                    size = Size(pixelSize + 0.5f, pixelSize + 0.5f)
                )
            }
        }
    }
}
