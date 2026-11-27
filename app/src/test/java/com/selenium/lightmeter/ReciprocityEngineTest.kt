package com.selenium.lightmeter

import com.selenium.lightmeter.domain.ReciprocityEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReciprocityEngineTest {

    @Test
    fun ilfordHp5FollowsOfficialPowerLaw() {
        val hp5 = ReciprocityEngine.findById("ilford_hp5")
        assertEquals(1.0, ReciprocityEngine.correctedSeconds(1.0, hp5), 0.01)
        // 4^1.31 ≈ 6.147s
        assertEquals(6.15, ReciprocityEngine.correctedSeconds(4.0, hp5), 0.05)
        // 10^1.31 ≈ 20.42s
        assertEquals(20.42, ReciprocityEngine.correctedSeconds(10.0, hp5), 0.05)
    }

    @Test
    fun fujiAcrosRequiresNoCorrectionUpTo120Seconds() {
        val acros = ReciprocityEngine.findById("fuji_acros2")
        assertEquals(60.0, ReciprocityEngine.correctedSeconds(60.0, acros), 0.01)
        assertEquals(120.0, ReciprocityEngine.correctedSeconds(120.0, acros), 0.01)
        // Above 120s => +0.5 stop (x 1.4142)
        assertEquals(282.84, ReciprocityEngine.correctedSeconds(200.0, acros), 0.1)
    }

    @Test
    fun customExponentRespectsUserValueAndDurationFormatting() {
        val custom = ReciprocityEngine.findById("custom")
        val corr = ReciprocityEngine.correctedSeconds(8.0, custom, customExponent = 1.5)
        // 8^1.5 = 22.63s
        assertEquals(22.63, corr, 0.05)

        assertEquals("4.5s", ReciprocityEngine.formatDuration(4.5))
        assertEquals("2m 05s", ReciprocityEngine.formatDuration(125.0))
        assertTrue(ReciprocityEngine.builtinStocks.size >= 15)
    }
}
