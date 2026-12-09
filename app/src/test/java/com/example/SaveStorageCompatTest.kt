package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SaveStorage
import com.example.model.ReincarnationTalents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SaveStorageCompatTest {

    @Test
    fun `legacy v8 talent JSON imports cleanly with 8 new talents defaulting to 0`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val storage = SaveStorage(ctx)
        val legacyJson = """
            {
              "version": 1,
              "talents": {
                "divinityPoints": 12,
                "totalGodAscensions": 2,
                "innateBoostLv": 2,
                "safeLimitLv": 3,
                "startingGoldLv": 1,
                "gearResonanceLv": 4
              }
            }
        """.trimIndent()

        val imported = storage.importSaveCode(legacyJson)
        assertNotNull(imported)
        val talents = imported!!.second
        assertEquals(12, talents.divinityPoints)
        assertEquals(2, talents.totalGodAscensions)
        assertEquals(2, talents.innateBoostLv)
        assertEquals(3, talents.safeLimitLv)
        assertEquals(1, talents.startingGoldLv)
        assertEquals(4, talents.gearResonanceLv)
        assertEquals(0, talents.critMasteryLv)
        assertEquals(0, talents.elemAffinityLv)
        assertEquals(0, talents.armorBreakLv)
        assertEquals(0, talents.soulPoolLv)
        assertEquals(0, talents.spiritCostCtrlLv)
        assertEquals(0, talents.ironBodyLv)
        assertEquals(0, talents.agilityStepLv)
        assertEquals(0, talents.fortuneHunterLv)
    }

    @Test
    fun `v9 full 12-talent save code round-trips and clamps out-of-range levels`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val storage = SaveStorage(ctx)
        val allMaxed = ReincarnationTalents(
            divinityPoints = 25,
            totalGodAscensions = 4,
            innateBoostLv = 3,
            safeLimitLv = 5,
            startingGoldLv = 4,
            gearResonanceLv = 5,
            critMasteryLv = 3,
            elemAffinityLv = 2,
            armorBreakLv = 5,
            soulPoolLv = 4,
            spiritCostCtrlLv = 4,
            ironBodyLv = 3,
            agilityStepLv = 5,
            fortuneHunterLv = 2
        )

        val code = storage.exportSaveCode(null, allMaxed)
        val restored = storage.importSaveCode(code)
        assertNotNull(restored)
        assertEquals(allMaxed, restored!!.second)
        assertEquals(allMaxed, storage.loadTalents())

        val outOfBoundsJson = """
            {
              "version": 1,
              "talents": {
                "divinityPoints": -9,
                "totalGodAscensions": -1,
                "innateBoostLv": 99,
                "safeLimitLv": 99,
                "spiritCostCtrlLv": 99,
                "fortuneHunterLv": 99,
                "critMasteryLv": -3
              }
            }
        """.trimIndent()
        val clamped = storage.importSaveCode(outOfBoundsJson)!!.second
        assertEquals(0, clamped.divinityPoints)
        assertEquals(0, clamped.totalGodAscensions)
        assertEquals(3, clamped.innateBoostLv)
        assertEquals(5, clamped.safeLimitLv)
        assertEquals(4, clamped.spiritCostCtrlLv)
        assertEquals(5, clamped.fortuneHunterLv)
        assertEquals(0, clamped.critMasteryLv)
    }

    @Test
    fun `legacy v9 player JSON imports cleanly with empty soulGuides and zero enhanceLevel`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val storage = SaveStorage(ctx)
        val legacyPlayerJson = """
            {
              "version": 1,
              "player": {
                "martialSoulId": "blue_silver_grass",
                "level": 45,
                "gold": 1200,
                "bones": [
                  {
                    "id": "legacy_torso",
                    "slot": "TORSO",
                    "name": "旧版躯干骨",
                    "years": 32000,
                    "element": "GRASS",
                    "hpBonus": 420,
                    "atkBonus": 24,
                    "defBonus": 38,
                    "spdBonus": 5,
                    "critBonus": 0.02,
                    "dodgeBonus": 0.01,
                    "skillDmgBonus": 0.03
                  }
                ]
              },
              "talents": {
                "divinityPoints": 5
              }
            }
        """.trimIndent()

        val imported = storage.importSaveCode(legacyPlayerJson)
        assertNotNull(imported)
        val player = imported!!.first
        assertNotNull(player)
        assertEquals(45, player!!.level)
        assertEquals(0, player.soulGuides.size)
        assertEquals(0, player.craftForgePity)
        assertEquals(0, player.craftLegendaryPity)
        val torso = player.bones[com.example.model.BoneSlot.TORSO]
        assertNotNull(torso)
        assertEquals(0, torso!!.enhanceLevel)
        assertEquals(0, torso.blessing)
    }

    @Test
    fun `v10 soul guides, bone enhance levels, and craftsman pity round-trip via DLK1 save code`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val storage = SaveStorage(ctx)
        val bone = com.example.data.GameData.generateSpiritBone(
            stageIndex = 5, preferredElement = com.example.model.ElementType.LIGHT
        ).copy(slot = com.example.model.BoneSlot.HEAD, enhanceLevel = 11, blessing = 45)
        val atkGuide = com.example.engine.CraftsmanAndGearEngine.generateSoulGuide(
            stageIndex = 6, slotOverride = com.example.model.SoulGuideSlot.ATTACK, qualityOverride = com.example.model.SoulGuideQuality.EPIC
        ).copy(enhanceLevel = 7, blessing = 20)
        val defGuide = com.example.engine.CraftsmanAndGearEngine.generateSoulGuide(
            stageIndex = 6, slotOverride = com.example.model.SoulGuideSlot.DEFENSE, qualityOverride = com.example.model.SoulGuideQuality.LEGENDARY
        ).copy(enhanceLevel = 14, blessing = 60)

        val player = com.example.model.PlayerState(
            martialSoulId = "seraphim",
            level = 94,
            gold = 4850,
            bones = mapOf(com.example.model.BoneSlot.HEAD to bone),
            soulGuides = mapOf(
                com.example.model.SoulGuideSlot.ATTACK to atkGuide,
                com.example.model.SoulGuideSlot.DEFENSE to defGuide
            ),
            craftForgePity = 3,
            craftLegendaryPity = 7
        )

        val code = storage.exportSaveCode(player, ReincarnationTalents(divinityPoints = 9))
        val restored = storage.importSaveCode(code)
        assertNotNull(restored)
        val rp = restored!!.first!!
        assertEquals(94, rp.level)
        assertEquals(3, rp.craftForgePity)
        assertEquals(7, rp.craftLegendaryPity)
        assertEquals(11, rp.bones[com.example.model.BoneSlot.HEAD]!!.enhanceLevel)
        assertEquals(45, rp.bones[com.example.model.BoneSlot.HEAD]!!.blessing)
        assertEquals(2, rp.soulGuides.size)
        assertEquals(7, rp.soulGuides[com.example.model.SoulGuideSlot.ATTACK]!!.enhanceLevel)
        assertEquals(20, rp.soulGuides[com.example.model.SoulGuideSlot.ATTACK]!!.blessing)
        assertEquals(14, rp.soulGuides[com.example.model.SoulGuideSlot.DEFENSE]!!.enhanceLevel)
        assertEquals(60, rp.soulGuides[com.example.model.SoulGuideSlot.DEFENSE]!!.blessing)
        assertEquals(com.example.model.SoulGuideQuality.LEGENDARY, rp.soulGuides[com.example.model.SoulGuideSlot.DEFENSE]!!.quality)
    }

    @Test
    fun `divine rank, cleared bosses, purified affixes, and canon 7th ring migrate cleanly through SaveStorage`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val storage = SaveStorage(ctx)
        val soul = com.example.data.GameData.soulById("evil_phoenix")
        val mismatched7th = com.example.model.SpiritRing(
            id = "legacy_r7",
            slotIndex = 6,
            years = 60_000,
            element = com.example.model.ElementType.ICE,
            sourceBeast = "冰渊兽",
            skill = com.example.data.GameData.generateSkillForElement(com.example.model.ElementType.ICE, 60_000, 6)
        )
        val godPlayer = com.example.model.PlayerState(
            martialSoulId = soul.id,
            level = 100,
            rings = listOf(mismatched7th),
            godhood = com.example.model.GodhoodState(
                unlocked = true,
                divineRank = com.example.model.DivineRank.TIER_1_MAIN_GOD,
                clearedDivineBossIds = setOf("divine_thunder_enforcer", "divine_poseidon_echo"),
                claimedRankRewards = setOf("TIER_2_GOD", "TIER_1_MAIN_GOD"),
                positionExp = 360
            )
        )
        val endless = com.example.model.EndlessRunState(
            active = true,
            modeType = com.example.model.EndlessModeType.GOD_KING_APEX,
            currentFloor = 19,
            purifiedAffixCount = 2
        )
        storage.saveAll(godPlayer, ReincarnationTalents())
        storage.saveEndlessRun(godPlayer, endless)

        val loaded = storage.loadPlayer()
        assertNotNull(loaded)
        assertEquals(com.example.model.DivineRank.TIER_1_MAIN_GOD, loaded!!.godhood.divineRank)
        assertEquals(setOf("divine_thunder_enforcer", "divine_poseidon_echo"), loaded.godhood.clearedDivineBossIds)
        assertEquals(3, loaded.godhood.divineResonanceLv)
        val ring7 = loaded.rings.first { it.slotIndex == 6 }
        assertEquals(soul.element, ring7.element)
        assertEquals(com.example.model.SkillEffectType.MARTIAL_SOUL_AVATAR, ring7.skill.effectType)
        org.junit.Assert.assertTrue("Godhood player should auto-ensure 10th God Ring", loaded.rings.any { it.isGodRing })

        val loadedEndless = storage.loadEndlessRun()
        assertNotNull(loadedEndless)
        assertEquals(2, loadedEndless!!.second.purifiedAffixCount)
    }

    @Test
    fun `v11 DLK2 HMAC save code rejects tampering and preserves DivineArmor, 10th God Ring, and endless bests`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val storage = SaveStorage(ctx)
        val base = com.example.engine.EndlessAndGodhoodEngine.createRoguelikeStartPlayer("clear_sky_hammer")
            .copy(level = 100, ascendedGodKing = true, endlessBestClimb = 28, endlessBestApex = 41)
        val godPlayer = com.example.engine.EndlessAndGodhoodEngine.activateGodhoodForPlayer(
            base,
            forcedPrimary = com.example.model.GodPosition.ASURA_GOD
        ).let { p ->
            val withTarget = p.copy(
                godhood = p.godhood.copy(
                    divineRank = com.example.model.DivineRank.TIER_1_MAIN_GOD,
                    pendingDualGodTarget = com.example.model.GodPosition.SEA_GOD
                )
            )
            withTarget
        }

        val code = storage.exportSaveCode(godPlayer, ReincarnationTalents(divinityPoints = 18))
        org.junit.Assert.assertTrue("Expected DLK2 signed prefix", code.startsWith("DLK2:"))

        // Tampered signature must be rejected
        val tampered = code.dropLast(4) + if (code.endsWith("AAAA")) "BBBB" else "AAAA"
        org.junit.Assert.assertNull("Tampered DLK2 save must be rejected", storage.importSaveCode(tampered))

        val restored = storage.importSaveCode(code)
        assertNotNull(restored)
        val rp = restored!!.first!!
        assertEquals(com.example.model.GodPosition.ASURA_GOD, rp.godhood.primaryPosition)
        assertEquals(true, rp.godhood.primaryLocked)
        assertEquals(com.example.model.DivineArmor.ASURA_ARMOR, rp.godhood.divineArmor)
        assertEquals(com.example.model.GodPosition.SEA_GOD, rp.godhood.pendingDualGodTarget)
        assertEquals(28, rp.endlessBestClimb)
        assertEquals(41, rp.endlessBestApex)
        val godRing = rp.activeRings.firstOrNull { it.isGodRing }
        assertNotNull(godRing)
        assertEquals(9, godRing!!.slotIndex)
        assertEquals(com.example.model.RingTier.GOD_RING, godRing.tier)
    }
}
