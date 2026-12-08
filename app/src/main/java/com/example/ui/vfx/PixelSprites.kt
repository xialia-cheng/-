package com.example.ui.vfx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.ElementType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft 16-bit JRPG pixel art renderer for:
 * - 32x32 4-frame animated Hero sprite + evolved golden crown & barrier shield
 * - 10 distinct 24x24 2-frame Douluo Spirit Beasts & Boss families
 * - Martial Soul phantom delegation to [PixelSoulAndBoneArt]
 * - Crisp pixel status overlays (freeze, stun, root, burn, poison, enrage, shield)
 */
object PixelSprites {

    // Palette keys:
    // '.' transparent, 'O' obsidian outline (#07060E)
    // 'H' dark hair, 'h' hair highlight
    // 'S' warm skin, 's' skin shadow
    // 'R' robe/body mid, 'r' robe dark shadow, 'L' robe light/trim
    // 'G' molten gold armor/trim, 'g' deep gold shadow
    // 'A' element primary accent, 'a' element bright glow
    // 'W' pure white specular / eye glint, 'E' glowing eye accent

    // =========================================================================
    // HERO — 32 x 32 across 4 animation frames
    // 32 cols guide:
    //  01234567890123456789012345678901
    // =========================================================================

    private val HERO_FRAME_0 = arrayOf(
        "................................",
        "............OOOOOOOO............",
        "..........OOHHHHHHHHOO..........",
        ".........OHHhhhHHHHhhHO.........",
        "........OHHhhHHHHHHHHhHO........",
        "........OHHhhHHHHHHHHhHO........",
        "........OHHHHHOOOOOHHHHO........",
        "........OHHSSSssssSSSHHO........",
        "........OHHSSWWEEWWSSHHO........",
        ".........OHSSWWEEWWSSHO.........",
        ".........O.OSSSSSSSSO.O.........",
        "..........O.OOsSSsOO.O..........",
        ".......OOOOGGGAAAAGGGGOOO.......",
        "......OGRRRGgGGaaGGgGRRRGO......",
        ".....OGGLLRRGGGGGGGGRRLLGGO.....",
        ".....OGRLLRRROOaaOORRRLLRGO.....",
        "....OGRrRRRRGGAAAAAGGRRRRrGO....",
        "....OGrRRRROgGGGGGGgORRRRrrO....",
        "....OOORrRRROOOaaOOORRRrROOO....",
        ".....OORrRRRRGaaaaGRRRRrROO.....",
        ".....ORrRRRRRRaaaaRRRRRRrRO.....",
        "....OORrRRRROOOOOOOORRRRrROO....",
        "....ORrrRRRRRO....ORRRRRrrRO....",
        "...OORrRRRRRO......ORRRRRrROO...",
        "...OrrRRRRRRO......ORRRRRRrrO...",
        "...OOrRRRRRO........ORRRRRrOO...",
        "....OOrRRRRO........ORRRRrrO....",
        ".....OGGGGGO........OGGGGGO.....",
        ".....OGWWGGO........OGGWWGO.....",
        ".....OOGGGOO........OOGGGOO.....",
        ".....OOOOOOO........OOOOOOO.....",
        "................................"
    )

    private val HERO_FRAME_1 = arrayOf(
        "................................",
        "............OOOOOOOO............",
        "..........OOHHHHHHHHOO..........",
        ".........OHHhhhHHHHhhHO.........",
        "........OHHhhHHHHHHHHhHO........",
        "........OHHhhHHHHHHHHhHO........",
        "........OHHHHHOOOOOHHHHO........",
        "........OHHSSSssssSSSHHO........",
        "........OHHSSWWEEWWSSHHO........",
        ".........OHSSWWEEWWSSHO.........",
        ".........O.OSSSSSSSSO.O.........",
        "..........O.OOsSSsOO.O..........",
        ".......OOOOGGGAAAAGGGGOOO.......",
        ".....OOGRRRGgGGaaGGgGRRRGOO.....",
        "....OGGLLRRRGGGGGGGGRRRLLGGO....",
        "....OGRLLRRRROOaaOORRRRLLRGO....",
        "...OGRrRRRRRGGAAAAAGGRRRRRrGO...",
        "...OGrRRRRROgGGGGGGgORRRRRrrO...",
        "...OOORrRRRROOOaaOOORRRRRrROOO..",
        "....OORrRRRRRGaaaaGRRRRRRrROO...",
        "....ORrRRRRRRRaaaaRRRRRRRRrRO...",
        "...OORrRRRRROOOOOOOORRRRRrROO...",
        "...ORrrRRRRRRO....ORRRRRRrrRO...",
        "..OORrRRRRRRO......ORRRRRRrROO..",
        "..OrrRRRRRRRO......ORRRRRRRrrO..",
        "...OOrRRRRRRO......ORRRRRRrOO...",
        "....OOrRRRRRO......ORRRRRrrO....",
        ".....OGGGGGGO......OGGGGGGO.....",
        ".....OGWWGGGO......OGGGWWGO.....",
        ".....OOGGGGOO......OOGGGGOO.....",
        ".....OOOOOOOO......OOOOOOOO.....",
        "................................"
    )

    private val HERO_FRAME_2 = arrayOf(
        "................................",
        "............OOOOOOOO............",
        "..........OOHHHHHHHHOO..........",
        ".........OHHhhHHHHHhhhHO........",
        "........OHHhhHHHHHHHHhhO........",
        "........OHHhhHHHHHHHHhhO........",
        "........OHHHHHOOOOOHHHHO........",
        "........OHHSSSssssSSSHHO........",
        "........OHHSSWWaaWWSSHHO........",
        ".........OHSSWWEEWWSSHO.........",
        ".........O.OSSSSSSSSO.O.........",
        "..........O.OOsSSsOO.O..........",
        "......OOOOOGGGAAAAGGGGOOOOO.....",
        ".....OGGRRRGgGaaaaGgGRRRGGO.....",
        "....OGGLLRRRGGGGGGGGRRRLLGGO....",
        "...OGRLLRRRRROOaaOORRRRRLLRGO...",
        "...OGRrRRRRRGGAAAAAGGRRRRRrGO...",
        "...OGrRRRRROgGGGGGGgORRRRRrrO...",
        "...OOORrRRRROOOaaOOORRRRRrROOO..",
        "....OORrRRRRRGaaaaGRRRRRRrROO...",
        "....ORrRRRRRRRaaaaRRRRRRRRrRO...",
        "...OORrRRRRROOOOOOOORRRRRrROO...",
        "..OORrrRRRRRRO....ORRRRRRrrROO..",
        "..OrrRRRRRRRRO....ORRRRRRRRrrO..",
        "..OOrRRRRRRRRO....ORRRRRRRRrOO..",
        "...OOrRRRRRRO......ORRRRRRrOO...",
        "....OOrRRRRRO......ORRRRRrrO....",
        ".....OGGGGGGO......OGGGGGGO.....",
        ".....OGWWGGGO......OGGGWWGO.....",
        ".....OOGGGGOO......OOGGGGOO.....",
        ".....OOOOOOOO......OOOOOOOO.....",
        "................................"
    )

    private val HERO_FRAME_3 = arrayOf(
        "................................",
        "............OOOOOOOO............",
        "..........OOHHHHHHHHOO..........",
        ".........OHHhhhHHHHhhHO.........",
        "........OHHhhHHHHHHHHhHO........",
        "........OHHhhHHHHHHHHhHO........",
        "........OHHHHHOOOOOHHHHO........",
        "........OHHSSSssssSSSHHO........",
        "........OHHSSWWEEWWSSHHO........",
        ".........OHSSWWEEWWSSHO.........",
        ".........O.OSSSSSSSSO.O.........",
        "..........O.OOsSSsOO.O..........",
        ".......OOOOGGGAAAAGGGGOOO.......",
        "......OGRRRGgGGaaGGgGRRRGO......",
        ".....OGGLLRRGGGGGGGGRRLLGGO.....",
        "....OGRLLRRRROOaaOORRRRLLRGO....",
        "...OGRrRRRRRGGAAAAAGGRRRRRrGO...",
        "...OGrRRRRROgGGGGGGgORRRRRrrO...",
        "....OOORrRRROOOaaOOORRRrROOO....",
        ".....OORrRRRRGaaaaGRRRRrROO.....",
        ".....ORrRRRRRRaaaaRRRRRRrRO.....",
        "....OORrRRRROOOOOOOORRRRrROO....",
        "....ORrrRRRRRO....ORRRRRrrRO....",
        "...OORrRRRRRO......ORRRRRrROO...",
        "...OrrRRRRRRO......ORRRRRRrrO...",
        "....OOrRRRRRO......ORRRRRrOO....",
        "....OOrRRRRO........ORRRRrrO....",
        ".....OGGGGGO........OGGGGGO.....",
        ".....OGWWGGO........OGGWWGO.....",
        ".....OOGGGOO........OOGGGOO.....",
        ".....OOOOOOO........OOOOOOO.....",
        "................................"
    )

    // =========================================================================
    // 10 BEAST FAMILIES — 24 x 24 x 2 Frames (Frame A & Frame B)
    // 24 cols guide:
    //  012345678901234567890123
    // =========================================================================

    private val SPIDER_BOSS_A = arrayOf(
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
    ).map { it.replace('w', 'W') }.toTypedArray()

    private val SPIDER_BOSS_B = arrayOf(
        "..OO................OO..",
        ".OAAO..............OAAO.",
        "OAaO...OO......OO...OaAO",
        "OAO...OAO..OO..OAO...OAO",
        "OO...OAO.OrrrrO.OAO...OO",
        "....OAO.OrRRRRrO.OAO....",
        "....OO.OrRWWWWrrO.OO....",
        "......OrRWOOOOwRrO......",
        ".....OrRREEOOEERRrO.....",
        "...OOOrRRrAAAArRRrOOO...",
        "..OAAORrRRAaaARRrROAAO..",
        ".OAaO.ORrrRRRRrrRO.OaAO.",
        ".OAO...OrrRRRRrrO...OAO.",
        "OAO..OAOOrRRRRrOAO...OAO",
        "OO..OAO...OOOO..OAO...OO",
        "...OAO...OAOOAO..OAO....",
        "..OAO...OAO..OAO..OAO...",
        "..OO...OAO....OAO..OO...",
        ".......OO......OO.......",
        "........................",
        "........................",
        "........................",
        "........................",
        "........................"
    ).map { it.replace('w', 'W') }.toTypedArray()

    private val BEAR_BOSS_A = arrayOf(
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

    private val BEAR_BOSS_B = arrayOf(
        "........................",
        "....OOO..........OOO....",
        "...OGGGO........OGGGO...",
        "...OGrGOOOOOOOOOOGrGO...",
        "..OGRRRRRRRRRRRRRRRRGO..",
        "..ORRrRLLLLLLLLLLRrRRO..",
        ".ORrRRREEOORRRREEOORRrO.",
        ".ORrRRRRRRRRRRRRRRRRRrO.",
        ".ORrrRRROGGGGGGORRRrrRO.",
        "..ORrrRROGGWWGGORRrrRO..",
        ".OOORrrRROOOOOORRrRROOO.",
        "OGGGGRrRRAAAAAAARrRGGGGO",
        "OGaaGRrRRAaaaaAARrRGaaGO",
        "OGGGGRrRRRAAAARRRrRGGGGO",
        ".OO.OrrRRRRRRRRRRrrO.OO.",
        "....OrrRRRROORRRRrrO....",
        "....OrrRRRO..ORRRrrO....",
        "...OGrRRRRO..ORRRRrGO...",
        "...OGGGRRRO..ORRRGGGO...",
        "...OGWGGGO....OGGGWGO...",
        "....OOOOO......OOOOO....",
        "........................",
        "........................",
        "........................"
    )

    private val DRAGON_BOSS_A = arrayOf(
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

    private val DRAGON_BOSS_B = arrayOf(
        ".....OO..........OO.....",
        "....OaaO........OaaO....",
        "...OAAaO...OO...OaAAO...",
        "....OAAAO.OaaO.OAAAO....",
        ".....OAAOOAAAAOOAAO.....",
        "....OGRRRRRRRRRRRRGO....",
        "...OGRrRLLLLLLLLRrRGO...",
        "..OGRrREEOORRRREEOORGO..",
        ".OAAORrRRRRRRRRRRRRrOAO.",
        "OAaaOORrrRGGGGGRRrrOOaaO",
        "OAAO..OrrRGGGGGRrrO..OAO",
        ".OO....OrRRAAARRrO....OO",
        ".......OrRRAaARRrO......",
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

    private val EMPRESS_BOSS_A = arrayOf(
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

    private val EMPRESS_BOSS_B = arrayOf(
        ".........O.GG.O.........",
        "........OAGaaGAO........",
        ".......OAAWWWWAAO.......",
        "......OOHHHHHHHHOO......",
        ".....OHHSSssssSSHHO.....",
        ".OO..OHSWESSSSEWSHO..OO.",
        "OaaO..OOSSSSSSSSOO..OaaO",
        "OAaaAO.OOGGaaGGOO.OAaaAO",
        "OAAaAAOOGRRaaRRGOOAAaAAO",
        ".OAAaAAORrRaaRrROAAaAAO.",
        "..OAAAOORrGaaGrROOAAAO..",
        "...OAO.ORrrAArrRO.OAO...",
        "....O..ORrRRRRrRO..O....",
        "......OOrRRRRRRrOO......",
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

    private val BEAST_WOLF_A = arrayOf(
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

    private val BEAST_WOLF_B = arrayOf(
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
        "..OGRrRRRRAAAARRRRrGO...",
        "..OGRrRRRAaaaaARRRrGO...",
        "..ORrRRRRRAAAARRRRRrO...",
        "...ORrrRRRRRRRRRRrrO....",
        "...OrrRRROOOOOORRRrrO...",
        "..OrrRRO........ORRrrO..",
        "..OrrRRO........ORRrrO..",
        ".OAAARRO........ORRAAAO.",
        ".OOOOOO..........OOOOOO.",
        "........................",
        "........................",
        "........................",
        "........................",
        "........................"
    )

    private val BEAST_SERPENT_A = arrayOf(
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

    private val BEAST_SERPENT_B = arrayOf(
        "........OOOOOO..........",
        "......OORRRRRROO........",
        ".....ORrRLLLLRrRO.......",
        "....ORrREEOOEERRrO......",
        "....ORrRRRRRRRRRrO......",
        ".....ORrrROORrrRO.......",
        "......OOrAWWArOO........",
        ".......OORaaROO.........",
        ".......OOrRaaRrOO.......",
        "......OrrRRaaRRrrO......",
        ".....OrrRRROORRRrrO.....",
        ".....OrrRRO..ORRrrO.....",
        "......OrrRRO..ORrRO.....",
        "......OrrRRROOORrRO.....",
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

    // 4 NEW DEDICATED 24x24x2 BEAST FAMILIES
    // 1. WHALE_BOSS (Deep Sea Demonic Whale King)
    private val WHALE_BOSS_A = arrayOf(
        ".......OO......OO.......",
        "......OaaO....OaaO......",
        ".....OAAAOO..OOAAAO.....",
        "...OOOGGGGGGGGGGGGOOO...",
        "..OGRRLLLLLLLLLLLLRRGO..",
        ".OGRRLLLLWWWWWWLLLLRRGO.",
        "OGRrRRAAAAaaaaAAAARRRrGO",
        "ORrRREEOORRRRRREEOORRRrO",
        "ORrRRWWOORRRRRROOWWRRRrO",
        "OrrRRRRRRGGGGGGGRRRRRrrO",
        "OrrRRROOOGGWWGGOOORRRrrO",
        ".OrrROWWWWWWWWWWWWORrrO.",
        ".OrrROWOOOOOOOOOOWORrrO.",
        "..OrrRRRRGGGGGGGRRRRrrO.",
        "..OAAORrrrrrrrrrrROAAO..",
        ".OAaO.OOrrrrrrrrrOO.OaAO",
        ".OAO...OOORRRRROOO...OAO",
        ".OO......OORRRRO......OO",
        "........OAAaaAAO........",
        ".......OAAO..OAAO.......",
        "......OaaO....OaaO......",
        "......OOO......OOO......",
        "........................",
        "........................"
    )

    private val WHALE_BOSS_B = arrayOf(
        "......OO........OO......",
        ".....OaaO......OaaO.....",
        "....OAAAOO....OOAAAO....",
        "...OOOGGGGGGGGGGGGOOO...",
        "..OGRRLLLLLLLLLLLLRRGO..",
        ".OGRRLLLLWWWWWWLLLLRRGO.",
        "OGRrRRAAAAaaaaAAAARRRrGO",
        "ORrRREEOORRRRRREEOORRRrO",
        "ORrRRWWOORRRRRROOWWRRRrO",
        "OrrRRRRRRGGGGGGGRRRRRrrO",
        "OrrRRROOOGGaaGGOOORRRrrO",
        ".OrrROWWWWWWWWWWWWORrrO.",
        ".OrrROWOOOOOOOOOOWORrrO.",
        "..OrrRRRRGGGGGGGRRRRrrO.",
        "..OAAORrrrrrrrrrrROAAO..",
        ".OAaO..OOrrrrrrrrrO.OaAO",
        ".OAO....OORRRRROOO...OAO",
        ".OO......OORRRRO......OO",
        "........OAAaaAAO........",
        "......OOAAO..OAAOO......",
        ".....OaaO......OaaO.....",
        ".....OOO........OOO.....",
        "........................",
        "........................"
    )

    // 2. GOLEM_KNIGHT (Armored Rune Sword Golem / Crimson Blade Warden)
    private val GOLEM_KNIGHT_A = arrayOf(
        ".........OOOOOO.........",
        ".......OOGGGGGGOO.......",
        "......OGRRLLLLRRGO......",
        ".....ORrRROaaORRrrO.....",
        ".....ORrREEOOEERRrO.....",
        ".....OrrRRGGGGGRrrO.....",
        "...OOOGGGGGaaGGGGGOOO...",
        "..OGRRRGGAAAAAAAGGRRGO..",
        ".OGLLRRRGGGGGGGGGRRLLGO.",
        ".ORrRRROOOAAAAOOORRRrRO.",
        "OORrRRRO.OGGGGO.ORRRrROO",
        "OrrRRRO..OGRRGO..ORRRrrO",
        "OAAaAO...OGRRGO...OAAaAO",
        ".OAAO....OGRRGO....OAAO.",
        ".OSSO...OrrRRrrO...OSSO.",
        ".OSSO...OrrRRrrO...OSSO.",
        ".OGGO..OrrROORrrO..OGGO.",
        ".OSSO..OrrO..OrrO..OSSO.",
        ".OSSO..OrRO..ORrO..OSSO.",
        ".OWWO..OGGO..OGGO..OWWO.",
        "..OO...OOOO..OOOO...OO..",
        "........................",
        "........................",
        "........................"
    )

    private val GOLEM_KNIGHT_B = arrayOf(
        ".........OOOOOO.........",
        ".......OOGGGGGGOO.......",
        "......OGRRLLLLRRGO......",
        ".....ORrRROaaORRrrO.....",
        ".....ORrREEOOEERRrO.....",
        ".....OrrRRGGGGGRrrO.....",
        "..OOOOGGGGGaaGGGGGOOOO..",
        ".OGRRRRGGAAAAAAAGGRRRGO.",
        "OGLLRRRGGGGGGGGGGGRRLLGO",
        "ORrRRROOOOAAAAOOOORRRrRO",
        "OORrRRO..OGGGGO..ORRRrOO",
        ".OrrRRO..OGRRGO..ORRRrO.",
        ".OAAaAO..OGRRGO..OAAaAO.",
        "..OAAO...OGRRGO...OAAO..",
        "..OSSO..OrrRRrrO..OSSO..",
        "..OSSO..OrrRRrrO..OSSO..",
        "..OGGO..OrrROORrO.OGGO..",
        "..OSSO..OrrO..OrrO.OSSO.",
        "..OSSO..OrRO..ORrO.OSSO.",
        "..OWWO..OGGO..OGGO.OWWO.",
        "...OO...OOOO..OOOO..OO..",
        "........................",
        "........................",
        "........................"
    )

    // 3. SCORPION_BEAST (Ice Jade Scorpion / Earth King)
    private val SCORPION_BEAST_A = arrayOf(
        "..OOO..............OOO..",
        ".OAAWO............OWAAO.",
        "OAAaAAO....OO....OAAaAAO",
        "OAaAAAOO..OaaO..OOAAAaAO",
        ".OOAAaAO.OAAaAO.OAaAAOO.",
        "...OOAAO.OAaaAO.OAAOO...",
        "....OAAO.OrrrrO.OAAO....",
        ".....OOrRROaaORRrOO.....",
        ".....OrRREEOOEERRrO.....",
        "....OrrRRRAAAARRRrrO....",
        "...OrrRRRRaaaaRRRRrrO...",
        "..OAOOrRRRRRRRRRRrOOAO..",
        ".OAO..OrrRRRRRRrrO..OAO.",
        "OAO...OAOOrRRRROAO...OAO",
        "OO...OAO..OOOO..OAO...OO",
        "....OAO..OOGGGO..OAO....",
        "...OO...OAAaAAaO..OO....",
        ".......OAAWWAAWWO.......",
        "........OOAAAAaAO.......",
        ".........OORRRaaO.......",
        "..........OOWWaO........",
        "...........OaaO.........",
        "............OO..........",
        "........................"
    )

    private val SCORPION_BEAST_B = arrayOf(
        ".OOO................OOO.",
        "OAAWO..............OWAAO",
        "OAaAAO.....OO.....OAAaAO",
        ".OOaAAO...OaaO...OAaAOO.",
        "..OOAAaO.OAAaAO.OaAAOO..",
        "...OOAAO.OAaaAO.OAAOO...",
        "....OAAO.OrrrrO.OAAO....",
        ".....OOrRROaaORRrOO.....",
        ".....OrRREEOOEERRrO.....",
        "....OrrRRRAAAARRRrrO....",
        "...OrrRRRRaaaaRRRRrrO...",
        "..OAOOrRRRRRRRRRRrOOAO..",
        ".OAO..OrrRRRRRRrrO..OAO.",
        "OAO..OAOOrRRRRrOAO...OAO",
        "OO..OAO...OOOO..OAO...OO",
        "...OAO...OOGGGO..OAO....",
        "...OO...OAAaAAaO..OO....",
        ".......OAAWWAAWWO.......",
        "........OOAAAAaAO.......",
        ".........OORRRaaO.......",
        "..........OOWWaO........",
        "...........OaaO.........",
        "............OO..........",
        "........................"
    )

    // 4. SPIRIT_PLANT (Bamboo / Pink Lady / Thunder Hell Vine / Emerald Tree)
    private val SPIRIT_PLANT_A = arrayOf(
        ".......OO......OO.......",
        "......OaaO....OaaO......",
        "....OOOAAOOOOOOAAOOO....",
        "...OaaAAAAAAAAAAAAaaO...",
        "..OAAWWAAAAAAAAaAWWAAO..",
        "..OAaOORRRRRRRRRROOaAO..",
        "...OOOrRRLLLLLLRRrOOO...",
        "....OrRREEOOOOEERRrO....",
        "....OrRRRRAAAARRRRrO....",
        ".....OrrRRaaaaRRrrO.....",
        "..OO..OrrRRaaRRrrO..OO..",
        ".OaaO..OOrRRRRrOO..OaaO.",
        "OAAaOO..OORaaROO..OOaAAO",
        "OAaAAaOOOrrRRrrOOOaaAAaO",
        ".OOAAaAOrRRRRRRrOAaAAOO.",
        "...OOAAOrRRRRRRrOAAOO...",
        ".....OOOrrRRRRrrOOO.....",
        "......OrrRROORrrO.......",
        ".....OrrRRO..ORrrO......",
        "....OrrRRO....ORrrO.....",
        "....OAAAO......OAAAO....",
        ".....OOO........OOO.....",
        "........................",
        "........................"
    )

    private val SPIRIT_PLANT_B = arrayOf(
        "......OO........OO......",
        ".....OaaO......OaaO.....",
        "...OOOAAOOOOOOOOAAOOO...",
        "..OaaAAAAAAAAAAAAAAaaO..",
        "..OAAWWAAAAAAAAaAWWAAO..",
        "..OAaOORRRRRRRRRROOaAO..",
        "...OOOrRRLLLLLLRRrOOO...",
        "....OrRREEOOOOEERRrO....",
        "....OrRRRRAAAARRRRrO....",
        ".....OrrRRaaaaRRrrO.....",
        ".OO...OrrRRaaRRrrO...OO.",
        "OaaO...OOrRRRRrOO...OaaO",
        "OAAaOO..OORaaROO..OOaAAO",
        ".OOaAAaOOrrRRrrOOaAAaOO.",
        "..OOAAaAOrRRRRrOAaAAOO..",
        "...OOAAOrrRRRRrrOAAOO...",
        ".....OOOrrRRRRrrOOO.....",
        "......OrrRROORrrO.......",
        ".....OrrRRO..ORrrO......",
        "....OrrRRO....ORrrO.....",
        "....OAAAO......OAAAO....",
        ".....OOO........OOO.....",
        "........................",
        "........................"
    )

    fun allHeroAndEnemyMatrices(): Map<String, Array<String>> = mapOf(
        "hero_0" to HERO_FRAME_0,
        "hero_1" to HERO_FRAME_1,
        "hero_2" to HERO_FRAME_2,
        "hero_3" to HERO_FRAME_3,
        "spider_a" to SPIDER_BOSS_A,
        "spider_b" to SPIDER_BOSS_B,
        "bear_a" to BEAR_BOSS_A,
        "bear_b" to BEAR_BOSS_B,
        "dragon_a" to DRAGON_BOSS_A,
        "dragon_b" to DRAGON_BOSS_B,
        "empress_a" to EMPRESS_BOSS_A,
        "empress_b" to EMPRESS_BOSS_B,
        "wolf_a" to BEAST_WOLF_A,
        "wolf_b" to BEAST_WOLF_B,
        "serpent_a" to BEAST_SERPENT_A,
        "serpent_b" to BEAST_SERPENT_B,
        "whale_a" to WHALE_BOSS_A,
        "whale_b" to WHALE_BOSS_B,
        "golem_a" to GOLEM_KNIGHT_A,
        "golem_b" to GOLEM_KNIGHT_B,
        "scorpion_a" to SCORPION_BEAST_A,
        "scorpion_b" to SCORPION_BEAST_B,
        "plant_a" to SPIRIT_PLANT_A,
        "plant_b" to SPIRIT_PLANT_B
    )

    fun DrawScope.drawHeroSprite(
        center: Offset,
        pixelSize: Float,
        element: ElementType,
        isEvolved: Boolean,
        capeFrameAlt: Boolean = false,
        hitFlashWhite: Boolean = false,
        frameIndex: Int = if (capeFrameAlt) 1 else 0,
        hasShield: Boolean = false,
        animPhase: Float = 0f,
        alpha: Float = 1f
    ) {
        val accent = if (isEvolved) Color(0xFFFFD859) else element.color
        val glow = if (isEvolved) Color(0xFFFFF8CC) else element.glowColor
        // Adjust pixel size to keep visual silhouette clean against 32x32 resolution (32px * 0.75 = 24px world equivalent)
        val unit = pixelSize * 0.78f

        // Luminous rim aura behind hero
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.28f * alpha), Color.Transparent),
                center = center,
                radius = unit * 18f
            ),
            radius = unit * 18f,
            center = center,
            blendMode = BlendMode.Plus
        )

        val heroMatrix = when (frameIndex.coerceIn(0, 3)) {
            1 -> HERO_FRAME_1
            2 -> HERO_FRAME_2
            3 -> HERO_FRAME_3
            else -> HERO_FRAME_0
        }

        drawMatrix(
            matrix = heroMatrix,
            center = center,
            pixelSize = unit,
            robeMid = Color(0xFF282442),
            robeDark = Color(0xFF151226),
            robeLight = Color(0xFF4C4575),
            accent = accent,
            accentGlow = glow,
            eyeColor = glow,
            hitFlashWhite = hitFlashWhite,
            flipX = false,
            globalAlpha = alpha
        )

        // Evolved golden pixel crown + floating halo orbs
        if (isEvolved && !hitFlashWhite) {
            val crownY = center.y - 16.5f * unit
            val cpx = unit * 1.1f
            listOf(-3, -1, 1, 3).forEachIndexed { idx, dx ->
                val h = if (idx == 1 || idx == 2) 2.2f else 1.5f
                drawRect(
                    color = Color(0xFFFFD859).copy(alpha = 0.94f * alpha),
                    topLeft = Offset(center.x + dx * cpx - cpx * 0.5f, crownY - cpx * h),
                    size = Size(cpx, cpx * h)
                )
            }
            drawRect(
                color = Color(0xFFFFF8CC).copy(alpha = 0.85f * alpha),
                topLeft = Offset(center.x - 4f * cpx, crownY),
                size = Size(8f * cpx, cpx * 0.8f)
            )
        }

        // Hero energy shield overlay
        if (hasShield) {
            drawShieldOverlay(center = center, radius = unit * 18f, animPhase = animPhase, color = Color(0xFF66E8FF), alpha = alpha)
        }
    }

    fun DrawScope.drawMartialSoulPhantom(
        center: Offset,
        pixelSize: Float,
        spriteKey: String,
        element: ElementType,
        alpha: Float = 0.90f,
        soulId: String = "",
        isEvolved: Boolean = false,
        animPhase: Float = 0f
    ) {
        val resolvedSoulId = soulId.ifBlank {
            when (spriteKey) {
                "metal" -> "clear_sky_hammer"
                "fire" -> "evil_phoenix"
                "wind" -> "swift_swallow"
                "light" -> "six_winged_angel"
                "thunder" -> "blue_lightning_dragon"
                "grass" -> "blue_silver_grass"
                "poison" -> "jade_phosphor_serpent"
                "ice" -> "ice_scorpion"
                "earth" -> "titan_ape"
                else -> "spirit_eyes"
            }
        }
        with(PixelSoulAndBoneArt) {
            drawMartialSoulArt(
                soulId = resolvedSoulId,
                isEvolved = isEvolved,
                center = center,
                size = pixelSize * 18f,
                animPhase = animPhase,
                alpha = alpha
            )
        }
    }

    fun DrawScope.drawEnemySprite(
        center: Offset,
        pixelSize: Float,
        spriteKey: String,
        element: ElementType,
        hitFlashWhite: Boolean = false,
        isFrozen: Boolean = false,
        frameIndex: Int = 0,
        isStunned: Boolean = false,
        isRooted: Boolean = false,
        isBurning: Boolean = false,
        isPoisoned: Boolean = false,
        isEnraged: Boolean = false,
        hasShield: Boolean = false,
        animPhase: Float = 0f
    ) {
        val alt = (frameIndex % 2) == 1
        val mat = when (spriteKey) {
            "spider" -> if (alt) SPIDER_BOSS_B else SPIDER_BOSS_A
            "bear" -> if (alt) BEAR_BOSS_B else BEAR_BOSS_A
            "dragon" -> if (alt) DRAGON_BOSS_B else DRAGON_BOSS_A
            "empress", "angel" -> if (alt) EMPRESS_BOSS_B else EMPRESS_BOSS_A
            "whale" -> if (alt) WHALE_BOSS_B else WHALE_BOSS_A
            "golem" -> if (alt) GOLEM_KNIGHT_B else GOLEM_KNIGHT_A
            "scorpion" -> if (alt) SCORPION_BEAST_B else SCORPION_BEAST_A
            "plant" -> if (alt) SPIRIT_PLANT_B else SPIRIT_PLANT_A
            "snake" -> if (alt) BEAST_SERPENT_B else BEAST_SERPENT_A
            else -> if (alt) BEAST_WOLF_B else BEAST_WOLF_A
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

        if (isEnraged) {
            val pulse = 0.85f + 0.15f * sin(animPhase * 4f * PI.toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66FF2A4D), Color(0x28FF5722), Color.Transparent),
                    center = center,
                    radius = pixelSize * 15.5f * pulse
                ),
                radius = pixelSize * 15.5f * pulse,
                center = center,
                blendMode = BlendMode.Plus
            )
        }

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

        val boxW = mat[0].length * pixelSize * 0.88f
        val boxH = mat.size * pixelSize * 0.88f
        val topLeft = Offset(center.x - boxW / 2f, center.y - boxH / 2f)

        // Shield hexagon aura
        if (hasShield) {
            drawShieldOverlay(center = center, radius = pixelSize * 13.5f, animPhase = animPhase, color = Color(0xFFF29D38), alpha = 0.9f)
        }

        // Rooted emerald vines across lower limbs
        if (isRooted) {
            val vineColor = Color(0xFF47D967)
            val vineLight = Color(0xFFB3FFC2)
            for (v in 0 until 4) {
                val vy = center.y + boxH * 0.12f + v * pixelSize * 1.6f
                val vx = center.x - boxW * 0.42f + (if (v % 2 == 0) 0f else pixelSize * 0.8f)
                drawRect(vineColor, topLeft = Offset(vx, vy), size = Size(boxW * 0.80f, pixelSize * 0.9f))
                drawRect(vineLight, topLeft = Offset(vx + pixelSize * 2f, vy - pixelSize * 0.3f), size = Size(pixelSize * 1.3f, pixelSize * 0.6f))
            }
        }

        // Frozen crystal prism overlay
        if (isFrozen) {
            drawRect(color = Color(0x554DD9FF), topLeft = topLeft, size = Size(boxW, boxH))
            drawRect(color = Color(0xCCDCFAFF), topLeft = topLeft, size = Size(boxW, pixelSize * 1.4f))
            drawRect(color = Color(0x998BEFFF), topLeft = Offset(topLeft.x, topLeft.y + boxH * 0.45f), size = Size(boxW, pixelSize * 0.9f))
        }

        // Burning crimson-orange pixel embers
        if (isBurning) {
            val fPhase = animPhase * 3f
            for (i in 0 until 5) {
                val fx = center.x + sin(fPhase + i * 1.3f) * boxW * 0.38f
                val fy = topLeft.y + boxH * (0.25f + (1f - ((fPhase + i * 0.22f) % 1f)) * 0.65f)
                drawRect(
                    color = if (i % 2 == 0) Color(0xFFFF6E40) else Color(0xFFFFD54F),
                    topLeft = Offset(fx, fy),
                    size = Size(pixelSize * 1.2f, pixelSize * 1.5f)
                )
            }
        }

        // Poisoned violet bubbles rising
        if (isPoisoned) {
            val pPhase = animPhase * 2.4f
            for (i in 0 until 4) {
                val px = center.x + cos(pPhase + i * 1.7f) * boxW * 0.34f
                val py = topLeft.y + boxH * (0.20f + (1f - ((pPhase + i * 0.28f) % 1f)) * 0.70f)
                drawRect(
                    color = if (i % 2 == 0) Color(0xFFC066FF) else Color(0xFF7BFFA8),
                    topLeft = Offset(px, py),
                    size = Size(pixelSize * 1.3f, pixelSize * 1.3f)
                )
            }
        }

        // Stunned orbiting electric stars above head
        if (isStunned) {
            for (s in 0 until 3) {
                val angle = animPhase * 2f * PI.toFloat() + s * (2f * PI.toFloat() / 3f)
                val sx = center.x + cos(angle) * boxW * 0.36f
                val sy = topLeft.y - pixelSize * 1.4f + sin(angle) * pixelSize * 1.2f
                drawRect(
                    color = Color(0xFFFFE57F),
                    topLeft = Offset(sx - pixelSize * 0.75f, sy - pixelSize * 0.75f),
                    size = Size(pixelSize * 1.5f, pixelSize * 1.5f)
                )
            }
        }
    }

    private fun DrawScope.drawShieldOverlay(
        center: Offset,
        radius: Float,
        animPhase: Float,
        color: Color,
        alpha: Float
    ) {
        val pulse = 1f + 0.04f * sin(animPhase * 2f * PI.toFloat())
        val r = radius * pulse
        val hexPath = Path()
        for (i in 0 until 6) {
            val a = (PI / 3.0 * i + animPhase * 0.4).toFloat()
            val px = center.x + cos(a) * r
            val py = center.y + sin(a) * r
            if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
        }
        hexPath.close()
        drawPath(hexPath, color = color.copy(alpha = 0.14f * alpha))
        drawPath(hexPath, color = color.copy(alpha = 0.72f * alpha), style = Stroke(width = 1.6f))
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
