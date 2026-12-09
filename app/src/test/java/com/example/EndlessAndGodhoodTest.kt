package com.example

import com.example.data.EndlessEventsCatalog
import com.example.data.LeaderboardRepository
import com.example.engine.CombatEngine
import com.example.engine.EndlessAndGodhoodEngine
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class EndlessAndGodhoodTest {

    @Test
    fun testFloorScaleIsMonotonicAndBalanced() {
        val s1 = EndlessAndGodhoodEngine.floorScale(1)
        val s10 = EndlessAndGodhoodEngine.floorScale(10)
        val s25 = EndlessAndGodhoodEngine.floorScale(25)
        val s50 = EndlessAndGodhoodEngine.floorScale(50)
        assertTrue(s1 > 1.0f && s1 < s10)
        assertTrue(s10 < s25 && s25 < s50)
    }

    @Test
    fun testAffixCadenceAndCap() {
        assertTrue(EndlessAndGodhoodEngine.rollAffixesForFloor(10, emptyList()).isEmpty())
        val f11 = EndlessAndGodhoodEngine.rollAffixesForFloor(11, emptyList())
        assertEquals(1, f11.size)
        val f21 = EndlessAndGodhoodEngine.rollAffixesForFloor(21, f11)
        assertEquals(2, f21.size)
        val f31 = EndlessAndGodhoodEngine.rollAffixesForFloor(31, f21)
        assertEquals(3, f31.size)
        val f61 = EndlessAndGodhoodEngine.rollAffixesForFloor(61, f31)
        assertEquals(3, f61.size)
    }

    @Test
    fun testBlessingChoicesAlwaysUnique() {
        val first = EndlessAndGodhoodEngine.rollBlessingChoices(emptyList())
        assertEquals(3, first.size)
        assertEquals(3, first.map { it.id }.toSet().size)

        val second = EndlessAndGodhoodEngine.rollBlessingChoices(first)
        assertEquals(3, second.size)
        assertTrue(second.none { c -> first.any { it.id == c.id } })
    }

    @Test
    fun testRoguelikeClimbFairStartVsGodhood() {
        val rogue = EndlessAndGodhoodEngine.createRoguelikeStartPlayer("blue_silver_grass")
        assertEquals(30, rogue.level)
        assertEquals(3, rogue.activeRings.size)
        assertNotNull(rogue.spiritTool)
        assertFalse(rogue.godhood.unlocked)

        val godPlayer = EndlessAndGodhoodEngine.activateGodhoodForPlayer(rogue.copy(level = 100, ascendedGodKing = true))
        assertTrue(godPlayer.godhood.unlocked)
        assertTrue(godPlayer.godhood.primaryLocked)
        assertNull(godPlayer.godhood.secondaryPosition)
        assertFalse(godPlayer.godhood.secondaryLocked)
        assertNotNull(godPlayer.godhood.divineArmor)
        assertNotNull(godPlayer.godhood.superArtifact)
        assertEquals(50, godPlayer.godhood.divinePower)
        assertTrue(godPlayer.godhood.divineSense >= 100)
        val godRing = godPlayer.activeRings.firstOrNull { it.isGodRing }
        assertNotNull("Expected 10th innate God Ring on ascension", godRing)
        assertEquals(9, godRing!!.slotIndex)
        assertEquals(RingTier.GOD_RING, godRing.tier)
    }

    @Test
    fun testPlanarSuppressionMultipliers() {
        val baseHero = EndlessAndGodhoodEngine.createRoguelikeStartPlayer("clear_sky_hammer")
        val godHero = EndlessAndGodhoodEngine.activateGodhoodForPlayer(baseHero.copy(level = 100, ascendedGodKing = true))
        val tplNormal = EnemyTemplate(
            id = "t_n", name = "试炼妖兽", stageIndex = 2, isElite = false, isBoss = false,
            element = ElementType.EARTH, baseYears = 8000, hpScale = 1f, atkScale = 1f, defScale = 1f,
            spdBase = 20, spriteKey = "titan", specialSkillName = "重击"
        )
        val enemyWeak = CombatEngine.spawnEnemy(tplNormal, 35, 2, GameDifficulty.NORMAL).copy(ringYears = 20_000)
        val (out1, taken1) = EndlessAndGodhoodEngine.planarSuppressionMultipliers(godHero, enemyWeak)
        assertEquals(1.30f, out1, 0.001f)
        assertEquals(0.75f, taken1, 0.001f)

        val enemyBoss = enemyWeak.copy(template = tplNormal.copy(isBoss = true))
        val (outBoss, takenBoss) = EndlessAndGodhoodEngine.planarSuppressionMultipliers(godHero, enemyBoss)
        assertEquals(1.0f, outBoss, 0.001f)
        assertEquals(1.0f, takenBoss, 0.001f)

        val enemy100k = enemyWeak.copy(ringYears = 120_000)
        val (out100k, taken100k) = EndlessAndGodhoodEngine.planarSuppressionMultipliers(godHero, enemy100k)
        assertEquals(1.0f, out100k, 0.001f)
        assertEquals(1.0f, taken100k, 0.001f)
    }

    @Test
    fun testDivinePositionSwapCooldownAndDomain() {
        val baseGodPlayer = EndlessAndGodhoodEngine.activateGodhoodForPlayer(
            EndlessAndGodhoodEngine.createRoguelikeStartPlayer("blue_silver_grass").copy(level = 100)
        )
        // Before Dual-God Trial, swapping must be blocked
        assertNull(EndlessAndGodhoodEngine.swapGodPosition(baseGodPlayer.godhood))

        // Reach TIER_1_MAIN_GOD, lock single secondary target, and clear Dual-God Trial
        val mainGodPlayer = baseGodPlayer.copy(
            godhood = baseGodPlayer.godhood.copy(divineRank = DivineRank.TIER_1_MAIN_GOD)
        )
        assertTrue(mainGodPlayer.godhood.canChallengeDualGodTrial)
        val lockedGodhood = EndlessAndGodhoodEngine.lockDualGodTarget(mainGodPlayer.godhood, GodPosition.ASURA_GOD)
        assertEquals(GodPosition.ASURA_GOD, lockedGodhood.pendingDualGodTarget)
        // Locking a second time must not overwrite the locked target
        val reLockAttempt = EndlessAndGodhoodEngine.lockDualGodTarget(lockedGodhood, GodPosition.DESTRUCTION_GOD)
        assertEquals(GodPosition.ASURA_GOD, reLockAttempt.pendingDualGodTarget)

        val dualGodPlayer = EndlessAndGodhoodEngine.completeDualGodTrial(
            mainGodPlayer.copy(godhood = lockedGodhood),
            GodPosition.ASURA_GOD
        )
        val g0 = dualGodPlayer.godhood
        assertTrue(g0.secondaryLocked)
        assertEquals(GodPosition.ASURA_GOD, g0.secondaryPosition)
        assertEquals(DivineArmor.ASURA_ARMOR, g0.secondaryDivineArmor)

        val swapped = EndlessAndGodhoodEngine.swapGodPosition(g0)
        assertNotNull(swapped)
        assertEquals(g0.secondaryPosition, swapped!!.primaryPosition)
        assertEquals(g0.primaryPosition, swapped.secondaryPosition)
        assertEquals(2, swapped.positionSwapCooldown)
        assertNull(EndlessAndGodhoodEngine.swapGodPosition(swapped))

        assertNull(EndlessAndGodhoodEngine.expandDivineDomain(swapped.copy(divinePower = 50)))
        val domainExpanded = EndlessAndGodhoodEngine.expandDivineDomain(swapped.copy(divinePower = 75))
        assertNotNull(domainExpanded)
        assertEquals(15, domainExpanded!!.divinePower)
        assertEquals(4, domainExpanded.domainTurnsLeft)
        assertEquals(swapped.primaryPosition, domainExpanded.activeDomainPosition)
    }

    @Test
    fun testAllSixDivineArmorsAndSuperArtifactActiveSkills() {
        val base = EndlessAndGodhoodEngine.createRoguelikeStartPlayer("blue_silver_grass").copy(level = 100)
        val baseStats = CombatEngine.computeDerivedStats(base, ReincarnationTalents())
        for (pos in GodPosition.entries) {
            val armor = DivineArmor.forPosition(pos)
            assertEquals(pos, armor.godPosition)
            val godP = EndlessAndGodhoodEngine.activateGodhoodForPlayer(base, forcedPrimary = pos)
            val godStats = CombatEngine.computeDerivedStats(godP, ReincarnationTalents())
            assertTrue("Expected Divine Armor + Godhood to raise HP or ATK for $pos", godStats.maxHp > baseStats.maxHp || godStats.atk > baseStats.atk)

            val art = godP.godhood.superArtifact
            assertNotNull(art)
            assertEquals(40, art!!.activeDivineCost)
            assertEquals(3, art.activeCooldown)
            val (dmg, _) = EndlessAndGodhoodEngine.calculateSuperArtifactActiveSkillDamage(
                atk = godStats.atk,
                artifact = art,
                enemyDef = 220,
                critChance = godStats.critChance,
                critMult = godStats.critMultiplier,
                skillDmgBonus = godStats.skillDmgBonus,
                divineRank = godP.godhood.divineRank
            )
            assertTrue("Expected positive SuperArtifact active skill damage for $art", dmg > 100)
        }
    }

    @Test
    fun testDivineSenseInterruptAndSublimation() {
        val base = EndlessAndGodhoodEngine.createRoguelikeStartPlayer("blue_silver_grass")
        val redRing = base.activeRings.first().copy(years = 100_000)
        val pReady = EndlessAndGodhoodEngine.activateGodhoodForPlayer(
            base.copy(level = 100, rings = listOf(redRing) + base.activeRings.drop(1), heritageYears = 6_000)
        )
        val subRes = EndlessAndGodhoodEngine.sublimateRingToMillion(pReady, 0)
        assertNotNull(subRes)
        val (promoted, msg) = subRes!!
        assertEquals(1_000_000, promoted.activeRings[0].years)
        assertNotNull(promoted.activeRings[0].bonusSkill)
        assertEquals(1_000, promoted.heritageYears)
        assertEquals(pReady.godhood.divineSense + 15, promoted.godhood.divineSense)
        assertTrue(msg.contains("百万年"))

        val chargingBoss = EndlessAndGodhoodEngine.spawnEndlessEnemy(
            floor = 10, player = pReady, endless = EndlessRunState(active = true, currentFloor = 10)
        ).copy(isChargingSpecial = true, enemyDivineSense = 50)
        assertTrue(EndlessAndGodhoodEngine.tryDivineSenseInterrupt(pReady, chargingBoss, roll = 0.01f))
        assertFalse(EndlessAndGodhoodEngine.tryDivineSenseInterrupt(pReady, chargingBoss, roll = 0.99f))
    }

    @Test
    fun testAll32EndlessEventsUniqueAndResolvable() {
        val events = EndlessEventsCatalog.all32EndlessEvents
        assertEquals(32, events.size)
        assertEquals(32, events.map { it.id }.toSet().size)
        val allOptionIds = events.flatMap { e -> e.options.map { it.id } }
        assertEquals(allOptionIds.size, allOptionIds.toSet().size)

        val player0 = EndlessAndGodhoodEngine.createRoguelikeStartPlayer("blue_silver_grass")
        val endless0 = EndlessRunState(active = true, currentFloor = 12)
        for (evt in events) {
            assertTrue("Event ${evt.id} must have options", evt.options.isNotEmpty())
            for (opt in evt.options) {
                val res = EndlessEventsCatalog.resolveEndlessOption(opt.id, player0, endless0, ReincarnationTalents())
                assertNotNull("Expected resolution for ${evt.id}/${opt.id}", res)
                assertTrue("Expected non-blank outcome for ${evt.id}/${opt.id}", res!!.outcomeText.isNotBlank())
            }
        }
    }

    @Test
    fun testLeaderboardSanitizationValidationAndTop50() {
        val xss = LeaderboardRepository.sanitizeNickname("<script>alert('xss')</script>斗罗之王_1234567890")
        assertFalse(xss.contains('<'))
        assertFalse(xss.contains('>'))
        assertFalse(xss.contains('\''))
        assertTrue(xss.length <= 16)
        assertEquals("无名魂师", LeaderboardRepository.sanitizeNickname("<>\"'`;/\\"))

        val valid = LeaderboardEntry(
            playerId = "dl-player-1", boardType = EndlessModeType.ROGUELIKE_CLIMB,
            nickname = "唐三", martialSoul = "蓝银草", godTitle = "海神",
            level = 30, maxFloor = 25, score = 5000, ringSummary = "3环/1红"
        )
        assertTrue(LeaderboardRepository.validateEntry(valid))
        assertFalse(LeaderboardRepository.validateEntry(valid.copy(maxFloor = 0)))

        val batch = (1..60).map { i ->
            valid.copy(playerId = "dl-player-$i", maxFloor = i, score = i * 100)
        } + valid.copy(playerId = "dl-player-60", maxFloor = 59, score = 100) // lower dup should not overwrite 60F
        val top50 = LeaderboardRepository.mergeAndSortTop50(emptyList(), batch)
        assertEquals(50, top50.size)
        assertEquals(60, top50.first().maxFloor)
        assertEquals("dl-player-60", top50.first().playerId)

        assertTrue(LeaderboardRepository.isLegacyJwtKey("eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoiYW5vbiJ9.signature"))
        assertFalse(LeaderboardRepository.isLegacyJwtKey("sb_publishable_abc123_xyz789"))
    }

    @Test
    fun testScrollPositionPreservedPerStageAndResetsOnAdvance() {
        val map = mapOf(0 to 420, 2 to 880)
        assertEquals(420, EndlessAndGodhoodEngine.resolveStageScrollOffset(map, 0))
        assertEquals(880, EndlessAndGodhoodEngine.resolveStageScrollOffset(map, 2))
        assertEquals(0, EndlessAndGodhoodEngine.resolveStageScrollOffset(map, 1))
    }

    @Test
    fun testAntiCheapVfxSourceAudit() {
        val candidatePaths = listOf(
            File("app/src/main/java/com/example/ui/vfx/HighFpsParticleEngine.kt"),
            File("src/main/java/com/example/ui/vfx/HighFpsParticleEngine.kt")
        )
        val vfxFile = candidatePaths.firstOrNull { it.exists() }
        assertNotNull("Could not locate HighFpsParticleEngine.kt", vfxFile)
        val src = vfxFile!!.readText()
        assertFalse("Must not draw black horizontal scanlines", src.contains("while (y < size.height)"))
        assertFalse("Must not draw 16 radial speed-line sticks", src.contains("for (i in 0 until 16)"))
        assertTrue("Must render tapered quadratic crescent slash arcs", src.contains("quadraticTo"))
        assertTrue("Must render smooth elliptical ripples", src.contains("drawOval"))
    }

    @Test
    fun testDivineRealmRankAndEightBosses() {
        assertEquals(8, com.example.data.GameData.divineRealmBosses.size)
        val awakened = EndlessAndGodhoodEngine.activateGodhoodForPlayer(
            player = PlayerState(
                martialSoulId = "clear_sky_hammer",
                level = 100,
                godTrialPath = GodTrialPath.ASURA_GOD
            ),
            talents = ReincarnationTalents()
        )
        assertTrue(awakened.godhood.unlocked)
        assertEquals(GodPosition.ASURA_GOD, awakened.godhood.primaryPosition)
        assertEquals(DivineRank.TIER_3_GOD, awakened.godhood.divineRank)
        assertEquals(DivineRank.TIER_2_GOD, DivineRank.TIER_3_GOD.nextRank())
        assertEquals(DivineRank.SUPREME_GOD_KING, DivineRank.GOD_KING.nextRank())
        assertNull(DivineRank.SUPREME_GOD_KING.nextRank())
    }

    @Test
    fun testEndlessBreakthroughAutoCondenseAndPurifiedAffixesAndEndlessOnlyEvents() {
        val base = EndlessAndGodhoodEngine.createRoguelikeStartPlayer("blue_silver_grass", ReincarnationTalents())
        val leveled = base.copy(level = 55) // 5 unlocked slots (start has 3 rings -> condense rings 4 & 5)
        val (condensed, lastRing) = EndlessAndGodhoodEngine.autoCondenseEndlessBreakthroughRing(leveled, floor = 12)
        assertNotNull(lastRing)
        assertEquals(5, condensed.activeRings.size)

        // Purified affix reduces cap on rollAffixesForFloor(floor, current, purifiedCount)
        val unpurified = EndlessAndGodhoodEngine.rollAffixesForFloor(floor = 21, current = emptyList(), purifiedCount = 0)
        val purified = EndlessAndGodhoodEngine.rollAffixesForFloor(floor = 21, current = emptyList(), purifiedCount = 2)
        assertTrue("Purified count must reduce active affix count (${purified.size} < ${unpurified.size})", purified.size < unpurified.size)

        // pickEndlessEvent always comes from EndlessEventsCatalog (32 endless events)
        val runState = EndlessRunState(active = true, currentFloor = 8)
        repeat(20) {
            val evt = EndlessEventsCatalog.pickEndlessEvent(floor = 8, player = base, endless = runState)
            assertTrue("Event ${evt.id} must be from all32EndlessEvents", evt.id.startsWith("endless_"))
        }
    }
}
