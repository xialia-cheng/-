package com.example.ui.vfx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.DivineArmor
import com.example.model.ElementType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft 16-bit JRPG pixel art renderer (v9.1):
 * - 32x32 4-frame 3/4-stance Douluo Hero facing right (flowing ponytail, sculpted face,
 *   sleek gold-trimmed tunic, dynamic waving cloak, grounded boots on row 30)
 * - 10 distinct 28x28 2-frame side-profile Douluo Spirit Beasts & Bosses facing left
 *   (grounded feet on rows 25-26 so shadows & spirit rings hug the base)
 * - Martial Soul phantom delegation to [PixelSoulAndBoneArt]
 * - Crisp pixel status overlays (freeze, stun, root, burn, poison, enrage, shield)
 */
object PixelSprites {

    private val scratchShieldPath by lazy { Path() }

    // Palette keys:
    // '.' transparent, 'O' obsidian outline (#070712)
    // 'H' dark indigo-black hair, 'h' hair specular highlight
    // 'S' warm fair skin, 's' skin contour shadow, 'F' bright skin highlight
    // 'R' robe/body mid, 'r' robe/body deep shadow, 'L' robe/body light highlight
    // 'C' cloak/membrane accent mid, 'c' cloak/membrane deep fold
    // 'M' cold steel / silver / fang / claw, 'm' steel dark shadow
    // 'G' forged gold trim, 'g' bronze gold shadow
    // 'A' element primary accent, 'a' element bright glow
    // 'W' pure white specular / eye glint, 'E' glowing iris / eye accent

    // =========================================================================
    // HERO — 32 x 32 across 4 animation frames (3/4 stance facing RIGHT)
    // 32 cols: 01234567890123456789012345678901
    // =========================================================================

    private val HERO_FRAME_0 = arrayOf(
        "................................",
        ".............OOOOOO.............",
        "...........OOHHhhHHOO...........",
        ".........OOHHhHHHHHHHO..........",
        "......OO.OHhHHHHhhHHHHO.........",
        "....OOHHOOHHHGGGGGGHHHO.........",
        "...OHhHHOOHHHOOOOOOHHHO.........",
        "...OHO.OOHHSSFFFFFFSSHO.........",
        "....O...OHSSWOESSWEOFHO.........",
        "........OHSSWOESSWEOFHO.........",
        "........OOHSSFFFFSSSHOO.........",
        ".........O.OOsSSSSsOO...........",
        "........OOOCCOGGGGGOOO..........",
        ".......OCCcCRRGaaGRRRLO.........",
        "......OCccCRLLGAaAGLLRGO........",
        ".....OCccCRrRRGGGGGRRRrGO.......",
        ".....OCcCRrRRLRaaRRLRRrMO.......",
        "....OCccCRrRRRRGGGRRRRrMO.......",
        "....OCcC.ORrRRGGGGGRRrSMO.......",
        "...OCccO.ORrRLGaaGLRrROO........",
        "...OCcO..ORrrRRRRRRrrRO.........",
        "....OO...ORrRLROORLRrRO.........",
        ".........ORrRRO..ORRrRO.........",
        ".........ORrRO....ORrRO.........",
        "........OrrRRO....ORrrRO........",
        "........OrrRO......ORrrO........",
        "........OGrGO......OGrGO........",
        "........OGrGO......OGrGO........",
        ".......OOGGGO.....OOGGGOO.......",
        ".......OGGMWO.....OGGMWWO.......",
        ".......OOOOOO.....OOOOOOO.......",
        "................................"
    )

    private val HERO_FRAME_1 = arrayOf(
        "................................",
        ".............OOOOOO.............",
        "...........OOHHhhHHOO...........",
        ".........OOHHhHHHHHHHO..........",
        ".....OO..OHhHHHHhhHHHHO.........",
        "...OOHHHOOHHHGGGGGGHHHO.........",
        "..OHhHHHOOHHHOOOOOOHHHO.........",
        "..OHO..OOHHSSFFFFFFSSHO.........",
        "...O....OHSSWOESSWEOFHO.........",
        "........OHSSWOESSWEOFHO.........",
        "........OOHSSFFFFSSSHOO.........",
        ".........O.OOsSSSSsOO...........",
        ".......OOOOCCOGGGGGOOO..........",
        "......OCCcCRRGaaGRRRLO..........",
        ".....OCccCRLLGAaAGLLRGO.........",
        "....OCccCRrRRGGGGGRRRrGO........",
        "...OCccCRrRRLRaaRRLRRrMO........",
        "...OCcC.ORrRRRRGGGRRRRrMO.......",
        "..OCccO..ORrRRGGGGGRRrSMO.......",
        "..OCcO...ORrRLGaaGLRrROO........",
        "...OO....ORrrRRRRRRrrRO.........",
        ".........ORrRLROORLRrRO.........",
        ".........ORrRRO..ORRrRO.........",
        ".........ORrRO....ORrRO.........",
        "........OrrRRO....ORrrRO........",
        "........OrrRO......ORrrO........",
        "........OGrGO......OGrGO........",
        "........OGrGO......OGrGO........",
        ".......OOGGGO.....OOGGGOO.......",
        ".......OGGMWO.....OGGMWWO.......",
        ".......OOOOOO.....OOOOOOO.......",
        "................................"
    )

    private val HERO_FRAME_2 = arrayOf(
        "................................",
        "................................",
        ".............OOOOOO.............",
        "...........OOHHhhHHOO...........",
        ".....OO..OOHHhHHHHHHHO..........",
        "...OOHHHOOHhHHHHhhHHHHO.........",
        "..OHhHHO.OHHHGGGGGGHHHO.........",
        "...OO..OOHHHHOOOOOOHHHO.........",
        "........OHHSSFFFFFFSSHO.........",
        "........OHSSWOESSWEOFHO.........",
        "........OHSSWOESSWEOFHO.........",
        "........OOHSSFFFFSSSHOO.........",
        ".......OOOCCOOsSSSSsOO..........",
        "......OCCcCRROGGGGGOOO..........",
        ".....OCccCRLLRGaaGRRRLO.........",
        "....OCccCRrRLGAaAGLLRGO.........",
        "....OCcCRrRRRGGGGGRRRrGO........",
        "...OCccORrRRLRaaRRLRRrMO........",
        "...OCcO..ORrRRRGGGRRRrSMO.......",
        "....OO...ORrRLGaaGLRrROO........",
        ".........ORrrRRRRRRrrRO.........",
        ".........ORrRLROORLRrRO.........",
        ".........ORrRRO..ORRrRO.........",
        "........OrrRRO....ORrrRO........",
        "........OrrRRO....ORrrRO........",
        "........OrrRO......ORrrO........",
        "........OGrGO......OGrGO........",
        "........OGrGO......OGrGO........",
        ".......OOGGGO.....OOGGGOO.......",
        ".......OGGMWO.....OGGMWWO.......",
        ".......OOOOOO.....OOOOOOO.......",
        "................................"
    )

    private val HERO_FRAME_3 = arrayOf(
        "................................",
        ".............OOOOOO.............",
        "...........OOHHhhHHOO...........",
        ".........OOHHhHHHHHHHO..........",
        ".......OOOHhHHHHhhHHHHO.........",
        ".....OOHHOHHHGGGGGGHHHO.........",
        "....OHhHHOHHHOOOOOOHHHO.........",
        "....OHO.OOHSSFFFFFFSSHO.........",
        ".....O...OHSSWOESSWEOFHO........",
        "........OHSSWOESSWEOFHO.........",
        "........OOHSSFFFFSSSHOO.........",
        ".........O.OOsSSSSsOO...........",
        "........OOOCCOGGGGGOOO..........",
        ".......OCCcCRRGaaGRRRLO.........",
        "......OCccCRLLGAaAGLLRGO........",
        ".....OCccCRrRRGGGGGRRRrGO.......",
        ".....OCcCRrRRLRaaRRLRRrMO.......",
        ".....OCcORrRRRRGGGRRRRrMO.......",
        "....OCcO.ORrRRGGGGGRRrSMO.......",
        "....OOO..ORrRLGaaGLRrROO........",
        ".........ORrrRRRRRRrrRO.........",
        ".........ORrRLROORLRrRO.........",
        ".........ORrRRO..ORRrRO.........",
        ".........ORrRO....ORrRO.........",
        "........OrrRRO....ORrrRO........",
        "........OrrRO......ORrrO........",
        "........OGrGO......OGrGO........",
        "........OGrGO......OGrGO........",
        ".......OOGGGO.....OOGGGOO.......",
        ".......OGGMWO.....OGGMWWO.......",
        ".......OOOOOO.....OOOOOOO.......",
        "................................"
    )

    // =========================================================================
    // 10 BEAST FAMILIES — 28 x 28 x 2 Frames (Natively facing LEFT toward Hero)
    // Feet/base grounded on rows 25-26 so shadows & spirit rings hug the ground.
    // 28 cols: 0123456789012345678901234567
    // =========================================================================

    // 1. WOLF (Flame / Wind / Shadow Dire Wolf — crouching pounce profile facing left!)
    private val BEAST_WOLF_A = arrayOf(
        "............................",
        "............................",
        "............................",
        ".......OO...OO..............",
        "......OAO..OAO..............",
        "......ORAOORAO..............",
        ".....ORLLRRRRRO........OO...",
        "....ORLLRRRRAAAO......OaaO..",
        "..OORREWRRRAaaAAO....OAaaO..",
        ".ORRRROORRRAaAAAAO..OAaAAO..",
        "ORMMWWMRRRRAAAAARROOAAaAO...",
        "OOMOWOMRRRRAaARRRRRRAaAO....",
        "..OOOOORrRRRRRRRRRRRRAO.....",
        "......ORrrRRRRLLRRRRrRO.....",
        "......ORrRRRRRRRRRRRrRO.....",
        "......OrrRRLRRRRRRrRrRO.....",
        ".....OrrRROORRRRRrORrRO.....",
        "....OrrRRO..OrrrrO.ORrRO....",
        "....OrRRO....OOOO..OrrRO....",
        "...OrrRO............ORrRO...",
        "...OrRRO............OrrRO...",
        "..OrrRO..............ORrRO..",
        "..OrRO................ORrO..",
        ".OMMRO................ORMMO.",
        ".OWMOO................OOMWO.",
        ".OOOO..................OOOO.",
        "............................",
        "............................"
    )

    private val BEAST_WOLF_B = arrayOf(
        "............................",
        "............................",
        "............................",
        ".......OO...OO.........OO...",
        "......OAO..OAO........OaaO..",
        "......ORAOORAO.......OAaaO..",
        ".....ORLLRRRRRO.....OAaAAO..",
        "....ORLLRRRRAAAO...OAAaAO...",
        "..OORREWRRRAaaAAO..OAaAO....",
        ".ORRRROORRRAaAAAAOOAAAO.....",
        "ORMMWWMRRRRAAAAARRRRAO......",
        "OOMOWOMRRRRAaARRRRRrRO......",
        "..OOOOORrRRRRRRRRRRrRO......",
        "......ORrrRRRRLLRRRrRO......",
        "......ORrRRRRRRRRRRrRO......",
        ".....OrrRRLRRRRRRrRrRO......",
        "....OrrRROORRRRRrORrRO......",
        "...OrrRRO..OrrrrO.ORrRO.....",
        "...OrRRO....OOOO...ORrRO....",
        "..OrrRO.............ORrRO...",
        "..OrRRO..............OrrRO..",
        "..OrRO................ORrO..",
        "..OrRO................ORrO..",
        ".OMMRO................ORMMO.",
        ".OWMOO................OOMWO.",
        ".OOOO..................OOOO.",
        "............................",
        "............................"
    )

    // 2. SERPENT (Mandala / Jade Phosphor Viper — coiled body, flared hood & forked tongue!)
    private val BEAST_SERPENT_A = arrayOf(
        "............................",
        "............................",
        "........OOOOOO..............",
        "......OORLLLLROO............",
        ".....ORLLRRRRAAAO...........",
        "....ORREWRRRAaaAAO..........",
        "....ORRRROORRAAAaO..........",
        "..OOOMMWWMRRRAAaAO..........",
        ".OEEOOMMMRRRRRAAO...........",
        "..O..OOORrrRRRRRO...........",
        "........OrrRRAAAO...........",
        ".........OrrRAaaAO..........",
        "..........OrrRAAAO..........",
        ".........OrrRRRRrRO.........",
        ".......OOrRRLLRRRRrOO.......",
        ".....OOrRRRRAAARRRRRrOO.....",
        "....OrrRRRAaaaaARRRRRrrO....",
        "....OrrRRRRAAAAARRRRRrrO....",
        ".....OrrRRRRRRRRRRRRrrO.....",
        "....OrrRRROOOOOOOORRRrrO....",
        "...OrrRRLLRRRRRRRRLLRRrrO...",
        "..OrrRRRAAAARRRRAAAARRRrrO..",
        "..OrrRRRAaaARRRRAaaARRRrrO..",
        "...OrrrRRRRRRRRRRRRRRrrrO...",
        "....OOrrrrrrrrrrrrrrrrOO....",
        "......OOOOOOOOOOOOOOOO......",
        "............................",
        "............................"
    )

    private val BEAST_SERPENT_B = arrayOf(
        "............................",
        "............................",
        ".......OOOOOO...............",
        ".....OORLLLLROO.............",
        "....ORLLRRRRAAAO............",
        "...ORREWRRRAaaAAO...........",
        "...ORRRROORRAAAaO...........",
        ".OOOMMWWMRRRAAaAO...........",
        "OEEO.OMMMRRRRRAAO...........",
        ".O...OOORrrRRRRRO...........",
        "........OrrRRAAAO...........",
        ".........OrrRAaaAO..........",
        "..........OrrRAAAO..........",
        ".........OrrRRRRrRO.........",
        ".......OOrRRLLRRRRrOO.......",
        ".....OOrRRRRAAARRRRRrOO.....",
        "....OrrRRRAaaaaARRRRRrrO....",
        "....OrrRRRRAAAAARRRRRrrO....",
        ".....OrrRRRRRRRRRRRRrrO.....",
        "....OrrRRROOOOOOOORRRrrO....",
        "...OrrRRLLRRRRRRRRLLRRrrO...",
        "..OrrRRRAAAARRRRAAAARRRrrO..",
        "..OrrRRRAaaARRRRAaaARRRrrO..",
        "...OrrrRRRRRRRRRRRRRRrrrO...",
        "....OOrrrrrrrrrrrrrrrrOO....",
        "......OOOOOOOOOOOOOOOO......",
        "............................",
        "............................"
    )

    // 3. SPIDER (Man-Faced Demon Spider — high venomous abdomen, crimson eyes & 8 jagged spears!)
    private val BEAST_SPIDER_A = arrayOf(
        "............................",
        "............................",
        "............OOOOOO..........",
        "..........OORRRRRROO........",
        ".........ORRAAaaAARRO.......",
        "....OO..ORRAaWWWWaARRO..OO..",
        "...OAAO.ORRAAaaaaAARRO.OAAO.",
        "..OAaO..OrrRRRRRRRRrrO..OaAO",
        "..OAO..OOrRRLLRRRRRRrOO..OAO",
        ".OAO..OAOORRRRRRRRRROOAO..OA",
        ".OO..OAOORREEROOEERRO.OAO.OO",
        "....OAO.ORRRRROORRRRO..OAO..",
        "...OAO..OOMWMO..OMWMO...OAO.",
        "..OAO..OAOOrrRRRRrrOOAO..OAO",
        ".OAO..OAO.OrrRAArrRO.OAO..OA",
        ".OO..OAO..OrrRAarrRO..OAO.OO",
        "....OAO..OAOrrRRrrOAO..OAO..",
        "...OAO..OAO.OrrrrO.OAO..OAO.",
        "..OAO..OAO...OOOO...OAO..OAO",
        "..OAO..OAO..........OAO..OAO",
        ".OAO..OAO............OAO..OA",
        ".OAO..OAO............OAO..OA",
        ".OAO..OAO............OAO..OA",
        ".OAO..OAO............OAO..OA",
        ".OMO..OMO............OMO..OM",
        ".OO...OO..............OO..OO",
        "............................",
        "............................"
    )

    private val BEAST_SPIDER_B = arrayOf(
        "............................",
        "............OOOOOO..........",
        "..........OORRRRRROO........",
        ".........ORRAAaaAARRO.......",
        "...OO...ORRAaWWWWaARRO...OO.",
        "..OAAO..ORRAAaaaaAARRO..OAAO",
        ".OAaO...OrrRRRRRRRRrrO...OaA",
        ".OAO...OOrRRLLRRRRRRrOO...OA",
        "OAO...OAOORRRRRRRRRROOAO..OO",
        "OO...OAOORREEROOEERRO.OAO...",
        "....OAO.ORRRRROORRRRO..OAO..",
        "...OAO..OOMWMO..OMWMO...OAO.",
        "..OAO..OAOOrrRRRRrrOOAO..OAO",
        ".OAO..OAO.OrrRAArrRO.OAO..OA",
        ".OO..OAO..OrrRAarrRO..OAO.OO",
        "....OAO..OAOrrRRrrOAO..OAO..",
        "...OAO..OAO.OrrrrO.OAO..OAO.",
        "..OAO..OAO...OOOO...OAO..OAO",
        "..OAO..OAO..........OAO..OAO",
        ".OAO..OAO............OAO..OA",
        ".OAO..OAO............OAO..OA",
        ".OAO..OAO............OAO..OA",
        ".OAO..OAO............OAO..OA",
        ".OAO..OAO............OAO..OA",
        ".OMO..OMO............OMO..OM",
        ".OO...OO..............OO..OO",
        "............................",
        "............................"
    )

    // 4. BEAR / TITAN (Dark Gold Terrorclaw Bear / Titan Ape — hulking muscular side-brawler!)
    private val BEAST_BEAR_A = arrayOf(
        "............................",
        "............................",
        "........OOO....OOO..........",
        ".......OGRROOOORRGO.........",
        "......OGRRLLLLLLRRGO........",
        ".....ORRRREWOOWERRRRO.......",
        "....ORrRRRRRRRRRRRRrRO......",
        "....ORrRRGWWWWWWGRRrRO......",
        "...OORrRROOOOOOOORRrROO.....",
        "..OGGRrRRRRGGGGGRRRRrGGO....",
        ".OGRLLRRRRGAAAAAGRRRRLLGO...",
        ".ORrRRRRRRGAaaaaAGRRRRRrRO..",
        "OOrRRRRRRRGAAAAAGRRRRRRRrOO.",
        "OrrRRRLRRRRGGGGGRRRRLRRRRrrO",
        "OrrRRRRRRRRRRRRRRRRRRRRRRrrO",
        "OrrRROORrRRRRRRRRRRrROORRrrO",
        "OrrRO..ORrRRRRRRRRrRO..ORrrO",
        "OMMRO..ORrRRRrrRRRrRO..ORMMO",
        "OWWMO..ORrrRROORrrRRO..OMWWO",
        ".OOOO..OrrRRO..ORrrRO..OOOO.",
        ".......OrrRO....ORrrO.......",
        ".......OrrRO....ORrrO.......",
        "......OrrRRO....ORrrRO......",
        "......OGGRRO....ORRGGO......",
        ".....OMMWGGO....OGGWMMO.....",
        ".....OOOOOOO....OOOOOOO.....",
        "............................",
        "............................"
    )

    private val BEAST_BEAR_B = arrayOf(
        "............................",
        "........OOO....OOO..........",
        ".......OGRROOOORRGO.........",
        "......OGRRLLLLLLRRGO........",
        ".....ORRRREWOOWERRRRO.......",
        "....ORrRRRRRRRRRRRRrRO......",
        "....ORrRRGWWWWWWGRRrRO......",
        "...OORrRROOOOOOOORRrROO.....",
        "..OGGRrRRRRGGGGGRRRRrGGO....",
        ".OGRLLRRRRGAAAAAGRRRRLLGO...",
        "OORrRRRRRRGAaaaaAGRRRRRrROO.",
        "OrrRRRRRRRGAAAAAGRRRRRRRRrrO",
        "OrrRRRLRRRRGGGGGRRRRLRRRRrrO",
        "OrrRRRRRRRRRRRRRRRRRRRRRRrrO",
        "OrrRROORrRRRRRRRRRRrROORRrrO",
        "OMMRO..ORrRRRRRRRRrRO..ORMMO",
        "OWWMO..ORrRRRrrRRRrRO..OMWWO",
        ".OOOO..ORrrRROORrrRRO..OOOO.",
        ".......OrrRRO..ORrrRO.......",
        ".......OrrRO....ORrrO.......",
        ".......OrrRO....ORrrO.......",
        ".......OrrRO....ORrrO.......",
        "......OrrRRO....ORrrRO......",
        "......OGGRRO....ORRGGO......",
        ".....OMMWGGO....OGGWMMO.....",
        ".....OOOOOOO....OOOOOOO.....",
        "............................",
        "............................"
    )

    // 5. DRAGON (Azure Bull Python / Thunder Dragon — winged side-profile wyrm facing left!)
    private val BEAST_DRAGON_A = arrayOf(
        "............................",
        ".........OO........OOO......",
        "........OGGO.....OOCCCO.....",
        ".......OGaGO...OOCCaCCCO....",
        "....OOOGGGGO..OCcCCaaCCCO...",
        "...ORLLRRRRGO.OCcCAAAaCCO...",
        "..ORREWRRRRROOCcCAAaaACCO...",
        ".ORRRRROORRRROCCcCAAAACCO...",
        "ORMMWWMRRRRRRROCCcCCCCCO....",
        ".OOMOWORrRRRRRROOOCCCCO.....",
        "...OOOOORrRGGGRRRROOOO......",
        ".......ORrRGaaGRRRRRO.......",
        ".......ORrRGGGRRRRRrRO..OO..",
        "......ORrRGGGRRRRRRRrO.OaaO.",
        "......ORrRGGGRRRRRRRrOOAAaO.",
        ".....ORrRGGGRRRRRRRRRRAAaO..",
        ".....ORrRGGGRRRRRRRRRRAAO...",
        ".....ORrrRGRRRRRRRRRRrRO....",
        "......ORrrRRRRRRRRRRrrO.....",
        "......OrrRROOOOOOORrrRO.....",
        ".....OrrRRO......OrrRRO.....",
        ".....OrrRO........OrrRO.....",
        "....OrrRO..........OrrRO....",
        "....OMMRO..........ORMMO....",
        "...OWWMOO..........OOMWWO...",
        "...OOOOO............OOOOO...",
        "............................",
        "............................"
    )

    private val BEAST_DRAGON_B = arrayOf(
        "............................",
        "..................OOO.......",
        ".........OO.....OOCCCO......",
        "........OGGO..OOCCaCCCO.....",
        ".......OGaGO.OCcCCaaCCCO....",
        "....OOOGGGGO.OCcCAAAaCCO....",
        "...ORLLRRRRGOOCcCAAaaACCO...",
        "..ORREWRRRRROOCCcCAAAACCO...",
        ".ORRRRROORRRROOCCcCCCCCO....",
        "ORMMWWMRRRRRRROOOCCCCOO.....",
        ".OOMOWORrRRRRRRO.OOOO...OO..",
        "...OOOOORrRGGGRRO......OaaO.",
        ".......ORrRGaaGRRO....OAAaO.",
        "......ORrRGGGRRRRRRO..OAAO..",
        "......ORrRGGGRRRRRrROOAAO...",
        ".....ORrRGGGRRRRRRRRrRAO....",
        ".....ORrRGGGRRRRRRRRRrRO....",
        ".....ORrrRGRRRRRRRRRRrO.....",
        "......ORrrRRRRRRRRRRrrO.....",
        "......OrrRROOOOOOORrrRO.....",
        ".....OrrRRO......OrrRRO.....",
        ".....OrrRO........OrrRO.....",
        "....OrrRO..........OrrRO....",
        "....OMMRO..........ORMMO....",
        "...OWWMOO..........OOMWWO...",
        "...OOOOO............OOOOO...",
        "............................",
        "............................"
    )

    // 6. WHALE (Deep Sea Demonic Whale King — streamlined leviathan facing left!)
    private val BEAST_WHALE_A = arrayOf(
        "............................",
        "............................",
        ".............OO....OO.......",
        "............OGaO..OGaO......",
        "..........OOGGGGOOGGGO......",
        ".......OOORLLLLLLLLRRROO....",
        ".....OORLLLLWWWWLLLLRRRRO...",
        "....ORLLRRRRAAAAaaaaRRRrrO..",
        "...ORRRREWRRRAAaWWaAARRRrO..",
        "..ORRRRRROORRRAAAAAAARRRrRO.",
        ".ORRRRRRRRRRRGGGGGGGGRRRrRO.",
        "ORMWWMWWMWWMRRGGaaGGRRRrRO..",
        "OOMOOOOOOOMORRRGGGGRRRrRO...",
        ".OORRRRRRRRRRRRRRRRRRrRO.OO.",
        "..OORrRRRRRRRRRRRRRRrRO.OaaO",
        "....OOrRRCCCCCCCCRRrRO.OAaAO",
        ".....OOrrRCCCCCCrrrROOOAAaO.",
        ".......OOrrrrrrrrrROOAAAaO..",
        "........OAAOOOOOOAAOOAAaO...",
        ".......OAAaO....OaAAOOAO....",
        "......OaaAO......OAaaOO.....",
        "....OOAAaO...OO...OaAAOO....",
        "..OOaWWaO..OaaWO..OaWWaOO...",
        ".OaaAAAAaOOaWWAAaOOAAAAaaO..",
        ".OAAaaaaAAAAaaAAAAaaaaAAAO..",
        "..OOOOOOOOOOOOOOOOOOOOOOO...",
        "............................",
        "............................"
    )

    private val BEAST_WHALE_B = arrayOf(
        "............................",
        ".............OO....OO.......",
        "............OGaO..OGaO......",
        "..........OOGGGGOOGGGO......",
        ".......OOORLLLLLLLLRRROO....",
        ".....OORLLLLWWWWLLLLRRRRO...",
        "....ORLLRRRRAAAAaaaaRRRrrO..",
        "...ORRRREWRRRAAaWWaAARRRrO..",
        "..ORRRRRROORRRAAAAAAARRRrRO.",
        ".ORRRRRRRRRRRGGGGGGGGRRRrRO.",
        "ORMWWMWWMWWMRRGGaaGGRRRrRO..",
        "OOMOOOOOOOMORRRGGGGRRRrRO.OO",
        ".OORRRRRRRRRRRRRRRRRRrRO.Oaa",
        "..OORrRRRRRRRRRRRRRRrRO.OAaA",
        "....OOrRRCCCCCCCCRRrRO.OAAaO",
        ".....OOrrRCCCCCCrrrROOOAAaO.",
        ".......OOrrrrrrrrrROOAAAaO..",
        "........OAAOOOOOOAAO.OOAO...",
        ".......OAAaO....OaAAO..O....",
        "......OaaAO......OAaaO......",
        "...OOOAAaO...OO...OaAAOOO...",
        "..OaWWaaO..OaaWO..OaaWWaO...",
        ".OaaAAAAaOOaWWAAaOOAAAAaaO..",
        ".OAAaaaaAAAAaaAAAAaaaaAAAO..",
        "..OOOOOOOOOOOOOOOOOOOOOOO...",
        "............................",
        "............................",
        "............................"
    )

    // 7. SCORPION (Ice Jade Scorpion — giant front pincers + segmented arched venom tail!)
    private val BEAST_SCORPION_A = arrayOf(
        "............................",
        "............................",
        ".............OOOO...........",
        "...........OOaWWaO..........",
        "..........OaAAaAAO..........",
        "..........OAAO.OAAO.........",
        "...........OO...OAAO........",
        ".................OAAO.......",
        "...OOO............OAAO......",
        "..OaaAO...........OAAO......",
        ".OAaWAAO.........OAAaO......",
        "OAAaAAAO........OAAaAO......",
        "OAAOOAAO..OOOO.OAAaAO.......",
        ".OO..OAAOORLLROOAAaO........",
        "......OAORREWRROAAO.........",
        ".....OAAORRRRROAAO..........",
        "....OAaAORRRRRRRO...........",
        "....OAAORrRAAaRRrO..........",
        ".....OO.ORrRAAaRRrO.........",
        "........OrrRRRRRrrO.........",
        ".......OAOrrRRRrrOAO........",
        "......OAO.OrrrrrO.OAO.......",
        ".....OAO..OAO.OAO..OAO......",
        "....OAO..OAO...OAO..OAO.....",
        "....OMO..OMO...OMO..OMO.....",
        "....OO...OO.....OO...OO.....",
        "............................",
        "............................"
    )

    private val BEAST_SCORPION_B = arrayOf(
        "............................",
        "............OOOO............",
        "..........OOaWWaO...........",
        ".........OaAAaAAO...........",
        ".........OAAO.OAAO..........",
        "..........OO...OAAO.........",
        "................OAAO........",
        "..OOO............OAAO.......",
        ".OaaAO...........OAAO.......",
        "OAaWAAO.........OAAaO.......",
        "OAAaAAAO.......OAAaAO.......",
        "OAAOOAAO..OOOO.OAAaO........",
        ".OO..OAAOORLLROOAAO.........",
        "......OAORREWRROAAO.........",
        ".....OAAORRRRROAAO..........",
        "....OAaAORRRRRRRO...........",
        "....OAAORrRAAaRRrO..........",
        ".....OO.ORrRAAaRRrO.........",
        "........OrrRRRRRrrO.........",
        ".......OAOrrRRRrrOAO........",
        "......OAO.OrrrrrO.OAO.......",
        ".....OAO..OAO.OAO..OAO......",
        "....OAO..OAO...OAO..OAO.....",
        "....OAO..OAO...OAO..OAO.....",
        "....OMO..OMO...OMO..OMO.....",
        "....OO...OO.....OO...OO.....",
        "............................",
        "............................"
    )

    // 8. GOLEM KNIGHT (Armored Rune Sword Warden — wielding glowing greatsword facing left!)
    private val BEAST_GOLEM_A = arrayOf(
        "............................",
        "....OO......................",
        "...OWMO.......OOOOOO........",
        "...OAMO.....OOGGGGGGOO......",
        "...OAMO....OGRRLLLLRRGO.....",
        "...OAMO...ORrRROaaORRrRO....",
        "...OAMO...ORrREEOOEERRrO....",
        "...OAMO...OrrRRGGGGGRrrO....",
        "...OAMO..OOGGGGAAAAAGGGOO...",
        "..OGGGGOOGRRRGGaWWaGGRRRGO..",
        "...OGGOOGRLLRRGGGGGGGRRLLGO.",
        "...OAMOORrRRROOOaaOOORRRrRO.",
        "...OAMOORrRRRO.OGGO.ORRRrRO.",
        "....OO.OrrRRO..OGGO..ORrrRO.",
        ".......OrrRO..OGRRGO..ORrrO.",
        ".......OMMO...OGRRGO...OMMO.",
        "........OO...OrrRRrrO...OO..",
        ".............OrrRRrrO.......",
        "............OrrROORrrO......",
        "............OrrO..OrrO......",
        "...........OrrRO..ORrrO.....",
        "...........OrrO....OrrO.....",
        "...........OGGO....OGGO.....",
        "..........OGGGO....OGGGO....",
        ".........OMMWGO....OGWMMO...",
        ".........OOOOOO....OOOOOO...",
        "............................",
        "............................"
    )

    private val BEAST_GOLEM_B = arrayOf(
        "............................",
        "............................",
        "...OO.........OOOOOO........",
        "..OWMO......OOGGGGGGOO......",
        "..OAMO.....OGRRLLLLRRGO.....",
        "..OAMO....ORrRROaaORRrRO....",
        "..OAMO....ORrREEOOEERRrO....",
        "..OAMO....OrrRRGGGGGRrrO....",
        "..OAMO...OOGGGGAAAAAGGGOO...",
        ".OGGGGO.OGRRRGGaWWaGGRRRGO..",
        "..OGGO.OGRLLRRGGGGGGGRRLLGO.",
        "..OAMO.ORrRRROOOaaOOORRRrRO.",
        "..OAMO.ORrRRRO.OGGO.ORRRrRO.",
        "...OO..OrrRRO..OGGO..ORrrRO.",
        ".......OrrRO..OGRRGO..ORrrO.",
        ".......OMMO...OGRRGO...OMMO.",
        "........OO...OrrRRrrO...OO..",
        ".............OrrRRrrO.......",
        "............OrrROORrrO......",
        "............OrrO..OrrO......",
        "...........OrrRO..ORrrO.....",
        "...........OrrO....OrrO.....",
        "...........OGGO....OGGO.....",
        "..........OGGGO....OGGGO....",
        ".........OMMWGO....OGWMMO...",
        ".........OOOOOO....OOOOOO...",
        "............................",
        "............................"
    )

    // 9. EMPRESS / ANGEL (Snow Empress / Holy Seraph — flowing gown, luminous wings & staff!)
    private val BEAST_EMPRESS_A = arrayOf(
        "............................",
        "...........O.GG.O...........",
        "..........OAGaaGAO..........",
        ".........OAAWWWWAAO.........",
        "........OOHHhhHHHHOO........",
        ".......OHhHSSFFSSHHHO.......",
        "...OO..OHSSWESSWESSHO..OO...",
        "..OaaO..OOSSFFFFSSOO..OaaO..",
        ".OAaaAO..OOGGaaGGOO..OAaaAO.",
        "OAAaAAAO.OGRRaaRRGO.OAAAaAAO",
        "OAAaAAAOORrRGaaGRrROOAAAaAAO",
        ".OAAaAAOORrrGaaGrrROOAAaAAO.",
        "..OAAAO..ORrRaaRrRO..OAAAO..",
        "...OAO..OOrRRaaRRrOO..OAO...",
        "....O...OOrRRRRRRrOO...O....",
        ".......OOrRRRaaRRRrOO.......",
        "......OOrRRRRaaRRRRrOO......",
        "......OrrRRRGGGGGRRRrrO.....",
        ".....OrrRRRRGaaGRRRRrrO.....",
        ".....OrrRRRRRRRRRRRRrrO.....",
        "....OrrRRRRLLaaLLRRRRrrO....",
        "....OrrRRRRRRRRRRRRRRrrO....",
        "....OrrrRRRRRaaRRRRRrrrO....",
        ".....OrrrRRRRRRRRRRrrrO.....",
        "......OOGGGAAaaAAGGGOO......",
        ".......OOOOOOOOOOOOOO.......",
        "............................",
        "............................"
    )

    private val BEAST_EMPRESS_B = arrayOf(
        "............................",
        "...........O.GG.O...........",
        "..........OAGaaGAO..........",
        ".........OAAWWWWAAO.........",
        "........OOHHhhHHHHOO........",
        "..OO...OHhHSSFFSSHHHO...OO..",
        ".OaaO..OHSSWESSWESSHO..OaaO.",
        "OAaaAO..OOSSFFFFSSOO..OAaaAO",
        "OAAaAAAO.OOGGaaGGOO.OAAAaAAO",
        "OAAaAAAO.OGRRaaRRGO.OAAAaAAO",
        ".OAAaAAOORrRGaaGRrROOAAaAAO.",
        "..OAAAO.ORrrGaaGrrRO.OAAAO..",
        "...OAO...ORrRaaRrRO...OAO...",
        "....O...OOrRRaaRRrOO...O....",
        "........OOrRRRRRRrOO........",
        ".......OOrRRRaaRRRrOO.......",
        "......OOrRRRRaaRRRRrOO......",
        "......OrrRRRGGGGGRRRrrO.....",
        ".....OrrRRRRGaaGRRRRrrO.....",
        ".....OrrRRRRRRRRRRRRrrO.....",
        "....OrrRRRRLLaaLLRRRRrrO....",
        "....OrrRRRRRRRRRRRRRRrrO....",
        "....OrrrRRRRRaaRRRRRrrrO....",
        ".....OrrrRRRRRRRRRRrrrO.....",
        "......OOGGGAAaaAAGGGOO......",
        ".......OOOOOOOOOOOOOO.......",
        "............................",
        "............................"
    )

    // 10. SPIRIT PLANT (Demon-Faced Vine / Ancient Spirit Lotus — open maw petals + coiled roots!)
    private val BEAST_PLANT_A = arrayOf(
        "............................",
        "............................",
        "..........OO....OO..........",
        "........OOaAO..OAaOO........",
        ".......OaaAAOOOOAAaaO.......",
        "......OAAaAARRRRAAaAAO......",
        ".....OAAaRRRLLLLRRRaAAO.....",
        "....OAAaRREEOOOOEERRaAAO....",
        "....OAAaRRROWWWWORRRaAAO....",
        ".....OAAaRROWOOOWORRaAAO....",
        "......OAAaRRROOORRRaAAO.....",
        ".......OOAAaRRRRaAAOO.......",
        "....OO...OOORaaROOO...OO....",
        "...OaaO....ORaaRO....OaaO...",
        "..OAaAAO...ORaaRO...OAAaAO..",
        "..OAAO.OO..ORRRRO..OO.OAAO..",
        "...OO...OO.ORrrRO.OO...OO...",
        "..........OORrrROO..........",
        ".........OrrRRRRrrO.........",
        "........OrrRRaaRRrrO........",
        ".......OrrRRROORRRrrO.......",
        "......OrrRRO....ORrrRO......",
        ".....OrrRRO..OO..ORrrRO.....",
        "....OrrRRO..OaaO..ORrrRO....",
        "....OAAAO...OAAO...OAAAO....",
        "....OOOO.....OO.....OOOO....",
        "............................",
        "............................"
    )

    private val BEAST_PLANT_B = arrayOf(
        "............................",
        "..........OO....OO..........",
        "........OOaAO..OAaOO........",
        ".......OaaAAOOOOAAaaO.......",
        "......OAAaAARRRRAAaAAO......",
        ".....OAAaRRRLLLLRRRaAAO.....",
        "....OAAaRREEOOOOEERRaAAO....",
        "....OAAaRRROWWWWORRRaAAO....",
        ".....OAAaRROWOOOWORRaAAO....",
        "......OAAaRRROOORRRaAAO.....",
        "...OO..OOAAaRRRRaAAOO..OO...",
        "..OaaO...OOORaaROOO...OaaO..",
        ".OAaAAO....ORaaRO....OAAaAO.",
        ".OAAO..OO..ORaaRO..OO..OAAO.",
        "..OO....OO.ORRRRO.OO....OO..",
        "..........OORrrROO..........",
        ".........OOrRrrRrOO.........",
        ".........OrrRRRRrrO.........",
        "........OrrRRaaRRrrO........",
        ".......OrrRRROORRRrrO.......",
        "......OrrRRO....ORrrRO......",
        ".....OrrRRO..OO..ORrrRO.....",
        "....OrrRRO..OaaO..ORrrRO....",
        "....OrrRO...OAAO...ORrrO....",
        "....OAAAO...OAAO...OAAAO....",
        "....OOOO.....OO.....OOOO....",
        "............................",
        "............................"
    )

    fun allHeroAndEnemyMatrices(): Map<String, Array<String>> = mapOf(
        "hero_0" to HERO_FRAME_0,
        "hero_1" to HERO_FRAME_1,
        "hero_2" to HERO_FRAME_2,
        "hero_3" to HERO_FRAME_3,
        "spider_a" to BEAST_SPIDER_A,
        "spider_b" to BEAST_SPIDER_B,
        "bear_a" to BEAST_BEAR_A,
        "bear_b" to BEAST_BEAR_B,
        "dragon_a" to BEAST_DRAGON_A,
        "dragon_b" to BEAST_DRAGON_B,
        "empress_a" to BEAST_EMPRESS_A,
        "empress_b" to BEAST_EMPRESS_B,
        "wolf_a" to BEAST_WOLF_A,
        "wolf_b" to BEAST_WOLF_B,
        "serpent_a" to BEAST_SERPENT_A,
        "serpent_b" to BEAST_SERPENT_B,
        "whale_a" to BEAST_WHALE_A,
        "whale_b" to BEAST_WHALE_B,
        "golem_a" to BEAST_GOLEM_A,
        "golem_b" to BEAST_GOLEM_B,
        "scorpion_a" to BEAST_SCORPION_A,
        "scorpion_b" to BEAST_SCORPION_B,
        "plant_a" to BEAST_PLANT_A,
        "plant_b" to BEAST_PLANT_B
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
        alpha: Float = 1f,
        divineArmor: DivineArmor? = null
    ) {
        val accent = when {
            divineArmor != null -> Color(divineArmor.primaryHex)
            isEvolved -> Color(0xFFFFD859)
            else -> element.color
        }
        val glow = when {
            divineArmor != null -> Color(divineArmor.accentHex)
            isEvolved -> Color(0xFFFFF8CC)
            else -> element.glowColor
        }
        val unit = pixelSize * 0.80f

        // Back-layer Divine Armor wings / halo / sacred cloak behind hero
        if (divineArmor != null && !hitFlashWhite) {
            with(PixelDivineArmorRenderer) {
                drawDivineArmorBackLayer(
                    armor = divineArmor,
                    center = center,
                    unit = unit,
                    animPhase = animPhase,
                    alpha = alpha
                )
            }
        }

        // Soft rim aura behind hero
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.24f * alpha), Color.Transparent),
                center = center,
                radius = unit * 17f
            ),
            radius = unit * 17f,
            center = center,
            blendMode = BlendMode.Plus
        )

        val heroMatrix = when (frameIndex.coerceIn(0, 3)) {
            1 -> HERO_FRAME_1
            2 -> HERO_FRAME_2
            3 -> HERO_FRAME_3
            else -> HERO_FRAME_0
        }

        val cloakMid = when {
            divineArmor != null -> Color(divineArmor.primaryHex).copy(alpha = 0.88f)
            isEvolved -> Color(0xFF7A2842)
            else -> Color(0xFF3E245E)
        }
        val cloakDark = when {
            divineArmor != null -> Color(divineArmor.primaryHex).copy(alpha = 0.45f)
            isEvolved -> Color(0xFF471225)
            else -> Color(0xFF211238)
        }

        drawMatrix(
            matrix = heroMatrix,
            center = center,
            pixelSize = unit,
            robeMid = Color(0xFF262A4C),
            robeDark = Color(0xFF14172E),
            robeLight = Color(0xFF4D588C),
            cloakMid = cloakMid,
            cloakDark = cloakDark,
            accent = accent,
            accentGlow = glow,
            eyeColor = Color(0xFF38C4FF),
            hitFlashWhite = hitFlashWhite,
            flipX = false,
            globalAlpha = alpha
        )

        // Front-layer Divine Armor crown, pauldrons & breastplate OR evolved diadem crown
        if (divineArmor != null && !hitFlashWhite) {
            with(PixelDivineArmorRenderer) {
                drawDivineArmorFrontLayer(
                    armor = divineArmor,
                    center = center,
                    unit = unit,
                    animPhase = animPhase,
                    alpha = alpha
                )
            }
        } else if (isEvolved && !hitFlashWhite) {
            val crownY = center.y - 15.2f * unit
            val cpx = unit * 1.05f
            listOf(-3, -1, 1, 3).forEachIndexed { idx, dx ->
                val h = if (idx == 1 || idx == 2) 2.0f else 1.3f
                drawRect(
                    color = Color(0xFFFFD859).copy(alpha = 0.94f * alpha),
                    topLeft = Offset(center.x + dx * cpx - cpx * 0.5f, crownY - cpx * h),
                    size = Size(cpx, cpx * h)
                )
            }
            drawRect(
                color = Color(0xFFFFF8CC).copy(alpha = 0.85f * alpha),
                topLeft = Offset(center.x - 3.8f * cpx, crownY),
                size = Size(7.6f * cpx, cpx * 0.75f)
            )
        }

        if (hasShield) {
            drawShieldOverlay(center = center, radius = unit * 17.5f, animPhase = animPhase, color = Color(0xFF66E8FF), alpha = alpha)
        }
    }

    fun DrawScope.drawMartialSoulPhantom(
        center: Offset,
        pixelSize: Float,
        spriteKey: String,
        element: ElementType,
        alpha: Float = 0.92f,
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
                size = pixelSize * 16.5f,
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
        val isHuman = PixelHumanSprites.isHumanKey(spriteKey)
        val unit = if (isHuman) pixelSize * 0.96f else pixelSize * 0.88f

        if (isEnraged) {
            val pulse = 0.85f + 0.15f * sin(animPhase * 4f * PI.toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66FF2A4D), Color(0x28FF5722), Color.Transparent),
                    center = center,
                    radius = unit * 16.5f * pulse
                ),
                radius = unit * 16.5f * pulse,
                center = center,
                blendMode = BlendMode.Plus
            )
        }

        val matSizeRows: Int
        val matSizeCols: Int
        if (isHuman) {
            with(PixelHumanSprites) {
                drawHumanEnemySprite(
                    spriteKey = spriteKey,
                    center = center,
                    pixelSize = unit,
                    frameIndex = frameIndex,
                    hitFlashWhite = hitFlashWhite
                )
            }
            matSizeRows = 32
            matSizeCols = 32
        } else {
            val mat = when (spriteKey) {
                "spider" -> if (alt) BEAST_SPIDER_B else BEAST_SPIDER_A
                "bear" -> if (alt) BEAST_BEAR_B else BEAST_BEAR_A
                "dragon" -> if (alt) BEAST_DRAGON_B else BEAST_DRAGON_A
                "empress", "angel" -> if (alt) BEAST_EMPRESS_B else BEAST_EMPRESS_A
                "whale" -> if (alt) BEAST_WHALE_B else BEAST_WHALE_A
                "golem" -> if (alt) BEAST_GOLEM_B else BEAST_GOLEM_A
                "scorpion" -> if (alt) BEAST_SCORPION_B else BEAST_SCORPION_A
                "plant" -> if (alt) BEAST_PLANT_B else BEAST_PLANT_A
                "snake" -> if (alt) BEAST_SERPENT_B else BEAST_SERPENT_A
                else -> if (alt) BEAST_WOLF_B else BEAST_WOLF_A
            }

            // Rich, high-contrast beast body shading tinted by element
            val midTone = Color(
                red = (element.color.red * 0.48f + 0.14f).coerceIn(0f, 1f),
                green = (element.color.green * 0.45f + 0.12f).coerceIn(0f, 1f),
                blue = (element.color.blue * 0.48f + 0.19f).coerceIn(0f, 1f)
            )
            val darkTone = Color(
                red = (midTone.red * 0.48f).coerceIn(0f, 1f),
                green = (midTone.green * 0.48f).coerceIn(0f, 1f),
                blue = (midTone.blue * 0.56f).coerceIn(0f, 1f)
            )
            val lightTone = Color(
                red = (midTone.red * 1.42f + 0.12f).coerceIn(0f, 1f),
                green = (midTone.green * 1.42f + 0.12f).coerceIn(0f, 1f),
                blue = (midTone.blue * 1.42f + 0.12f).coerceIn(0f, 1f)
            )

            drawMatrix(
                matrix = mat,
                center = center,
                pixelSize = unit,
                robeMid = midTone,
                robeDark = darkTone,
                robeLight = lightTone,
                cloakMid = element.color.copy(alpha = 0.82f),
                cloakDark = darkTone,
                accent = element.color,
                accentGlow = element.glowColor,
                eyeColor = Color(0xFFFF3855),
                hitFlashWhite = hitFlashWhite,
                flipX = false
            )
            matSizeRows = mat.size
            matSizeCols = mat[0].length
        }

        val boxW = matSizeCols * unit * 0.86f
        val boxH = matSizeRows * unit * 0.86f
        val topLeft = Offset(center.x - boxW / 2f, center.y - boxH / 2f)

        if (hasShield) {
            drawShieldOverlay(center = center, radius = unit * 14.5f, animPhase = animPhase, color = Color(0xFFF29D38), alpha = 0.9f)
        }

        if (isRooted) {
            val vineColor = Color(0xFF47D967)
            val vineLight = Color(0xFFB3FFC2)
            for (v in 0 until 4) {
                val vy = center.y + boxH * 0.12f + v * unit * 1.5f
                val vx = center.x - boxW * 0.42f + (if (v % 2 == 0) 0f else unit * 0.8f)
                drawRect(vineColor, topLeft = Offset(vx, vy), size = Size(boxW * 0.80f, unit * 0.9f))
                drawRect(vineLight, topLeft = Offset(vx + unit * 2f, vy - unit * 0.3f), size = Size(unit * 1.3f, unit * 0.6f))
            }
        }

        if (isFrozen) {
            drawRect(color = Color(0x554DD9FF), topLeft = topLeft, size = Size(boxW, boxH))
            drawRect(color = Color(0xCCDCFAFF), topLeft = topLeft, size = Size(boxW, unit * 1.4f))
            drawRect(color = Color(0x998BEFFF), topLeft = Offset(topLeft.x, topLeft.y + boxH * 0.45f), size = Size(boxW, unit * 0.9f))
        }

        if (isBurning) {
            val fPhase = animPhase * 3f
            for (i in 0 until 5) {
                val fx = center.x + sin(fPhase + i * 1.3f) * boxW * 0.38f
                val fy = topLeft.y + boxH * (0.25f + (1f - ((fPhase + i * 0.22f) % 1f)) * 0.65f)
                drawRect(
                    color = if (i % 2 == 0) Color(0xFFFF6E40) else Color(0xFFFFD54F),
                    topLeft = Offset(fx, fy),
                    size = Size(unit * 1.2f, unit * 1.5f)
                )
            }
        }

        if (isPoisoned) {
            val pPhase = animPhase * 2.4f
            for (i in 0 until 4) {
                val px = center.x + cos(pPhase + i * 1.7f) * boxW * 0.34f
                val py = topLeft.y + boxH * (0.20f + (1f - ((pPhase + i * 0.28f) % 1f)) * 0.70f)
                drawRect(
                    color = if (i % 2 == 0) Color(0xFFC066FF) else Color(0xFF7BFFA8),
                    topLeft = Offset(px, py),
                    size = Size(unit * 1.3f, unit * 1.3f)
                )
            }
        }

        if (isStunned) {
            for (s in 0 until 3) {
                val angle = animPhase * 2f * PI.toFloat() + s * (2f * PI.toFloat() / 3f)
                val sx = center.x + cos(angle) * boxW * 0.36f
                val sy = topLeft.y - unit * 1.4f + sin(angle) * unit * 1.2f
                drawRect(
                    color = Color(0xFFFFE57F),
                    topLeft = Offset(sx - unit * 0.75f, sy - unit * 0.75f),
                    size = Size(unit * 1.5f, unit * 1.5f)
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
        scratchShieldPath.reset()
        for (i in 0 until 6) {
            val a = (PI / 3.0 * i + animPhase * 0.4).toFloat()
            val px = center.x + cos(a) * r
            val py = center.y + sin(a) * r
            if (i == 0) scratchShieldPath.moveTo(px, py) else scratchShieldPath.lineTo(px, py)
        }
        scratchShieldPath.close()
        drawPath(scratchShieldPath, color = color.copy(alpha = 0.14f * alpha))
        drawPath(scratchShieldPath, color = color.copy(alpha = 0.72f * alpha), style = Stroke(width = 1.6f))
    }

    private fun DrawScope.drawMatrix(
        matrix: Array<String>,
        center: Offset,
        pixelSize: Float,
        robeMid: Color,
        robeDark: Color,
        robeLight: Color,
        cloakMid: Color,
        cloakDark: Color,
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
                        'O' -> Color(0xFF070712).copy(alpha = globalAlpha)
                        'H' -> Color(0xFF181D36).copy(alpha = globalAlpha)
                        'h' -> Color(0xFF4E6099).copy(alpha = globalAlpha)
                        'S' -> Color(0xFFF5CCA8).copy(alpha = globalAlpha)
                        's' -> Color(0xFFC89270).copy(alpha = globalAlpha)
                        'F' -> Color(0xFFFFE6CE).copy(alpha = globalAlpha)
                        'R' -> robeMid.copy(alpha = globalAlpha)
                        'r' -> robeDark.copy(alpha = globalAlpha)
                        'L' -> robeLight.copy(alpha = globalAlpha)
                        'C' -> cloakMid.copy(alpha = globalAlpha)
                        'c' -> cloakDark.copy(alpha = globalAlpha)
                        'M' -> Color(0xFFCBD8EE).copy(alpha = globalAlpha)
                        'm' -> Color(0xFF6E80A8).copy(alpha = globalAlpha)
                        'G' -> Color(0xFFF5C84C).copy(alpha = globalAlpha)
                        'g' -> Color(0xFF9E6B18).copy(alpha = globalAlpha)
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
                    size = Size(pixelSize + 0.45f, pixelSize + 0.45f)
                )
            }
        }
    }
}
