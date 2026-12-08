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
}
