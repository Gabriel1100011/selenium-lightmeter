package com.selenium.lightmeter

import com.selenium.lightmeter.domain.ExposureMath
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ExposureMathTest {

    @Test
    fun sunny16ReflectedMetadataGivesEv15() {
        // Sunny 16: f/16 @ 1/125s @ ISO 100 => EV100 ≈ 14.97
        val ev100 = ExposureMath.reflectedEv100FromMetadata(
            apertureFNumber = 16.0,
            exposureTimeSeconds = 1.0 / 125.0,
            isoSensitivity = 100
        )
        assertEquals(14.97, ev100, 0.05)
    }

    @Test
    fun reflectedEv100IsInvariantToCameraIso() {
        // Same bright daylight captured at ISO 400 with f/16 @ 1/500s
        val evIso100 = ExposureMath.reflectedEv100FromMetadata(16.0, 1.0 / 125.0, 100)
        val evIso400 = ExposureMath.reflectedEv100FromMetadata(16.0, 1.0 / 500.0, 400)
        assertEquals(evIso100, evIso400, 0.01)
    }

    @Test
    fun incidentLuxToEv100FollowsIso2720() {
        // Direct sun ~100,000 lux with C = 250 => log2(100000 / 2.5) = log2(40000) ≈ 15.29
        val sunEv = ExposureMath.incidentEv100FromLux(100_000.0)!!
        assertEquals(15.29, sunEv, 0.02)

        // Indoor 250 lux => log2(100) ≈ 6.64
        val indoorEv = ExposureMath.incidentEv100FromLux(250.0)!!
        assertEquals(6.64, indoorEv, 0.02)

        // Non-positive lux returns null safely
        assertNull(ExposureMath.incidentEv100FromLux(0.0))
        assertNull(ExposureMath.incidentEv100FromLux(-5.0))
    }

    @Test
    fun exposureCompensationPositiveBrightensExposureByOneStop() {
        val f16 = StopScales.nearestAperture(8.0, StopIncrement.FULL) // f/16 (Av = 8)
        val s125 = StopScales.nearestShutter(7.0, StopIncrement.FULL) // 1/125 (Tv = 7)

        // At EV100 = 15, ISO 100, Comp = 0 -> recommends 1/125 at f/16
        val base = ExposureMath.evaluateExposure(
            ev100 = 15.0,
            iso = 100,
            dialedAperture = f16,
            dialedShutter = s125,
            increment = StopIncrement.FULL,
            exposureCompEv = 0.0
        )
        assertEquals("1/125", base.recommendedShutter.label)
        assertEquals(0.0, base.deviationEv, 0.01)

        // +1 EV exposure comp (more light on film) -> recommends slower shutter 1/60
        val plusOne = ExposureMath.evaluateExposure(
            ev100 = 15.0,
            iso = 100,
            dialedAperture = f16,
            dialedShutter = s125,
            increment = StopIncrement.FULL,
            exposureCompEv = +1.0
        )
        assertEquals("1/60", plusOne.recommendedShutter.label)
    }

    @Test
    fun matchNeedleDeviationSignMatchesSlrConvention() {
        // Scene requires EV 15 (f/16 @ 1/125).
        val s125 = StopScales.nearestShutter(7.0, StopIncrement.FULL)

        // Dialing f/11 (1 stop wider) lets in MORE light => +1.0 EV overexposed
        val f11 = StopScales.nearestAperture(7.0, StopIncrement.FULL)
        val over = ExposureMath.evaluateExposure(15.0, 100, f11, s125, StopIncrement.FULL)
        assertEquals(+1.0, over.deviationEv, 0.01)

        // Dialing f/22 (1 stop narrower) lets in LESS light => -1.0 EV underexposed
        val f22 = StopScales.nearestAperture(9.0, StopIncrement.FULL)
        val under = ExposureMath.evaluateExposure(15.0, 100, f22, s125, StopIncrement.FULL)
        assertEquals(-1.0, under.deviationEv, 0.01)
    }

    @Test
    fun calibrationOffsetShiftsTargetExposurePredictably() {
        val f8 = StopScales.nearestAperture(6.0, StopIncrement.FULL)
        val s125 = StopScales.nearestShutter(7.0, StopIncrement.FULL)

        val uncal = ExposureMath.evaluateExposure(
            ev100 = 13.0,
            iso = 100,
            dialedAperture = f8,
            dialedShutter = s125,
            increment = StopIncrement.FULL,
            calibrationOffsetEv = 0.0
        )
        assertEquals("1/125", uncal.recommendedShutter.label)

        // +1 EV sensor calibration means scene is 1 stop brighter -> shutter shifts to 1/250
        val calPlus1 = ExposureMath.evaluateExposure(
            ev100 = 13.0,
            iso = 100,
            dialedAperture = f8,
            dialedShutter = s125,
            increment = StopIncrement.FULL,
            calibrationOffsetEv = +1.0
        )
        assertEquals("1/250", calPlus1.recommendedShutter.label)
    }

    @Test
    fun coupledEquivalentPairsAllMatchTargetEv() {
        val f56 = StopScales.nearestAperture(5.0, StopIncrement.FULL)
        val s125 = StopScales.nearestShutter(7.0, StopIncrement.FULL)

        val eval = ExposureMath.evaluateExposure(
            ev100 = 10.0,
            iso = 400, // targetEv = 12.0
            dialedAperture = f56,
            dialedShutter = s125,
            increment = StopIncrement.FULL
        )
        assertTrue("Should produce multiple equivalent pairs", eval.equivalentPairs.size >= 8)
        assertFalse(eval.isOutOfRangeLow)
        assertFalse(eval.isOutOfRangeHigh)
        for (pair in eval.equivalentPairs) {
            val sum = pair.aperture.stopValue + pair.shutter.stopValue
            assertTrue("Pair ${pair.aperture.label}/${pair.shutter.label} deviates too much", abs(sum - 12.0) <= 0.05)
        }
    }

    @Test
    fun equivalent35mmFocalLengthCalculationIsAccurate() {
        // Typical smartphone main camera: ~6.8mm physical lens on 9.8 x 7.35mm sensor (~1/1.3" class)
        val eq = ExposureMath.equivalent35mmFocalLength(
            physicalFocalLengthMm = 6.8f,
            sensorWidthMm = 9.8f,
            sensorHeightMm = 7.35f
        )
        assertEquals(24.0f, eq, 0.5f)
    }
}
