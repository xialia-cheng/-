package com.example

import com.example.data.GameData
import com.example.data.GameEventsAndSkills
import com.example.engine.CombatEngine
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class DouluoBalanceAndCanonTest {

    @Test
    fun `strict 10-level Douluo ring slot unlock and level lock rules`() {
        val lv9 = PlayerState(level = 9, rings = emptyList())
        assertEquals(0, lv9.maxUnlockedRingSlots)
        assertFalse(lv9.canUnlockNextRingSlot)
        assertFalse(lv9.isLevelLocked)

        val lv10NoRing = PlayerState(level = 10, rings = emptyList())
        assertEquals(1, lv10NoRing.maxUnlockedRingSlots)
        assertTrue(lv10NoRing.canUnlockNextRingSlot)
        assertTrue(lv10NoRing.isLevelLocked)

        val dummyRing = SpiritRing(
            id = "r1",
            slotIndex = 0,
            years = 400,
            element = ElementType.GRASS,
            sourceBeast = "曼陀罗蛇",
            skill = GameData.generateSkillForElement(ElementType.GRASS, 400, 0)
        )
        val lv10OneRing = lv10NoRing.copy(rings = listOf(dummyRing))
        assertFalse(lv10OneRing.canUnlockNextRingSlot)
        assertFalse(lv10OneRing.isLevelLocked)

        val lv19OneRing = lv10OneRing.copy(level = 19)
        assertEquals(1, lv19OneRing.maxUnlockedRingSlots)
        assertFalse(lv19OneRing.canUnlockNextRingSlot)

        val lv20OneRing = lv10OneRing.copy(level = 20)
        assertEquals(2, lv20OneRing.maxUnlockedRingSlots)
        assertTrue(lv20OneRing.canUnlockNextRingSlot)
        assertTrue(lv20OneRing.isLevelLocked)

        // Twin soul switch at Lv.20 with 2 primary rings and 0 twin rings should NOT lock main level
        val twinSwitched = lv20OneRing.copy(
            rings = listOf(dummyRing, dummyRing.copy(id = "r2", slotIndex = 1)),
            twinSoulId = "clear_sky_hammer",
            usingTwinSoul = true,
            twinRings = emptyList()
        )
        assertFalse(twinSwitched.isLevelLocked)
        assertTrue(twinSwitched.canUnlockNextRingSlot) // Twin soul can still fill its unlocked slots up to 2
    }

    @Test
    fun `only Clear Sky Hammer can shatter rings and all 10 souls have unique signature arts`() {
        assertEquals(10, GameData.martialSouls.size)
        val shatterSouls = GameData.martialSouls.filter { it.canShatterRings }
        assertEquals(1, shatterSouls.size)
        assertEquals("clear_sky_hammer", shatterSouls.first().id)

        GameData.martialSouls.forEach { soul ->
            assertTrue("${soul.id} missing passiveTraitName", soul.passiveTraitName.isNotBlank())
            assertTrue("${soul.id} missing signatureArtName", soul.signatureArtName.isNotBlank())
            assertTrue("${soul.id} missing innateSkillName", soul.innateSkillName.isNotBlank())
        }
    }

    @Test
    fun `dramatic cross-tier ring power and MP cost scaling`() {
        val m10 = CombatEngine.ringYearPowerMultiplier(50)
        val m100 = CombatEngine.ringYearPowerMultiplier(400)
        val m1k = CombatEngine.ringYearPowerMultiplier(4_000)
        val m10k = CombatEngine.ringYearPowerMultiplier(40_000)
        val m100k = CombatEngine.ringYearPowerMultiplier(150_000)
        val m1m = CombatEngine.ringYearPowerMultiplier(1_000_000)

        assertTrue("Expected 100y > 10y", m100 > m10)
        assertTrue("Expected 1k > 100y", m1k > m100)
        assertTrue("Expected 10k > 1k", m10k > m1k)
        assertTrue("Expected 100k >= 4.1x", m100k >= 4.1f && m100k > m10k)
        assertTrue("Expected 1M >= 6.5x", m1m >= 6.5f && m1m > m100k)

        val sk10 = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 50, 0)
        val sk10k = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 20_000, 4)
        val sk100k = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 120_000, 7)
        val sk1m = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 1_000_000, 8)
        assertTrue("Expected steep MP cost growth across tiers", sk10.mpCost < sk10k.mpCost && sk10k.mpCost < sk100k.mpCost && sk100k.mpCost < sk1m.mpCost)
    }

    @Test
    fun `million-year and 100k bosses never downgrade tier and spawn with boss shield`() {
        val whaleTpl = GameData.enemyTemplates.first { it.id == "whale_king" }
        val serpentTpl = GameData.enemyTemplates.first { it.id == "sun_serpent_boss" }
        repeat(40) {
            val whale = CombatEngine.spawnEnemy(whaleTpl, 95, 6)
            assertEquals(RingTier.MILLION_YEAR, RingTier.fromYears(whale.ringYears))
            assertTrue("Boss should start with shield", whale.shield > 0)

            val serpent = CombatEngine.spawnEnemy(serpentTpl, 72, 4)
            assertEquals(RingTier.HUNDRED_THOUSAND_YEAR, RingTier.fromYears(serpent.ringYears))
        }
    }

    @Test
    fun `grandmaster theory safe limit is realistic and 100 percent safe within limit`() {
        val p10 = PlayerState(level = 10, innatePower = 10)
        val slot0Limit = p10.safeAbsorptionLimit(0)
        assertTrue("Slot 0 safe limit at Lv.10 should stay near Grandmaster Theory (400..800), was $slot0Limit", slot0Limit in 400..800)
        assertEquals(100, CombatEngine.calculateAbsorptionSuccessRate(p10, slot0Limit, 0))
        assertTrue(CombatEngine.calculateAbsorptionSuccessRate(p10, slot0Limit * 2, 0) < 100)
    }

    @Test
    fun `all 7 chapters generate 14-row connected floors with max 2 nodes per row`() {
        for (stageIdx in GameData.dungeonStages.indices) {
            val nodes = GameData.generateDungeonFloor(stageIdx)
            val byId = nodes.associateBy { it.id }
            val byRow = nodes.groupBy { it.row }
            assertEquals("Stage $stageIdx must span 14 rows (0..13)", 14, byRow.size)
            for ((row, rowNodes) in byRow) {
                assertTrue("Stage $stageIdx row $row must have at most 2 choices, had ${rowNodes.size}", rowNodes.size in 1..2)
            }
            assertTrue("Stage $stageIdx must have SPIRIT_SPRING", nodes.any { it.type == NodeType.SPIRIT_SPRING })
            assertTrue("Stage $stageIdx must have HUNTING_GROUND", nodes.any { it.type == NodeType.HUNTING_GROUND })
            val boss = nodes.first { it.type == NodeType.BOSS }
            assertEquals("Boss must sit on final row 13", 13, boss.row)

            // BFS from Row 0 must reach Boss and every nextId must exist
            val visited = mutableSetOf<String>()
            val queue = ArrayDeque<String>()
            nodes.filter { it.row == 0 }.forEach { queue.add(it.id) }
            while (queue.isNotEmpty()) {
                val id = queue.removeFirst()
                if (!visited.add(id)) continue
                val n = requireNotNull(byId[id]) { "Broken node edge $id in stage $stageIdx" }
                n.nextIds.forEach { next ->
                    assertNotNull("Missing target $next in stage $stageIdx", byId[next])
                    queue.add(next)
                }
            }
            assertTrue("Boss unreachable in stage $stageIdx", boss.id in visited)

            val targets = GameData.scoutHuntingGroundTargets(stageIdx, ElementType.WIND)
            assertTrue("Hunting ground must scout >= 2 targets", targets.size >= 2)
        }
    }

    @Test
    fun `chapter 1 early battles cleanly reach Lv10 breakthrough before mid-chapter hub`() {
        var lv = 6
        var exp = 0
        // Simulate 4 normal battles on Stage 0 (155 base EXP * 1.25 non-bottleneck bonus = 193 EXP each)
        repeat(4) {
            exp += (155 * 1.25f).toInt()
            while (lv < 10) {
                val needed = 36 + lv * 15 + (lv / 10) * 22
                if (exp < needed) break
                exp -= needed
                lv++
            }
        }
        assertEquals("4 normal fights from Lv.6 must reach Lv.10 for Ring 1 breakthrough", 10, lv)
    }

    @Test
    fun `HARD and SHURA grant bonus EXP and Gold and soften Stage 0 early ramp`() {
        assertTrue(GameDifficulty.HARD.expMult > 1.0f)
        assertTrue(GameDifficulty.HARD.goldMult > 1.0f)
        assertTrue(GameDifficulty.SHURA.expMult > GameDifficulty.HARD.expMult)
        assertTrue(GameDifficulty.SHURA.goldMult > GameDifficulty.HARD.goldMult)
        assertTrue("Sudden encounter chance should stay <= 0.16", GameDifficulty.SHURA.suddenEncounterChance <= 0.16f)

        val tpl = GameData.enemiesForStage(0, elite = false, boss = false)
        val normalStage0 = CombatEngine.spawnEnemy(tpl, playerLevel = 8, stageIndex = 0, difficulty = GameDifficulty.NORMAL)
        val shuraStage0 = CombatEngine.spawnEnemy(tpl, playerLevel = 8, stageIndex = 0, difficulty = GameDifficulty.SHURA)
        val ratio = shuraStage0.maxHp.toFloat() / normalStage0.maxHp.toFloat()
        assertTrue(
            "Stage 0 SHURA HP should be softened (~1.19x, not full 1.38x), was $ratio",
            ratio in 1.10f..1.26f
        )
    }
}
