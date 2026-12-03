package com.selenium.lightmeter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashMathTest {

    @Test
    fun effectiveGnScalesWithIsoAndPower() {
        val gn36At100 = FlashMath.effectiveGuideNumberMeters(36.0, 100, FlashPower.FULL)
        assertEquals(36.0, gn36At100, 0.001)

        // ISO 400 is +2 stops -> 2x Guide Number
        val gn36At400 = FlashMath.effectiveGuideNumberMeters(36.0, 400, FlashPower.FULL)
        assertEquals(72.0, gn36At400, 0.001)

        // 1/4 power is -2 stops -> 0.5x Guide Number
        val gn36At400Quarter = FlashMath.effectiveGuideNumberMeters(36.0, 400, FlashPower.QUARTER)
        assertEquals(36.0, gn36At400Quarter, 0.001)

        // 1/128 power is -7 stops -> 1 / sqrt(128)
        val gnMin = FlashMath.effectiveGuideNumberMeters(32.0, 100, FlashPower.ONE_TWENTY_EIGHTH)
        assertEquals(32.0 / kotlin.math.sqrt(128.0), gnMin, 0.001)
    }

    @Test
    fun solveApertureComputesExactAndSnapsAcrossStopIncrements() {
        // GN 28 @ ISO 100, 1/1 power, 5.0m -> exact f/5.6 -> 0 EV deviation
        val resFull = FlashMath.solveAperture(
            guideNumberIso100Meters = 28.0,
            iso = 100,
            power = FlashPower.FULL,
            distanceMeters = 5.0,
            increment = StopIncrement.FULL
        )
        assertEquals(5.6, resFull.exactAperture, 0.001)
        assertEquals("f/5.6", resFull.recommendedAperture.label)
        assertEquals(0.0, resFull.evDeviation, 0.05)
        assertFalse(resFull.isOutOfRangeLow)
        assertFalse(resFull.isOutOfRangeHigh)

        // GN 28 @ ISO 100, 1/1 power, 4.0m -> exact f/7.0 -> 1/3 stop nearest f/7.1
        val resThird = FlashMath.solveAperture(
            guideNumberIso100Meters = 28.0,
            iso = 100,
            power = FlashPower.FULL,
            distanceMeters = 4.0,
            increment = StopIncrement.THIRD
        )
        assertEquals(7.0, resThird.exactAperture, 0.001)
        assertEquals("f/7.1", resThird.recommendedAperture.label)
    }

    @Test
    fun solveApertureFlagsOutOfRangeLowAndHigh() {
        // Very weak GN at long distance -> wider than f/1.0
        val tooDark = FlashMath.solveAperture(
            guideNumberIso100Meters = 12.0,
            iso = 100,
            power = FlashPower.ONE_TWENTY_EIGHTH,
            distanceMeters = 10.0,
            increment = StopIncrement.FULL
        )
        assertTrue(tooDark.isOutOfRangeLow)
        assertEquals("f/1.0", tooDark.recommendedAperture.label)

        // Very strong GN at close distance -> tighter than f/64
        val tooBright = FlashMath.solveAperture(
            guideNumberIso100Meters = 60.0,
            iso = 1600,
            power = FlashPower.FULL,
            distanceMeters = 1.0,
            increment = StopIncrement.FULL
        )
        assertTrue(tooBright.isOutOfRangeHigh)
        assertEquals("f/64", tooBright.recommendedAperture.label)
    }
}
