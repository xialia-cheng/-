package com.example

import com.example.data.GameData
import com.example.data.GameEventsAndSkills
import com.example.engine.CombatEngine
import com.example.engine.CraftsmanAndGearEngine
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
    fun `dramatic cross-tier ring power, scale, cooldown, and MP cost scaling`() {
        val m10 = CombatEngine.ringYearPowerMultiplier(50)
        val m100 = CombatEngine.ringYearPowerMultiplier(400)
        val m1k = CombatEngine.ringYearPowerMultiplier(4_000)
        val m10k = CombatEngine.ringYearPowerMultiplier(40_000)
        val m100k = CombatEngine.ringYearPowerMultiplier(150_000)
        val m1m = CombatEngine.ringYearPowerMultiplier(1_000_000)

        assertTrue("Expected 10y in 1.0..1.25x, was $m10", m10 in 1.00f..1.25f)
        assertTrue("Expected 100y > 10y", m100 > m10)
        assertTrue("Expected 1k > 100y", m1k > m100)
        assertTrue("Expected 10k > 1k", m10k > m1k)
        assertTrue("Expected 100k >= 2.80x, was $m100k", m100k >= 2.80f && m100k > m10k)
        assertTrue("Expected 1M in 3.85x..4.75x, was $m1m", m1m in 3.85f..4.75f && m1m > m100k)

        // Verify progressive tier size & thickness differentiation + cooldown escalation
        val tiers = RingTier.entries
        for (i in 0 until tiers.lastIndex) {
            assertTrue("Expected strictly increasing visualScale", tiers[i + 1].visualScale > tiers[i].visualScale)
            assertTrue("Expected strictly increasing bandWidthMult", tiers[i + 1].bandWidthMult > tiers[i].bandWidthMult)
            if (tiers[i + 1] != RingTier.GOD_RING) {
                assertTrue("Expected non-decreasing skillCooldown", tiers[i + 1].skillCooldown >= tiers[i].skillCooldown)
            }
        }
        assertEquals(listOf(0, 1, 2, 2, 3, 4, 3), tiers.map { it.skillCooldown })
        assertEquals("百万年魂环", RingTier.MILLION_YEAR.displayName)
        assertEquals("神环", RingTier.GOD_RING.displayName)
        assertEquals(42, RingTier.GOD_RING.toothCount)
        assertEquals(3, CombatEngine.ringSkillCooldown(RingTier.MILLION_YEAR, isBonusSkill = true))

        val sk10 = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 50, 0)
        val sk10k = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 20_000, 4)
        val sk100k = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 120_000, 7)
        val sk1m = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 1_000_000, 8)
        assertTrue("Expected steep MP cost growth across tiers", sk10.mpCost < sk10k.mpCost && sk10k.mpCost < sk100k.mpCost && sk100k.mpCost < sk1m.mpCost)
    }

    @Test
    fun `v10 MP economy strictly locks ring MP cost and power to ring attributes`() {
        val sampleYears = listOf(400, 800, 2_000, 6_000, 18_000, 35_000, 65_000, 120_000, 1_000_000)
        val rings = sampleYears.mapIndexed { idx, yrs ->
            SpiritRing(
                id = "r_$idx",
                slotIndex = idx,
                years = yrs,
                element = ElementType.FIRE,
                sourceBeast = "魂兽$idx",
                skill = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, yrs, idx)
            )
        }
        val endgamePlayer = PlayerState(
            martialSoulId = "evil_phoenix",
            isEvolved = true,
            level = 95,
            maxMp = 550,
            mp = 550,
            rings = rings
        )
        val derived = CombatEngine.computeDerivedStats(endgamePlayer, ReincarnationTalents())
        assertTrue("Shrunk endgame maxMp should stay < 8000, was ${derived.maxMp}", derived.maxMp < 8000)

        val ring10k = rings[4]
        val ring100k = rings[7]
        val ring1m = rings[8]
        val cost10k = CombatEngine.effectiveMpCost(ring10k, ring10k.skill, derived.maxMp, iceFireClashActive = false)
        val cost100k = CombatEngine.effectiveMpCost(ring100k, ring100k.skill, derived.maxMp, iceFireClashActive = false)
        val cost1m = CombatEngine.effectiveMpCost(ring1m, ring1m.skill, derived.maxMp, iceFireClashActive = false)

        assertTrue("Expected tier cost scaling: 10k($cost10k) < 100k($cost100k) < 1M($cost1m)", cost10k < cost100k && cost100k < cost1m)
        assertTrue(
            "1M ring skill + Ice/Fire clash must cost more than regular cost",
            CombatEngine.effectiveMpCost(ring1m, ring1m.skill, derived.maxMp, iceFireClashActive = true) > cost1m
        )

        // Strict Lock (Item 2): Changing player level, maxMp, Spirit Bone enhance, or Soul Guides MUST NOT change ring MP cost or base multiplier
        val cost100kAtLowMp = CombatEngine.effectiveMpCost(ring100k, ring100k.skill, maxMp = 300, iceFireClashActive = false)
        val cost100kAtHugeMp = CombatEngine.effectiveMpCost(ring100k, ring100k.skill, maxMp = 50_000, iceFireClashActive = false)
        assertEquals("Ring MP cost must NEVER scale with player maxMp", cost100kAtLowMp, cost100kAtHugeMp)
        assertEquals("Ring MP cost must match regardless of player stats", cost100k, cost100kAtLowMp)

        val superBone = GameData.generateSpiritBone(stageIndex = 5, preferredElement = ElementType.FIRE).copy(enhanceLevel = 15)
        val superGuide = CraftsmanAndGearEngine.generateSoulGuide(stageIndex = 6, slotOverride = SoulGuideSlot.ATTACK, qualityOverride = SoulGuideQuality.LEGENDARY)
        val gearedPlayer = endgamePlayer.copy(
            bones = mapOf(BoneSlot.TORSO to superBone),
            soulGuides = mapOf(SoulGuideSlot.ATTACK to superGuide)
        )
        val gearedDerived = CombatEngine.computeDerivedStats(gearedPlayer, ReincarnationTalents())
        assertEquals(
            "Equipping +15 Bone & Grade-9 Soul Guide must NOT change ring MP cost",
            cost100k,
            CombatEngine.effectiveMpCost(ring100k, ring100k.skill, gearedDerived.maxMp, false)
        )

        // Upgrading a ring's OWN years across tiers with the SAME skill instance must raise anchored MP cost
        val oldRing = SpiritRing(
            id = "nurture_ring",
            slotIndex = 0,
            years = 900,
            element = ElementType.GRASS,
            sourceBeast = "百年灵藤",
            skill = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.GRASS, 900, 0)
        )
        val nurturedRing = oldRing.copy(years = 100_000)
        assertTrue(
            "Nurtured ring across tiers must demand more MP immediately",
            CombatEngine.effectiveMpCost(nurturedRing, nurturedRing.skill, derived.maxMp, false) >
                CombatEngine.effectiveMpCost(oldRing, oldRing.skill, derived.maxMp, false)
        )

        // Basic attack restores meaningfully more MP than passive per-turn regen
        val turnRegen = CombatEngine.naturalTurnMpRegen(derived.maxMp)
        val boostedTurnRegen = CombatEngine.naturalTurnMpRegen(derived.maxMp, bonusFlatRegen = 18)
        val basicRegen = CombatEngine.basicAttackMpRegen(derived.maxMp)
        val boostedBasicRegen = CombatEngine.basicAttackMpRegen(derived.maxMp, ReincarnationTalents(soulPoolLv = 5))
        assertTrue("Basic attack regen ($basicRegen) must exceed natural turn regen ($turnRegen)", basicRegen > turnRegen)
        assertEquals(turnRegen + 18, boostedTurnRegen)
        assertTrue("soulPoolLv=5 must further increase basic attack MP regen", boostedBasicRegen > basicRegen)

        // Innate and Signature art MP costs respect cost reduction and Clear Sky Hammer shatter = 0
        val hammer = GameData.soulById("clear_sky_hammer")
        val phoenix = GameData.soulById("evil_phoenix")
        assertEquals(0, CombatEngine.signatureArtMpCost(hammer, derived.maxMp))
        val rawSig = CombatEngine.signatureArtMpCost(phoenix, derived.maxMp, 0f)
        val reducedSig = CombatEngine.signatureArtMpCost(phoenix, derived.maxMp, 0.16f)
        assertTrue("Signature art should cost MP and scale down with spiritCostCtrl", rawSig > 0 && reducedSig < rawSig)
        assertTrue(CombatEngine.innateSkillMpCost(derived.maxMp, 0.16f) < CombatEngine.innateSkillMpCost(derived.maxMp, 0f))
    }

    @Test
    fun `armor penetration does not double-dip and caps at 75 percent with true-damage conversion`() {
        repeat(24) {
            val metal1m = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.METAL, 1_000_000, 8)
            assertTrue("Skill armorPenPct must not double-add tier.extraArmorPen, was ${metal1m.armorPenPct}", metal1m.armorPenPct <= 0.45f)
            assertTrue(metal1m.shieldPct <= 0.36f)
            assertTrue(metal1m.healPct <= 0.30f)
            assertTrue(metal1m.statusChance <= 0.78f)
        }

        // With high armorPenPct + 1M tier + armor shred against high-DEF target, cap keeps totalPen <= 0.75f
        val (dmgCap, _) = CombatEngine.calculateSkillHitDamage(
            atk = 1000,
            skillMultiplier = 1.0f,
            ringYears = 1_000_000,
            isSameElement = false,
            skillBonusPct = 0f,
            enemyDef = 5000,
            armorPenPct = 0.90f,
            enemyArmorShred = true,
            critChance = 0f,
            critMult = 1.65f
        )
        // With dynamic playerArmorK = max(110, atk*0.42 + lv*6.5) = 426.5 and 75% pen cap, expected ~1496 (without cap ~3850)
        assertTrue("Expected damage under 75% pen cap + 18% true dmg in 1300..1750, was $dmgCap", dmgCap in 1300..1750)

        val (dmg10y, _) = CombatEngine.calculateSkillHitDamage(
            atk = 1000,
            skillMultiplier = 1.0f,
            ringYears = 10,
            isSameElement = false,
            skillBonusPct = 0f,
            enemyDef = 5000,
            armorPenPct = 0.75f,
            enemyArmorShred = false,
            critChance = 0f,
            critMult = 1.65f
        )
        assertTrue("1M ring true-damage split ($dmgCap) must far exceed 10y ($dmg10y)", dmgCap > dmg10y * 5)
    }

    @Test
    fun `spirit spring EXP formula and all 12 reincarnation talents upgrade cost and derived bonuses`() {
        val baseExp = CombatEngine.spiritSpringCultivateExp(0, GameDifficulty.NORMAL, ReincarnationTalents())
        val stage2Shura = CombatEngine.spiritSpringCultivateExp(2, GameDifficulty.SHURA, ReincarnationTalents(fortuneHunterLv = 5))
        assertTrue(stage2Shura > baseExp * 2)

        assertEquals(listOf(3, 3, 4, 4, 5), (0..4).map { ReincarnationTalents.upgradeCost(it) })

        val basePlayer = PlayerState(
            martialSoulId = "blue_silver_grass",
            level = 50,
            maxHp = 800,
            maxMp = 260,
            baseAtk = 90,
            baseDef = 45,
            baseSpd = 24
        )
        val d0 = CombatEngine.computeDerivedStats(basePlayer, ReincarnationTalents())
        val maxedTalents = ReincarnationTalents(
            gearResonanceLv = 5,
            critMasteryLv = 5,
            elemAffinityLv = 5,
            armorBreakLv = 5,
            soulPoolLv = 5,
            spiritCostCtrlLv = 4,
            ironBodyLv = 5,
            agilityStepLv = 5,
            fortuneHunterLv = 5
        )
        val dMax = CombatEngine.computeDerivedStats(basePlayer, maxedTalents)
        assertTrue(dMax.maxHp > d0.maxHp)
        assertTrue(dMax.maxMp > d0.maxMp)
        assertTrue(dMax.def > d0.def)
        assertTrue(dMax.spd > d0.spd)
        assertTrue(dMax.critChance > d0.critChance)
        assertTrue(dMax.critMultiplier > d0.critMultiplier)
        assertTrue(dMax.dodgeChance > d0.dodgeChance)
        assertTrue(dMax.skillDmgBonus > d0.skillDmgBonus)
        assertEquals(0.06f, d0.extraArmorPen, 1e-4f)
        assertEquals(0.15f, dMax.extraArmorPen - d0.extraArmorPen, 1e-4f)
        assertEquals(0.50f, dMax.shieldBreakBonus, 1e-4f)
        assertEquals(0.20f, dMax.elemAffinityBonus, 1e-4f)
        assertEquals(0.30f, dMax.dotDmgBonus, 1e-4f)
        assertEquals(0.16f, dMax.mpCostReduction, 1e-4f)
        assertEquals(0.15f, dMax.openingShieldPct, 1e-4f)
        assertEquals(0.10f, dMax.firstStrikeCritBonus, 1e-4f)

        val spawned = CombatEngine.spawnEnemy(GameData.enemyTemplates.first(), 10, 0)
        assertEquals(0, spawned.ccImmunityTurns)
        assertEquals(2, spawned.copy(ccImmunityTurns = 2).ccImmunityTurns)
    }

    @Test
    fun `all pixel art matrices for souls, bones, hero, and beasts have exact uniform rectangular dimensions`() {
        val souls = com.example.ui.vfx.PixelSoulAndBoneArt.allSoulPixelMatrices()
        assertEquals(10, souls.size)
        souls.forEach { (id, mat) ->
            assertEquals("Soul $id row count mismatch", 24, mat.size)
            mat.forEachIndexed { r, row ->
                assertEquals("Soul $id row $r width mismatch", 24, row.length)
            }
        }

        val bones = com.example.ui.vfx.PixelSoulAndBoneArt.allBonePixelMatrices()
        assertEquals(8, bones.size)
        bones.forEach { (id, mat) ->
            val expected = if (id.startsWith("EXT_")) 22 else 20
            assertEquals("Bone $id row count mismatch", expected, mat.size)
            mat.forEachIndexed { r, row ->
                assertEquals("Bone $id row $r width mismatch", expected, row.length)
            }
        }

        val sprites = com.example.ui.vfx.PixelSprites.allHeroAndEnemyMatrices()
        assertEquals(24, sprites.size)
        sprites.forEach { (id, mat) ->
            val expected = if (id.startsWith("hero_")) 32 else 28
            assertEquals("Sprite $id row count mismatch", expected, mat.size)
            mat.forEachIndexed { r, row ->
                assertEquals("Sprite $id row $r width mismatch", expected, row.length)
            }
        }
        assertTrue(com.example.engine.VfxKind.entries.contains(com.example.engine.VfxKind.SIGNATURE_ART))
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
            "Stage 0 SHURA HP should be softened (~1.23x, not full 1.46x), was $ratio",
            ratio in 1.14f..1.30f
        )
    }

    @Test
    fun `expanded Douluo event catalog includes all 8 new zero-inflation events and gates sacrifice late`() {
        val newEventIds = setOf(
            "tang_san_hidden_weapons",
            "qibao_glaze_support",
            "clear_sky_trial_cliff",
            "polar_blizzard_cave",
            "soul_bone_black_market",
            "star_dou_beast_duel",
            "angel_statue_resonance",
            "abyssal_tide_whirlpool"
        )
        val seenAcrossChapters = mutableSetOf<String>()
        val stage3Seen = mutableSetOf<String>()

        for (stage in 0..6) {
            val basePlayer = PlayerState(level = 10 + stage * 12, currentStageIndex = stage)
            repeat(120) {
                val evt = GameEventsAndSkills.generateRandomEvent(stage, basePlayer)
                assertTrue("Event ${evt.id} must have options", evt.options.isNotEmpty())
                seenAcrossChapters += evt.id
                if (stage == 3) stage3Seen += evt.id
            }
        }
        newEventIds.forEach { id ->
            assertTrue("Expected new event $id to be reachable across chapters 0..6", id in seenAcrossChapters)
        }
        assertFalse("beast_sacrifice should no longer appear at stage 3 (gated to stage >= 5)", "beast_sacrifice" in stage3Seen)
    }

    @Test
    fun `100k and 1M rings always grant two distinct complementary skills across drop and migration`() {
        val serpentTpl = GameData.enemyTemplates.first { it.id == "sun_serpent_boss" }
        val serpent = CombatEngine.spawnEnemy(serpentTpl, 75, 4)
        val drop100k = CombatEngine.createRingDropFromEnemy(serpent, slotHint = 6)
        assertNotNull("100k ring drop must include a 2nd bonusSkill", drop100k.bonusSkill)
        assertNotEquals("100k dual skills must have distinct baseName", drop100k.skill.baseName, drop100k.bonusSkill!!.baseName)

        // Legacy 100k ring with bonusSkill == null must be auto-migrated with a complementary 2nd skill
        val legacyRing = SpiritRing(
            id = "legacy_100k",
            slotIndex = 7,
            years = 120_000,
            element = ElementType.FIRE,
            sourceBeast = "旧存档十万年魂兽",
            skill = GameEventsAndSkills.generateUniqueSkillForElement(ElementType.FIRE, 120_000, 7),
            bonusSkill = null
        )
        val migrated = GameEventsAndSkills.ensureDualSkillForRing(legacyRing)
        assertNotNull("Legacy 100k ring must receive 2nd skill on migration", migrated.bonusSkill)
        assertNotEquals(migrated.skill.baseName, migrated.bonusSkill!!.baseName)
    }

    @Test
    fun `all 12 bespoke human Spirit Master and event sprites have exact 32x32 uniform dimensions`() {
        val humans = com.example.ui.vfx.PixelHumanSprites.allHumanEnemyMatrices()
        assertEquals("Expected 12 human characters x 2 frames = 24 matrices", 24, humans.size)
        humans.forEach { (id, mat) ->
            assertEquals("Human sprite $id row count mismatch", 32, mat.size)
            mat.forEachIndexed { r, row ->
                assertEquals("Human sprite $id row $r width mismatch", 32, row.length)
            }
        }
    }

    @Test
    fun `story rivals spawn with own rings and SpiritMasterBotAi obeys MP economy and damage bounds`() {
        assertEquals(6, GameData.storyRivals.size)
        GameData.storyRivals.forEach { tpl ->
            val bot = CombatEngine.spawnEnemy(tpl, playerLevel = 12 + tpl.stageIndex * 14, stageIndex = tpl.stageIndex)
            assertTrue("${tpl.name} must be isSpiritMaster", bot.isSpiritMaster)
            assertEquals(tpl.presetRingYears.size, bot.rings.size)
            assertTrue("${tpl.name} must have positive MP pool", bot.maxMp > 0 && bot.mp == bot.maxMp)
            assertTrue("${tpl.name} must predict tactical intent", bot.intentText.isNotBlank())

            // Any 100k ring on a story rival must also have two skills
            bot.rings.filter { it.years >= 100_000 }.forEach { r ->
                assertNotNull("${tpl.name} 100k ring must have bonusSkill", r.bonusSkill)
            }

            // Simulate 8 turns of bot AI decisions: must cast skills AND weave basic attacks when MP drops
            var sim = bot
            var casts = 0
            var basics = 0
            repeat(8) {
                when (val d = com.example.engine.SpiritMasterBotAi.decideAction(sim, playerShield = 0)) {
                    is com.example.engine.BotDecision.CastRingSkill -> {
                        casts++
                        val botDmg = CombatEngine.calculateBotSkillDamage(sim.atk, d.ring, d.skill, playerDef = 60 + tpl.stageIndex * 28, enemyCursed = false)
                        val bossRef = CombatEngine.calculateEnemyDamage(sim.atk, isSpecial = true, playerDef = 60 + tpl.stageIndex * 28, enemyCursed = false)
                        assertTrue("Bot skill dmg ($botDmg) must stay balanced near boss special ($bossRef)", botDmg <= (bossRef * 1.25f).toInt() + 15)
                        val nextCds = sim.ringCooldowns.mapValues { (_, v) -> v - 1 }.filterValues { it > 0 }.toMutableMap()
                        nextCds[d.ring.slotIndex] = d.cooldownTurns
                        sim = sim.copy(mp = (sim.mp - d.mpCost).coerceAtLeast(0), ringCooldowns = nextCds, turnCounter = sim.turnCounter + 1)
                    }
                    is com.example.engine.BotDecision.BasicAttack -> {
                        basics++
                        val nextCds = sim.ringCooldowns.mapValues { (_, v) -> v - 1 }.filterValues { it > 0 }
                        sim = sim.copy(mp = (sim.mp + d.mpRegen).coerceAtMost(sim.maxMp), ringCooldowns = nextCds, turnCounter = sim.turnCounter + 1)
                    }
                }
            }
            assertTrue("${tpl.name} bot must cast at least 2 ring skills in 8 turns", casts >= 2)
            assertTrue("${tpl.name} bot must weave basic attacks for MP regen", basics >= 1)
        }
    }

    @Test
    fun `endgame 315k boss deals threatening damage to Lv94 high-DEF player and DEF still mitigates`() {
        val trialBossTpl = EnemyTemplate(
            id = "angel_trial_2",
            name = "圣光大天使残影",
            stageIndex = 6,
            isElite = false,
            isBoss = true,
            element = ElementType.LIGHT,
            baseYears = 315_000,
            hpScale = 2.65f,
            atkScale = 1.95f,
            defScale = 1.55f,
            spdBase = 34,
            spriteKey = "seraph",
            specialSkillName = "六翼神罚"
        )
        val boss = CombatEngine.spawnEnemy(trialBossTpl, playerLevel = 94, stageIndex = 6, difficulty = GameDifficulty.NORMAL)
        val normalDmg = CombatEngine.calculateEnemyDamage(
            enemyAtk = boss.atk,
            isSpecial = false,
            playerDef = 2_000,
            enemyCursed = false,
            enemyLevel = boss.level,
            enemyRingYears = boss.ringYears,
            isBoss = true
        )
        val specialDmg = CombatEngine.calculateEnemyDamage(
            enemyAtk = boss.atk,
            isSpecial = true,
            playerDef = 2_000,
            enemyCursed = false,
            enemyLevel = boss.level,
            enemyRingYears = boss.ringYears,
            isBoss = true
        )
        val higherDefDmg = CombatEngine.calculateEnemyDamage(
            enemyAtk = boss.atk,
            isSpecial = false,
            playerDef = 4_500,
            enemyCursed = false,
            enemyLevel = boss.level,
            enemyRingYears = boss.ringYears,
            isBoss = true
        )
        assertTrue("31.5万年 Boss normal hit vs 2000 DEF must be threatening (>= 850), was $normalDmg", normalDmg >= 850)
        assertTrue("31.5万年 Boss heavy hit vs 2000 DEF must be threatening (>= 1500), was $specialDmg", specialDmg >= 1500)
        assertTrue("Stacking DEF (4500 vs 2000) must still noticeably reduce damage ($higherDefDmg < $normalDmg)", higherDefDmg < normalDmg)
    }

    @Test
    fun `high-year spirit bones scale for endgame, omit zero stats, and Chinese year formatting has no k suffix`() {
        val lateBone = GameData.generateSpiritBone(stageIndex = 5, preferredElement = ElementType.LIGHT)
        assertTrue("高阶魂骨应为高年限 (>= 8万年), was ${lateBone.years}", lateBone.years >= 80_000)
        assertTrue("高阶魂骨生命加成应匹配高阶数值 (>= 600), was ${lateBone.hpBonus}", lateBone.hpBonus >= 600)
        val pills = CraftsmanAndGearEngine.nonZeroBoneStatPills(lateBone)
        assertTrue("Bone must have non-zero stat pills", pills.isNotEmpty())
        pills.forEach { pill ->
            assertFalse("Zero stat should never appear in pills: $pill", pill.endsWith("+0") || pill.endsWith("+0%"))
        }

        assertEquals("9500年", CraftsmanAndGearEngine.formatYearsChinese(9_500))
        assertEquals("4.2万年", CraftsmanAndGearEngine.formatYearsChinese(42_000))
        assertEquals("8.3万年", CraftsmanAndGearEngine.formatYearsChinese(83_000))
        assertEquals("13.1万年", CraftsmanAndGearEngine.formatYearsChinese(131_000))
        assertEquals("100万年", CraftsmanAndGearEngine.formatYearsChinese(1_000_000))
        assertFalse(CraftsmanAndGearEngine.formatYearsChinese(83_000).contains("k", ignoreCase = true))
    }

    @Test
    fun `soul guides feed derived stats and craftsman enforces cost proportionality, blessing pity, and forge pity`() {
        val basePlayer = PlayerState(martialSoulId = "blue_silver_grass", level = 60, maxHp = 1200, maxMp = 350, baseAtk = 140, baseDef = 80, baseSpd = 30)
        val baseStats = CombatEngine.computeDerivedStats(basePlayer, ReincarnationTalents())

        val guides = mapOf(
            SoulGuideSlot.ATTACK to CraftsmanAndGearEngine.generateSoulGuide(stageIndex = 6, slotOverride = SoulGuideSlot.ATTACK, qualityOverride = SoulGuideQuality.EPIC),
            SoulGuideSlot.DEFENSE to CraftsmanAndGearEngine.generateSoulGuide(stageIndex = 6, slotOverride = SoulGuideSlot.DEFENSE, qualityOverride = SoulGuideQuality.EPIC),
            SoulGuideSlot.SUPPORT to CraftsmanAndGearEngine.generateSoulGuide(stageIndex = 6, slotOverride = SoulGuideSlot.SUPPORT, qualityOverride = SoulGuideQuality.EPIC),
            SoulGuideSlot.SPECIAL to CraftsmanAndGearEngine.generateSoulGuide(stageIndex = 6, slotOverride = SoulGuideSlot.SPECIAL, qualityOverride = SoulGuideQuality.LEGENDARY)
        )
        val gearedStats = CombatEngine.computeDerivedStats(basePlayer.copy(soulGuides = guides), ReincarnationTalents())
        assertTrue("Soul guides must increase ATK", gearedStats.atk > baseStats.atk)
        assertTrue("Soul guides must increase DEF", gearedStats.def > baseStats.def)
        assertTrue("Soul guides must increase HP", gearedStats.maxHp > baseStats.maxHp)
        assertTrue("Attack/Special soul guides must add armor pen", gearedStats.extraArmorPen > baseStats.extraArmorPen)
        assertTrue("Defense soul guide must add shield boost", gearedStats.shieldBoostPct > baseStats.shieldBoostPct)
        assertTrue("Support soul guide must add turn MP regen", gearedStats.turnMpRegenBonus > baseStats.turnMpRegenBonus)

        // Cost proportionality: flat multiplier gain per unit gold stays >= 95% of step 0 across +0..+14
        val sampleBone = GameData.generateSpiritBone(stageIndex = 4, preferredElement = ElementType.FIRE)
        val baseRatio = CraftsmanAndGearEngine.stepFlatDeltaRatio(0) /
            CraftsmanAndGearEngine.boneEnhanceCost(sampleBone.copy(enhanceLevel = 0)).toFloat()
        for (lv in 1 until CraftsmanAndGearEngine.MAX_ENHANCE_LEVEL) {
            val delta = CraftsmanAndGearEngine.stepFlatDeltaRatio(lv)
            val cost = CraftsmanAndGearEngine.boneEnhanceCost(sampleBone.copy(enhanceLevel = lv)).toFloat()
            val ratio = delta / cost
            assertTrue("Step +$lv -> +${lv + 1} flat gain/gold ($ratio) must stay proportional to base ($baseRatio)", ratio >= baseRatio * 0.95f)
        }

        // Failure never downgrades and accumulates blessing to 100% guaranteed success
        var lv = 7
        var blessing = 0
        var guard = 0
        while (blessing < 100 && guard < 20) {
            val res = CraftsmanAndGearEngine.attemptEnhance(lv, blessing, cost = 1000, rollPct = 99)
            if (res.succeeded) {
                assertEquals(8, res.newLevel)
                assertEquals(0, res.newBlessing)
                break
            } else {
                assertEquals("Failure must never downgrade level", lv, res.newLevel)
                assertTrue("Failure must increase blessing", res.newBlessing > blessing)
                blessing = res.newBlessing
            }
            guard++
        }
        assertEquals(100, CraftsmanAndGearEngine.effectiveSuccessRatePct(lv, 100))
        val guaranteed = CraftsmanAndGearEngine.attemptEnhance(lv, 100, cost = 1000, rollPct = 99)
        assertTrue("100% blessing must guarantee success", guaranteed.succeeded)
        assertTrue("100% blessing should report guaranteedByPity", guaranteed.guaranteedByPity)
        assertEquals(lv + 1, guaranteed.newLevel)
        assertEquals(0, guaranteed.newBlessing)

        // +10 hard cap blocks further enhancement
        val cappedOutcome = CraftsmanAndGearEngine.attemptEnhance(10, 0, cost = 1000, rollPct = 0)
        assertFalse("Enhancement must stop at +10 cap", cappedOutcome.succeeded)
        assertEquals(10, cappedOutcome.newLevel)

        // Forge pity: 5th pull guarantees >= EPIC, 10th pull guarantees LEGENDARY
        val (epicPityQ, _) = CraftsmanAndGearEngine.rollForgeQuality(epicPityCount = 4, legendaryPityCount = 4, roll0To99 = 99)
        assertTrue("5th forge must guarantee EPIC or higher, got $epicPityQ", epicPityQ == SoulGuideQuality.EPIC || epicPityQ == SoulGuideQuality.LEGENDARY)
        val (legPityQ, nextPity) = CraftsmanAndGearEngine.rollForgeQuality(epicPityCount = 0, legendaryPityCount = 9, roll0To99 = 99)
        assertEquals("10th forge must guarantee LEGENDARY", SoulGuideQuality.LEGENDARY, legPityQ)
        assertEquals(0, nextPity.first)
        assertEquals(0, nextPity.second)
    }

    @Test
    fun `canon 7th ring matches martial soul element, grants Martial Soul Avatar +50 pct stats and -15 pct same-element MP`() {
        val phoenix = GameData.soulById("evil_phoenix")
        val avatarSkill = GameEventsAndSkills.createMartialSoulAvatarSkill(phoenix.element, 55_000, phoenix.name)
        assertEquals(SkillEffectType.MARTIAL_SOUL_AVATAR, avatarSkill.effectType)
        assertEquals(phoenix.element, avatarSkill.element)

        // Even if dropped/saved with mismatched element, ensureCanonSeventhRingAndDualSkills harmonizes slot 6
        val mismatched7 = SpiritRing(
            id = "r7",
            slotIndex = 6,
            years = 55_000,
            element = ElementType.ICE,
            sourceBeast = "冰帝蝎",
            skill = GameData.generateSkillForElement(ElementType.ICE, 55_000, 6)
        )
        val harmonized = GameEventsAndSkills.ensureCanonSeventhRingAndDualSkills(
            rings = listOf(mismatched7),
            activeSoulElement = phoenix.element,
            activeSoulName = phoenix.name
        ).single()
        assertEquals(phoenix.element, harmonized.element)
        assertEquals(SkillEffectType.MARTIAL_SOUL_AVATAR, harmonized.skill.effectType)

        // Avatar grants +50% all combat stats and -15% same-element ring MP cost
        val p = PlayerState(
            martialSoulId = phoenix.id,
            level = 75,
            maxHp = 3000,
            hp = 3000,
            maxMp = 900,
            mp = 900,
            baseAtk = 360,
            baseDef = 180,
            baseSpd = 40,
            rings = listOf(harmonized)
        )
        val baseStats = CombatEngine.computeDerivedStats(p, ReincarnationTalents(), avatarActive = false)
        val avatarStats = CombatEngine.computeDerivedStats(p, ReincarnationTalents(), avatarActive = true)
        assertTrue("Avatar must boost maxHp by ~50%", avatarStats.maxHp >= (baseStats.maxHp * 1.45f).toInt())
        assertTrue("Avatar must boost atk by ~50%", avatarStats.atk >= (baseStats.atk * 1.45f).toInt())
        assertTrue("Avatar must boost def by ~50%", avatarStats.def >= (baseStats.def * 1.45f).toInt())
        assertTrue("Avatar must boost spd by ~50%", avatarStats.spd >= (baseStats.spd * 1.45f).toInt())

        val fireSkill = GameData.generateSkillForElement(ElementType.FIRE, 25_000, 3)
        val fireRing = SpiritRing("rf", 3, 25_000, ElementType.FIRE, null, "火猿", fireSkill)
        val normalMp = CombatEngine.finalRingMpCost(fireRing, fireSkill, avatarStats, false, isBonusSkill = false, avatarActive = false, activeSoulElement = phoenix.element)
        val discountedMp = CombatEngine.finalRingMpCost(fireRing, fireSkill, avatarStats, false, isBonusSkill = false, avatarActive = true, activeSoulElement = phoenix.element)
        assertTrue("Same-element skill MP ($discountedMp) must drop ~15% under Avatar vs $normalMp", discountedMp < normalMp)

        assertEquals(5, CombatEngine.ringSkillCooldown(RingTier.TEN_THOUSAND_YEAR, isBonusSkill = false, isAvatarSkill = true))
        assertEquals(4, CombatEngine.ringSkillCooldown(RingTier.MILLION_YEAR, isBonusSkill = false, isAvatarSkill = true))
    }

    @Test
    fun `story rivals use canon fixed levels and preset skill rosters, and gear upgrades inherit 100 pct without losing +0 comparisons`() {
        val expectedLevels = mapOf(
            "dai_mubai" to 37,
            "tang_san" to 43,
            "hu_liena" to 54,
            "dugu_bo" to 92,
            "qian_renxue" to 86,
            "bibi_dong" to 99
        )
        assertEquals(expectedLevels, GameData.storyRivals.associate { (it.storyRivalId ?: it.id) to (it.fixedLevel ?: -1) })
        GameData.storyRivals.forEach { rival ->
            assertTrue("Story rival ${rival.name} must define presetSkills", !rival.presetSkills.isNullOrEmpty())
            val spawned = CombatEngine.spawnEnemy(rival, playerLevel = 100, stageIndex = 6, difficulty = GameDifficulty.NORMAL)
            assertEquals("Story rival ${rival.name} level must stay canon-fixed", rival.fixedLevel, spawned.level)
        }

        // Lossless inheritance & +0 base quality comparison
        val oldGuide = CraftsmanAndGearEngine.generateSoulGuide(stageIndex = 2, slotOverride = SoulGuideSlot.ATTACK, qualityOverride = SoulGuideQuality.COMMON)
            .copy(enhanceLevel = 8, blessing = 65)
        val betterGuide = CraftsmanAndGearEngine.generateSoulGuide(stageIndex = 6, slotOverride = SoulGuideSlot.ATTACK, qualityOverride = SoulGuideQuality.LEGENDARY)
        assertTrue(CraftsmanAndGearEngine.soulGuideBasePowerScore(betterGuide) > CraftsmanAndGearEngine.soulGuideBasePowerScore(oldGuide))
        val inheritedGuide = CraftsmanAndGearEngine.inheritSoulGuideEnhancement(betterGuide, oldGuide)
        assertEquals(8, inheritedGuide.enhanceLevel)
        assertEquals(65, inheritedGuide.blessing)

        val oldBone = GameData.generateSpiritBone(stageIndex = 1, preferredElement = ElementType.FIRE).copy(enhanceLevel = 7, blessing = 40)
        val betterBone = GameData.generateSpiritBone(stageIndex = 5, preferredElement = ElementType.FIRE)
        assertTrue(CraftsmanAndGearEngine.boneBasePowerScore(betterBone) > CraftsmanAndGearEngine.boneBasePowerScore(oldBone))
        val inheritedBone = CraftsmanAndGearEngine.inheritBoneEnhancement(betterBone, oldBone)
        assertEquals(7, inheritedBone.enhanceLevel)
        assertEquals(40, inheritedBone.blessing)
    }
}
