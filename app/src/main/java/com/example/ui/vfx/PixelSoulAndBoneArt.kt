package com.example.ui.vfx

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameData
import com.example.model.*
import com.example.ui.components.formatYears
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft dedicated pixel art registry & showcase composables for:
 * 1) All 10 Canon Douluo Martial Souls (24x24) + Evolved Gold Halo / Crown states.
 * 2) All 6 Spirit Bone Slots (20x20) + 2 External Spirit Bones (22x22).
 * 3) Interactive anatomical Spirit Bone Showcase linking the 6 body slots + external spine.
 */
object PixelSoulAndBoneArt {

    // =========================================================================
    // 10 MARSHAL SOULS — 24 x 24 Pixel Matrices
    // 24 cols guide:
    //  012345678901234567890123
    // =========================================================================

    private val SOUL_CLEAR_SKY_HAMMER = arrayOf(
        "........................",
        "......OOOOOOOOOOOO......",
        "....OODssssssssssDOO....",
        "..OODDsSSSSSSSSSSsDDOO..",
        ".ODDsSSWWGGGGGGWWSSsDDO.",
        "ODDsSSWGAAaaaaAAGWSSsDDO",
        "ODssSSWGAaWWWWaAGWSSssDO",
        "ODssSSWGAAaaaaAAGWSSssDO",
        "ODDsSSWGGAAAAAAAGWSSsDDO",
        ".ODDsSSssGGGGGGssSSsDDO.",
        "..OODDsddddddddddSDDOO..",
        "....OODDDGGGGGGDDDOO....",
        ".......OOOGGGGOOO.......",
        "..........OGGO..........",
        ".........OsSSsO.........",
        "..........OGGO..........",
        ".........OsSSsO.........",
        "..........OGGO..........",
        ".........OsSSsO.........",
        "..........OGGO..........",
        ".........OGWWGO.........",
        "........OOGGGGGO........",
        ".........OOOOOO.........",
        "........................"
    ).map { it.replace('d', 'D') }.toTypedArray()

    private val SOUL_BLUE_SILVER_GRASS = arrayOf(
        "..........OOOO..........",
        ".........OOWWOO.........",
        "....OO..OOaWWaOO..OO....",
        "...OaaOOOaAAAAaOOOaaO...",
        "..OAaWO.OAAaaAAO.OWaAO..",
        "..OAAO.OAAaGGaAAO.OAAO..",
        ".OOAAOOAAaGWWGaAAOOAAOO.",
        "OaaAAOOAAAaaaaAAAOAAaaAO",
        "OAAaWO.OAAAAAAAAO.OWaAAO",
        ".OAAAO..OAAaaAAO..OAAAO.",
        ".ODAAAO.OADaaDAO.OAAADO.",
        "..ODAAOOODAAAADOOOADDO..",
        "...ODDDOOODDDDOOODDDDO..",
        "....OOODDDDDDDDDDOOOO...",
        ".....OOGGDDDDDDGGOO.....",
        "....OaaOOOGGGGOOOaaO....",
        "...OAAO...OGGO...OAAO...",
        "....OO...OAGGGGO..OO....",
        "........OAAaaAAO........",
        "........OODDDDOO........",
        ".......OOGGDDGGOO.......",
        "......OaaO.OO.OaaO......",
        ".......OO......OO.......",
        "........................"
    )

    private val SOUL_TITAN_APE = arrayOf(
        ".......OOOOOOOOOO.......",
        ".....OODDDDDDDDDDOO.....",
        "....ODDDDDSSSSDDDDDO....",
        "...ODDDSSWWWWWWSSDDDO...",
        "..ODDGGSWWWAAWWWSGGDDO..",
        "..ODDGgSOOAWWAOOSgGDDO..",
        "..ODDDSSOOaWWaOOSSDDDO..",
        ".OODDDSSSSWWWWSSSSDDDOO.",
        ".ODDDSSSSSSSSSSSSSSDDDO.",
        "OODDDSSDDDOOOOODDDSSDDDO",
        "ODDGGSSDDGGGGGGDDSSGGDDO",
        "ODDDDDDDDDGGGGDDDDDDDDDO",
        "ODDsDDDDGGGGGGGGDDDDsDDO",
        ".OOsDDDDAAAAAAAAADDDsOO.",
        ".OODDDDDAAaWWaAAADDDDOO.",
        "OOGGDDDDAAAAAAAAADDDDGGO",
        "OGWWGDDDDDDDDDDDDDDGWWGO",
        "OGGGGOOOODDDDDDOOOOGGGGO",
        ".OOOO...ODDDDDDO...OOOO.",
        "........ODDGGDDO........",
        ".......OODDAADDOO.......",
        "......ODDDDOODDDDO......",
        "......OOOOO..OOOOO......",
        "........................"
    )

    private val SOUL_EVIL_PHOENIX = arrayOf(
        "........................",
        "..OO......OOOO......OO..",
        ".OaaOO...OGWWGO...OOaaO.",
        "OaaWAAO..OGaaGO..OAAWaaO",
        "OAAaAAAO.OGGGGO.OAAAaAAO",
        "ODDAAAaAOOGaaGOOAaAAADDO",
        ".ODDAAAaOOAWWAOOaAAADDO.",
        "..ODDDAAOOaEEaOOAADDDO..",
        "..OOODDDAAWWWWAAADDDOOO.",
        ".OaaODDDAAaaaaAAADDDaaO.",
        "OaaWO.ODDDDaaDDDDD.OWaaO",
        "OAAO..OODDDDDDDDOO..OAAO",
        ".OO..OaaODDDDDDOaaO..OO.",
        "....OaaOOOGGGGOOOaaO....",
        "...OAAO..OAGGGGO.OAAO...",
        "...OO...OAAaaAAO..OO....",
        ".......OAAO..OAAO.......",
        "......OaaO.OO.OaaO......",
        ".....OAAO.OaaO.OAAO.....",
        ".....OO..OaaWWaO.OO.....",
        ".........OAAaaAO........",
        "..........OaaO..........",
        "...........OO...........",
        "........................"
    )

    private val SOUL_ICE_SCORPION = arrayOf(
        "..OOO..............OOO..",
        ".OaaWO............OWaaO.",
        "OaaWAAO..........OAAWaaO",
        "OAAaAAOO........OOAAaAAO",
        ".OOAAaAAO..OO..OAAaAAOO.",
        "...OOAAO..OaaO..OAAOO...",
        "....OAAO.OAaaAO.OAAO....",
        "....ODDDOOAaaAODDDDO....",
        ".....OODDDDaaDDDDOO.....",
        "......ODSSWWWWSSDO......",
        ".....ODDSWWAAWWSDDO.....",
        "....OODDDDAAAAADDDDO....",
        "...OaaODDDDaaDDDDaaOO...",
        "..OAAO.ODDDDDDDDO.OAAO..",
        "..OO...OODDDDDDOO...OO..",
        "........OOGGGOO.........",
        ".......OOAAaAAOO........",
        "......OaaWWAAWWaaO......",
        ".......OOAAAAaAAO.......",
        "........OODDDaaO........",
        ".........OOWWaO.........",
        "..........OaaO..........",
        "...........OO...........",
        "........................"
    )

    private val SOUL_BLUE_LIGHTNING_DRAGON = arrayOf(
        "..OO................OO..",
        ".OaaOO....OOOO....OOaaO.",
        ".OAaWOO..OGaaGO..OOWaAO.",
        "..OAAaOOOGAAAAaOOOAAAO..",
        "...OAAaAAGGaaGGAAaAAO...",
        "...ODDDDDAAaaAADDDDDO...",
        "..ODDDDDDAAAAAAADDDDDO..",
        "..ODDSSOOAWWWWAOOSSDDDO.",
        ".OODDSOOOWaGGaWOOOSDDDOO",
        ".OODDSSSSAAAAAAASSSSDDDO",
        "OaaDDSSWWWWWWWWWWWWSDDaa",
        "OAaOOSSDDDOOOODDDSSOOAaO",
        ".OO.ODDDWW.OO.WWDDDO.OO.",
        "....ODDDWAAAAAAWDDDO....",
        ".....ODDAAAAAAAAADDO....",
        "......OODGGaaGGDOO......",
        ".....OaaODDDDDDOaaO.....",
        "....OAAO.ODGGDO.OAAO....",
        "....OO..OaaWWaaO..OO....",
        ".......OAAO..OAAO.......",
        "......OaaO....OaaO......",
        ".......OO......OO.......",
        "........................",
        "........................"
    )

    private val SOUL_SWIFT_SWALLOW = arrayOf(
        "OO....................OO",
        "OaaO................OaaO",
        "OAAaOO............OOaAAO",
        ".OAAaaOO........OOaaAAO.",
        "..OAAAaaOO.OO.OOaaAAAO..",
        "...ODAAAAaOaaOaAAAADO...",
        "....ODDAAAAWWAAAADDO....",
        ".....OODDAAWWAAADDOO....",
        "......OODSSWWSSDOO......",
        ".....OaaOSWAAWSOaaO.....",
        "....OAAaOODaaDOOaAAO....",
        "...OAAO..ODGGDO..OAAO...",
        "..OaaO...OODDOO...OaaO..",
        ".OAAO.....ODDO.....OAAO.",
        ".OO......OAAaaO......OO.",
        "........OAAO.OAAO.......",
        ".......OaaO...OaaO......",
        "......OAAO.....OAAO.....",
        ".....OaaO.......OaaO....",
        "....OAAO.........OAAO...",
        "....OO.............OO...",
        "........................",
        "........................",
        "........................"
    )

    private val SOUL_JADE_PHOSPHOR_SERPENT = arrayOf(
        ".........OOOOOO.........",
        ".......OOGGGGGGOO.......",
        "......OGGaaWWaaGGO......",
        ".....OGaAAAAAAAAaGO.....",
        "....ODDDAAAAAAAAADDO....",
        "....ODDWWOOAAOOWWDDO....",
        "....ODDWWEEAAEEWWDDO....",
        ".....ODDDAAAAAAADDO.....",
        ".....OODDDDaaDDDDOO.....",
        "......OODSSWWSSDOO......",
        ".....OaaO.ODDO.OaaO.....",
        "....OAAO..ODDO..OAAO....",
        "....OO...OAAAaO..OO.....",
        "........OAAaaAAO........",
        ".......OADDDDDDAO.......",
        "......ODDDDDDDDDDO......",
        ".....OODDAAaaAADDOO.....",
        "....OaaODDDDDDDDOaaO....",
        "....OAAaOOGGGGOOaAAO....",
        ".....OAAaAAAAAAaAAO.....",
        "......OOODDDDDDOOO......",
        "........OOGWWGGO........",
        ".........OOOOOO.........",
        "........................"
    )

    private val SOUL_SIX_WINGED_ANGEL = arrayOf(
        ".........OOOOOO.........",
        "........OGGWWGGO........",
        "..OO...OGaaGGaaGO...OO..",
        ".OaaO..OOGWWWWGOO..OaaO.",
        "OaaWWO...OSSSSO...OWWaaO",
        "OAAWWaOOOGGaaGGOOOaWWAAO",
        ".OAAaaAOOGWWWWGOOAaaAAO.",
        "..OOAAAOOGGGGGGOOAAAOO..",
        "OaaOOAAOOGGaaGGOOAAOOaaO",
        "OAAaWAAOOGWWWWGOOAAWaAAO",
        ".OOAAaaOOGGaaGGOOaaAAOO.",
        "...OOAAOODGGGGDOOAAOO...",
        "..OaaAAOOGWWWWGOOAAaaO..",
        ".OAAaWO..OGaaGO..OWaAAO.",
        "..OOAAO..OOGGOO..OAAOO..",
        "....OO....OGGO....OO....",
        "..........OGGO..........",
        ".........OOGGOO.........",
        ".........OAWWAO.........",
        ".........OAaaAO.........",
        "..........OAAO..........",
        "..........OaaO..........",
        "...........OO...........",
        "........................"
    )

    private val SOUL_SPIRIT_EYES = arrayOf(
        "..........OOOO..........",
        "........OOaWWaOO........",
        "......OOAAaWWaAAOO......",
        "....OOAAAaAAAAaAAAOO....",
        "...OAAAaaWWWWWWaaAAAO...",
        "..OAAaWWWWGGGGWWWWaAAO..",
        ".OAAaWWGGGaaaaGGGWWaAAO.",
        ".OAAWWGGaaOOOOaaGGWWAAO.",
        "OAAaWGGaOOWWWWOOaGGWaAAO",
        "OAAWWGGaOWWWWWWOaGGWWAAO",
        "OAAWWGGaOWWaaWWOaGGWWAAO",
        "OAAWWGGaOWWaaWWOaGGWWAAO",
        "OAAWWGGaOWWWWWWOaGGWWAAO",
        "OAAaWGGaOOWWWWOOaGGWaAAO",
        ".OAAWWGGaaOOOOaaGGWWAAO.",
        ".OAAaWWGGGaaaaGGGWWaAAO.",
        "..OAAaWWWWGGGGWWWWaAAO..",
        "...OAAAaaWWWWWWaaAAAO...",
        "....OOAAAaAAAAaAAAOO....",
        "......OOAAaWWaAAOO......",
        "........OOaWWaOO........",
        "..........OOOO..........",
        "........................",
        "........................"
    )

    // =========================================================================
    // 6 BONE SLOTS — 20 x 20 Pixel Matrices
    // 20 cols guide:
    //  01234567890123456789
    // =========================================================================

    private val BONE_HEAD = arrayOf(
        "......OOOOOOOO......",
        "....OOGGGGGGGGOO....",
        "...OGGPPWWaaWWPGO...",
        "..OGPPPPPPaaPPPPGO..",
        "..OPPPPPPGGGGPPPPP..",
        ".OPPPWWPPaWWaPPWWPO.",
        ".OPPPWWPPaAAaPPWWPO.",
        ".OPPppppPPaaPPppppO.",
        "..OOpPPPGGGGGGPPpOO.",
        "..OOGpPPPPPPPPpPGOO.",
        "...OGpPPPOOOOPPPGO..",
        "....OOGPPO..OPPOOO..",
        ".....OOGPO..OPGOO...",
        "......OOGOOOOOGOO...",
        ".......OGGaaGGGO....",
        "........OOGGGOO.....",
        ".........OAAAO......",
        "..........OOO.......",
        "....................",
        "...................."
    )

    private val BONE_TORSO = arrayOf(
        "....OOOO....OOOO....",
        "..OOGGGGOOOOGGGGOO..",
        ".OGPPPPPGGGGPPPPPG0.",
        ".OPPPPWWPPPPWWPPPPO.",
        "OOPPPPpPPaaPPpPPPPOO",
        "OPPPpPPPaWWaPPpPPPPO",
        "OPPPppPPGaaGPPppPPPO",
        ".OOPPPppGGGGppPPPOO.",
        "..OOPPPpPPPPpPPPOO..",
        "..OGGPPPPPPPPPPGGO..",
        "...OPPPpPGGPpPPPO...",
        "...OOGPPpGGpPPGOO...",
        "....OOPPPGGPPPOO....",
        "....OGGPPaaPPGGO....",
        ".....OOPPaaPPOO.....",
        "......OGGGGGGO......",
        "......OOPPPPOO......",
        ".......OOOOOO.......",
        "....................",
        "...................."
    ).map { it.replace('0', 'O') }.toTypedArray()

    private val BONE_LEFT_ARM = arrayOf(
        "......OOOOOOO.......",
        "....OOGGGGGGGGO.....",
        "...OGPPPPWWWWPGO....",
        "..OPPPPPWWaaWWPPO...",
        "..OPPPpPPaaaaPPpO...",
        ".OOGPPppPGGGGPppO...",
        ".OGGPPPPPpGGpPPPO...",
        ".OPPPpPPPPPPPPpPO...",
        "..OOPPppPPPPPppO....",
        "...OOGPPPPPpPPOO....",
        "....OGGPaaPPPPGO....",
        "....OPPPaaPPPPPO....",
        "...OOPPPGGGGPPPOO...",
        "...OPpPPPWWPPPPpO...",
        "..OOGPPPPaaPPPPGO...",
        "..OPPPO.OAAO.OPPO...",
        "..OPPO..OaaO..OPPO..",
        "...OO....OO....OO...",
        "....................",
        "...................."
    )

    private val BONE_RIGHT_ARM = arrayOf(
        ".......OOOOOOO......",
        ".....OOGGGGGGGGO....",
        "....OGPWWWWPPPPGO...",
        "...OPPPWWaaWWPPPPO..",
        "...OpPPaaaaPPpPPPO..",
        "...OppPGGGGPppPGOO..",
        "...OPPPpGGpPPPPPGO..",
        "...OpPPPPPPPPpPPPO..",
        "....OppPPPPPPppOO...",
        "....OOPPpPPPPPGOO...",
        "....OGPPPPaaPPGO....",
        "....OPPPPPaaPPPO....",
        "...OOOPPPGGGGPPPO...",
        "...OpPPPPWWPPPpPO...",
        "...OGPPPPaaPPPPGOO..",
        "...OPPO.OAAO.OPPPO..",
        "..OPPO..OaaO..OPPO..",
        "...OO....OO....OO...",
        "....................",
        "...................."
    )

    private val BONE_LEFT_LEG = arrayOf(
        "......OOOOOOO.......",
        ".....OGGGGGGGO......",
        ".....OPPPPPWWPO.....",
        ".....OPPPWWaaPO.....",
        ".....OPPPppaaPO.....",
        "......OPPPPGGPO.....",
        "......OGPPPPpGO.....",
        ".....OGGPPPpPPGO....",
        ".....OPPPaaPPPPO....",
        ".....OPPPaaPPPPO....",
        "......OPGGGGPPO.....",
        "......OPPPPPpPO.....",
        "......OGPPPPpGO.....",
        ".....OOGPPPPpGOO....",
        "....OGGaaPPPPpGGO...",
        "...OPPPaaPPPPPPPO...",
        "..OOGPPPPPPPPPPGO...",
        "..OOOOOOOOOOOOOOO...",
        "....................",
        "...................."
    )

    private val BONE_RIGHT_LEG = arrayOf(
        ".......OOOOOOO......",
        "......OGGGGGGGO.....",
        ".....OPWWPPPPPO.....",
        ".....OPaaWWPPPO.....",
        ".....OPaappPPPO.....",
        ".....OPGGPPPPO......",
        ".....OGpPPPPGO......",
        "....OGPPpPPPGGGO....",
        "....OPPPPaaPPPPO....",
        "....OPPPPaaPPPPO....",
        ".....OPPGGGGPO......",
        ".....OpPPPPPPPO.....",
        ".....OGpPPPPGO......",
        "....OOGpPPPPGOO.....",
        "...OGGpPPPPaaGGO....",
        "...OPPPPPPPaaPPPO...",
        "...OGPPPPPPPPPPGOO..",
        "...OOOOOOOOOOOOOOO..",
        "....................",
        "...................."
    )

    // =========================================================================
    // 2 EXTERNAL BONES — 22 x 22 Pixel Matrices
    // 22 cols guide:
    //  0123456789012345678901
    // =========================================================================

    private val EXT_EIGHT_SPIDER_LANCES = arrayOf(
        "OO..................OO",
        "OaaO..............OaaO",
        ".OAAO...OO..OO...OAAO.",
        ".OAAaO.OaaOOaaO.OaAAO.",
        "..OAAaOOAAOOAAOOaAAO..",
        "OO.OAAaAOAGGAOAaAAO.OO",
        "OaaOODDAOGWWGODDDOOaaO",
        ".OAAaODDOGaaGODDOaAAO.",
        "..OAAaODDDDDDDDOaAAO..",
        "...OAAaOGWWWWGGOaAO...",
        "....ODDDGGaaGGDDDO....",
        "...OaaODDGGGGDDOaaO...",
        "..OAAaOODDDDDDOOaAAO..",
        ".OAAO..ODDDDDDO..OAAO.",
        "OaaO...OOGWWGGO...OaaO",
        "OO....OAAOGaaOAO....OO",
        ".....OaaO.OGGO.OaaO...",
        "....OAAO..OaaO..OAAO..",
        "...OaaO....OO....OaaO.",
        "...OO..............OO.",
        "......................",
        "......................"
    )

    private val EXT_WINGS_BONE = arrayOf(
        "OO..................OO",
        "OaaO..............OaaO",
        "OAAaO............OaAAO",
        "OAAAaOO........OOaAAAO",
        ".OAAaaWOO....OOWaaAAO.",
        ".ODAAAaWWOOOOOWWaAAADO",
        "..ODDAAaaWWWWaaAADDD0.",
        "..OODDDAAaaGGaaAADDOO.",
        "...OOODDGGGGGGGGDDDOO.",
        "..OaaODDGGWWWWGGDDaaO.",
        ".OAAaOODDDGaaGDDDOaAAO",
        ".OAAO..ODDDDDDDDO..OAO",
        "OaaO....OOGGGGOO....Oa",
        "OO.....OaaOaaOaaO....O",
        "......OAAO.OO.OAAO....",
        ".....OaaO......OaaO...",
        "....OAAO........OAAO..",
        "....OO............OO..",
        "......................",
        "......................",
        "......................",
        "......................"
    ).map { it.replace('0', 'O') }.toTypedArray()

    fun soulMatrix(soulId: String): Array<String> = when (soulId) {
        "clear_sky_hammer" -> SOUL_CLEAR_SKY_HAMMER
        "blue_silver_grass" -> SOUL_BLUE_SILVER_GRASS
        "titan_ape" -> SOUL_TITAN_APE
        "evil_phoenix" -> SOUL_EVIL_PHOENIX
        "ice_scorpion" -> SOUL_ICE_SCORPION
        "blue_lightning_dragon" -> SOUL_BLUE_LIGHTNING_DRAGON
        "swift_swallow" -> SOUL_SWIFT_SWALLOW
        "jade_phosphor_serpent" -> SOUL_JADE_PHOSPHOR_SERPENT
        "six_winged_angel" -> SOUL_SIX_WINGED_ANGEL
        "spirit_eyes" -> SOUL_SPIRIT_EYES
        else -> SOUL_BLUE_SILVER_GRASS
    }

    fun boneMatrix(slot: BoneSlot): Array<String> = when (slot) {
        BoneSlot.HEAD -> BONE_HEAD
        BoneSlot.TORSO -> BONE_TORSO
        BoneSlot.LEFT_ARM -> BONE_LEFT_ARM
        BoneSlot.RIGHT_ARM -> BONE_RIGHT_ARM
        BoneSlot.LEFT_LEG -> BONE_LEFT_LEG
        BoneSlot.RIGHT_LEG -> BONE_RIGHT_LEG
    }

    fun externalBoneMatrix(idOrName: String): Array<String> =
        if (idOrName.contains("wing", ignoreCase = true) || idOrName.contains("翼")) {
            EXT_WINGS_BONE
        } else {
            EXT_EIGHT_SPIDER_LANCES
        }

    fun allSoulPixelMatrices(): Map<String, Array<String>> = mapOf(
        "clear_sky_hammer" to SOUL_CLEAR_SKY_HAMMER,
        "blue_silver_grass" to SOUL_BLUE_SILVER_GRASS,
        "titan_ape" to SOUL_TITAN_APE,
        "evil_phoenix" to SOUL_EVIL_PHOENIX,
        "ice_scorpion" to SOUL_ICE_SCORPION,
        "blue_lightning_dragon" to SOUL_BLUE_LIGHTNING_DRAGON,
        "swift_swallow" to SOUL_SWIFT_SWALLOW,
        "jade_phosphor_serpent" to SOUL_JADE_PHOSPHOR_SERPENT,
        "six_winged_angel" to SOUL_SIX_WINGED_ANGEL,
        "spirit_eyes" to SOUL_SPIRIT_EYES
    )

    fun allBonePixelMatrices(): Map<String, Array<String>> = mapOf(
        "HEAD" to BONE_HEAD,
        "TORSO" to BONE_TORSO,
        "LEFT_ARM" to BONE_LEFT_ARM,
        "RIGHT_ARM" to BONE_RIGHT_ARM,
        "LEFT_LEG" to BONE_LEFT_LEG,
        "RIGHT_LEG" to BONE_RIGHT_LEG,
        "EXT_SPIDER" to EXT_EIGHT_SPIDER_LANCES,
        "EXT_WINGS" to EXT_WINGS_BONE
    )

    fun DrawScope.drawMartialSoulArt(
        soulId: String,
        isEvolved: Boolean,
        center: Offset,
        size: Float,
        animPhase: Float = 0f,
        alpha: Float = 1f
    ) {
        val soul = GameData.soulById(soulId)
        val matrix = soulMatrix(soulId)
        val rows = matrix.size
        val cols = matrix[0].length
        val pixelSize = size / cols.toFloat()

        val primary = soul.element.color
        val glow = soul.element.glowColor
        val auraColor = if (isEvolved) RingDivineGold else primary
        val auraGlow = if (isEvolved) RingDivineGlow else glow

        // Soft aura behind soul emblem
        val haloRadius = size * (if (isEvolved) 0.62f else 0.52f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auraGlow.copy(alpha = 0.28f * alpha), auraColor.copy(alpha = 0.12f * alpha), Color.Transparent),
                center = center,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = center,
            blendMode = BlendMode.Plus
        )

        // If evolved, draw pixel golden crown & orbiting diamond motes above/around soul
        val bobY = sin(animPhase * 2f * PI.toFloat()) * (pixelSize * 0.45f)
        if (isEvolved) {
            val crownY = center.y - size * 0.52f + bobY
            val cx = center.x
            // 5-point pixel diadem crown above martial soul
            val p = pixelSize * 1.15f
            val crownCols = listOf(-4, -2, 0, 2, 4)
            crownCols.forEachIndexed { idx, dx ->
                val hBoost = if (idx == 2) 2.2f else if (idx == 1 || idx == 3) 1.5f else 1.0f
                drawRect(
                    color = RingDivineGold.copy(alpha = 0.92f * alpha),
                    topLeft = Offset(cx + dx * p - p * 0.5f, crownY - p * hBoost),
                    size = Size(p, p * hBoost)
                )
            }
            drawRect(
                color = RingDivineGlow.copy(alpha = 0.85f * alpha),
                topLeft = Offset(cx - 4.5f * p, crownY),
                size = Size(9f * p, p * 0.85f)
            )
            // Orbiting golden spark pixels
            for (i in 0 until 4) {
                val a = animPhase * 2f * PI.toFloat() + i * (PI.toFloat() / 2f)
                val sx = cx + cos(a) * size * 0.48f
                val sy = center.y + sin(a) * size * 0.44f
                drawRect(
                    color = RingDivineGlow.copy(alpha = 0.85f * alpha),
                    topLeft = Offset(sx - pixelSize * 0.6f, sy - pixelSize * 0.6f),
                    size = Size(pixelSize * 1.2f, pixelSize * 1.2f)
                )
            }
        }

        drawPixelGrid(
            matrix = matrix,
            center = Offset(center.x, center.y + bobY),
            pixelSize = pixelSize,
            primary = if (isEvolved) lerpColor(primary, RingDivineGold, 0.24f) else primary,
            glow = auraGlow,
            darkShade = lerpColor(primary, Color(0xFF0A0E1E), 0.65f),
            boneIvory = Color(0xFFF2ECE0),
            goldTone = RingDivineGold,
            alpha = alpha
        )
    }

    private fun DrawScope.drawPixelGrid(
        matrix: Array<String>,
        center: Offset,
        pixelSize: Float,
        primary: Color,
        glow: Color,
        darkShade: Color,
        boneIvory: Color,
        goldTone: Color,
        alpha: Float
    ) {
        val rows = matrix.size
        val cols = matrix[0].length
        val startX = center.x - (cols * pixelSize) / 2f
        val startY = center.y - (rows * pixelSize) / 2f
        val boneShadow = lerpColor(boneIvory, Color(0xFF3E4564), 0.38f)

        for (r in 0 until rows) {
            val rowStr = matrix[r]
            for (c in 0 until cols) {
                val ch = rowStr[c]
                if (ch == '.') continue
                val pxColor = when (ch) {
                    'O' -> Color(0xFF060710)
                    'A' -> primary
                    'a' -> glow
                    'D' -> darkShade
                    'L' -> lerpColor(primary, Color.White, 0.35f)
                    'G' -> goldTone
                    'g' -> Color(0xFF9E6E1E)
                    'W' -> Color(0xFFFFFFFF)
                    'S' -> Color(0xFFB4C3DE)
                    's' -> Color(0xFF5A6C90)
                    'P' -> boneIvory
                    'p' -> boneShadow
                    'E' -> Color(0xFFFF4D6A)
                    else -> primary
                }.copy(alpha = alpha)

                drawRect(
                    color = pxColor,
                    topLeft = Offset(startX + c * pixelSize, startY + r * pixelSize),
                    size = Size(pixelSize + 0.45f, pixelSize + 0.45f)
                )
            }
        }
    }

    private fun lerpColor(a: Color, b: Color, t: Float): Color {
        val k = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * k,
            green = a.green + (b.green - a.green) * k,
            blue = a.blue + (b.blue - a.blue) * k,
            alpha = a.alpha + (b.alpha - a.alpha) * k
        )
    }

    @Composable
    fun MartialSoulPixelShowcase(
        soulId: String,
        isEvolved: Boolean,
        modifier: Modifier = Modifier,
        showFrame: Boolean = true
    ) {
        val soul = GameData.soulById(soulId)
        val infiniteTransition = rememberInfiniteTransition(label = "soulShowcase")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
            label = "soulPhase"
        )
        val accent = if (isEvolved) RingDivineGold else soul.element.color
        val boxMod = if (showFrame) {
            modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.22f), DungeonAbyss)
                    )
                )
                .border(1.5.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
        } else modifier

        Box(modifier = boxMod, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                drawMartialSoulArt(
                    soulId = soulId,
                    isEvolved = isEvolved,
                    center = Offset(size.width / 2f, size.height / 2f),
                    size = minOf(size.width, size.height) * 0.86f,
                    animPhase = phase
                )
            }
        }
    }

    @Composable
    fun SpiritBonePixelIcon(
        slot: BoneSlot,
        element: ElementType,
        years: Int,
        modifier: Modifier = Modifier
    ) {
        val tier = RingTier.fromYears(years)
        val frameColor = tier.primaryColor
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(DungeonAbyss)
                .border(1.5.dp, frameColor.copy(alpha = 0.85f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                val matrix = boneMatrix(slot)
                val px = minOf(size.width, size.height) / matrix[0].length.toFloat()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(element.glowColor.copy(alpha = 0.25f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = minOf(size.width, size.height) * 0.55f
                    ),
                    radius = minOf(size.width, size.height) * 0.55f,
                    center = Offset(size.width / 2f, size.height / 2f),
                    blendMode = BlendMode.Plus
                )
                drawPixelGrid(
                    matrix = matrix,
                    center = Offset(size.width / 2f, size.height / 2f),
                    pixelSize = px,
                    primary = element.color,
                    glow = element.glowColor,
                    darkShade = lerpColor(element.color, Color(0xFF0A0D1C), 0.6f),
                    boneIvory = Color(0xFFF3EEE4),
                    goldTone = frameColor,
                    alpha = 1f
                )
            }
        }
    }

    @Composable
    fun ExternalBonePixelIcon(
        bone: ExternalBone,
        modifier: Modifier = Modifier
    ) {
        val elem = bone.elements.firstOrNull() ?: ElementType.POISON
        val frameColor = RingTier.fromYears(bone.years).primaryColor
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(DungeonAbyss)
                .border(1.5.dp, RingPurple.copy(alpha = 0.9f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                val matrix = externalBoneMatrix(bone.id + bone.name)
                val px = minOf(size.width, size.height) / matrix[0].length.toFloat()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(elem.glowColor.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = minOf(size.width, size.height) * 0.58f
                    ),
                    radius = minOf(size.width, size.height) * 0.58f,
                    center = Offset(size.width / 2f, size.height / 2f),
                    blendMode = BlendMode.Plus
                )
                drawPixelGrid(
                    matrix = matrix,
                    center = Offset(size.width / 2f, size.height / 2f),
                    pixelSize = px,
                    primary = elem.color,
                    glow = elem.glowColor,
                    darkShade = lerpColor(elem.color, Color(0xFF140B24), 0.65f),
                    boneIvory = Color(0xFFEBE4F7),
                    goldTone = frameColor,
                    alpha = 1f
                )
            }
        }
    }

    /**
     * Interactive 6-slot anatomical Spirit Bone mannequin + External Bone pedestal.
     */
    @Composable
    fun SpiritBoneAnatomyShowcase(
        bones: Map<BoneSlot, SpiritBone>,
        externalBone: ExternalBone?,
        selectedSlot: BoneSlot? = null,
        onSelectSlot: ((BoneSlot) -> Unit)? = null,
        modifier: Modifier = Modifier
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DungeonStoneDark)
                .border(1.5.dp, DungeonBorderDim, RoundedCornerShape(8.dp))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("躯体六魂骨共鸣图谱", color = DungeonGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("${bones.size}/6 躯干骨", color = ParchmentSecondary, fontSize = 11.sp)
            }

            // Head slot centered on top
            BoneAnatomyCell(
                slot = BoneSlot.HEAD,
                bone = bones[BoneSlot.HEAD],
                selected = selectedSlot == BoneSlot.HEAD,
                onClick = { onSelectSlot?.invoke(BoneSlot.HEAD) }
            )

            // Left Arm - Torso - Right Arm row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BoneAnatomyCell(
                    slot = BoneSlot.LEFT_ARM,
                    bone = bones[BoneSlot.LEFT_ARM],
                    selected = selectedSlot == BoneSlot.LEFT_ARM,
                    onClick = { onSelectSlot?.invoke(BoneSlot.LEFT_ARM) }
                )
                BoneAnatomyCell(
                    slot = BoneSlot.TORSO,
                    bone = bones[BoneSlot.TORSO],
                    selected = selectedSlot == BoneSlot.TORSO,
                    onClick = { onSelectSlot?.invoke(BoneSlot.TORSO) }
                )
                BoneAnatomyCell(
                    slot = BoneSlot.RIGHT_ARM,
                    bone = bones[BoneSlot.RIGHT_ARM],
                    selected = selectedSlot == BoneSlot.RIGHT_ARM,
                    onClick = { onSelectSlot?.invoke(BoneSlot.RIGHT_ARM) }
                )
            }

            // Left Leg - External Bone - Right Leg row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BoneAnatomyCell(
                    slot = BoneSlot.LEFT_LEG,
                    bone = bones[BoneSlot.LEFT_LEG],
                    selected = selectedSlot == BoneSlot.LEFT_LEG,
                    onClick = { onSelectSlot?.invoke(BoneSlot.LEFT_LEG) }
                )
                if (externalBone != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ExternalBonePixelIcon(bone = externalBone, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "外附:${formatYears(externalBone.years)}",
                            color = RingPurpleGlow,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(DungeonAbyss)
                                .border(1.dp, DungeonBorderDim.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("外附空", color = ParchmentMuted, fontSize = 9.sp)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text("脊背外附", color = ParchmentMuted, fontSize = 9.sp)
                    }
                }
                BoneAnatomyCell(
                    slot = BoneSlot.RIGHT_LEG,
                    bone = bones[BoneSlot.RIGHT_LEG],
                    selected = selectedSlot == BoneSlot.RIGHT_LEG,
                    onClick = { onSelectSlot?.invoke(BoneSlot.RIGHT_LEG) }
                )
            }
        }
    }

    @Composable
    private fun BoneAnatomyCell(
        slot: BoneSlot,
        bone: SpiritBone?,
        selected: Boolean,
        onClick: () -> Unit
    ) {
        val tier = bone?.let { RingTier.fromYears(it.years) }
        val borderColor = when {
            selected -> DungeonGold
            tier == RingTier.TEN_THOUSAND_YEAR -> Color(0xFFFFB020)
            tier != null -> tier.primaryColor
            else -> DungeonBorderDim.copy(alpha = 0.6f)
        }
        val labelColor = when {
            selected -> DungeonGoldBright
            tier == RingTier.TEN_THOUSAND_YEAR -> Color(0xFFFFB020)
            tier != null -> tier.glowColor
            else -> ParchmentMuted
        }
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (bone != null) {
                SpiritBonePixelIcon(
                    slot = slot,
                    element = bone.element,
                    years = bone.years,
                    modifier = Modifier
                        .size(48.dp)
                        .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(6.dp))
                )
                Spacer(Modifier.height(2.dp))
                val yrLabel = formatYears(bone.years)
                val enhSuffix = if (bone.enhanceLevel > 0) " +${bone.enhanceLevel}" else ""
                Text(
                    text = "${slot.displayName}·$yrLabel$enhSuffix",
                    color = labelColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(DungeonAbyss)
                        .border(1.dp, borderColor, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
                        val mat = boneMatrix(slot)
                        val px = minOf(size.width, size.height) / mat[0].length.toFloat()
                        drawPixelGrid(
                            matrix = mat,
                            center = Offset(size.width / 2f, size.height / 2f),
                            pixelSize = px,
                            primary = Color(0xFF434E76),
                            glow = Color(0xFF6675AA),
                            darkShade = Color(0xFF202744),
                            boneIvory = Color(0xFF505D88),
                            goldTone = Color(0xFF566392),
                            alpha = 0.42f
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text("${slot.displayName}(未获)", color = ParchmentMuted, fontSize = 9.sp)
            }
        }
    }
}
