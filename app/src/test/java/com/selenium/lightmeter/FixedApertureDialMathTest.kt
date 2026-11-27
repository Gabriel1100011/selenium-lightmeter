package com.selenium.lightmeter

import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.components.EvNeedleMath
import com.selenium.lightmeter.ui.components.FixedApertureDialMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class FixedApertureDialMathTest {

    @Test
    fun equivalentShutterAndApertureAlignAtExactSameAngle() {
        for (inc in StopIncrement.entries) {
            val apertures = StopScales.apertureStops(inc)
            val shutters = StopScales.shutterStops(inc)
            val archStops = FixedApertureDialMath.archApertureStops(apertures)

            assertEquals("f/1.4", archStops.first().second.label)
            assertEquals("f/22", archStops.last().second.label)

            for ((_, ap) in archStops) {
                for (sh in shutters) {
                    val ev = ap.stopValue + sh.stopValue
                    val apAngle = FixedApertureDialMath.apertureAngleDeg(ap.stopValue)
                    val shAngle = FixedApertureDialMath.shutterAngleDeg(sh.stopValue, ev)
                    assertEquals(
                        "Angle mismatch for ${ap.label} + ${sh.label} at EV=$ev",
                        apAngle,
                        shAngle,
                        0.001f
                    )
                }
            }
        }
    }

    @Test
    fun allTwentyFullStopShutterLabelsAlwaysVisibleWithTangentialClearance() {
        val density = 2.75f
        val diameterDp = 350f
        val radiusPx = (diameterDp / 2f) * density
        val textSizePx = (diameterDp * 0.039f).coerceIn(10.0f, 13.5f) * density
        val shutterTextRadius = radiusPx * 0.635f
        val arcSlotPx = shutterTextRadius * (FixedApertureDialMath.DEG_PER_EV * PI / 180.0).toFloat()

        for (inc in StopIncrement.entries) {
            val majorInterval = when (inc) {
                StopIncrement.FULL -> 1
                StopIncrement.HALF -> 2
                StopIncrement.THIRD -> 3
            }
            val shutters = StopScales.shutterStops(inc)

            for (evInt in 0..18) {
                val placements = FixedApertureDialMath.computeShutterPlacements(
                    shutterStops = shutters,
                    referenceEv = evInt.toDouble(),
                    selectedShutterIndex = 7,
                    majorLabelInterval = majorInterval,
                    centerX = radiusPx,
                    centerY = radiusPx,
                    shutterTextRadius = shutterTextRadius
                )

                val shown = placements.filter { it.showLabel }
                assertEquals("All 20 full-stop shutter speeds must stay visible at EV=$evInt", 20, shown.size)

                // Verify adjacent visible tangential labels stay strictly inside their 15° arc slot
                for (i in 0 until shown.size - 1) {
                    val a = shown[i]
                    val b = shown[i + 1]
                    val angleGapDeg = abs(b.angleDeg - a.angleDeg)
                    assertEquals(FixedApertureDialMath.DEG_PER_EV, angleGapDeg, 0.01f)

                    val wA = StopScales.formatShutterCompact(shutters[a.index].label).length * textSizePx * 0.54f * 0.78f
                    val wB = StopScales.formatShutterCompact(shutters[b.index].label).length * textSizePx * 0.54f * 0.78f
                    assertTrue(
                        "Tangential labels '${shutters[a.index].label}' and '${shutters[b.index].label}' exceed arc slot $arcSlotPx",
                        (wA + wB) / 2f < arcSlotPx - 4f
                    )
                }

                // Verify ends (1/8000 and 60") never wrap over each other (< 360°)
                val totalSpanDeg = abs(shown.last().angleDeg - shown.first().angleDeg)
                assertTrue("Scale span $totalSpanDeg must leave a clear gap (< 300°)", totalSpanDeg <= 290f)
            }
        }
    }

    @Test
    fun tappingTopArchSelectsExpectedApertureStop() {
        val apertures = StopScales.apertureStops(StopIncrement.FULL)
        val archStops = FixedApertureDialMath.archApertureStops(apertures)

        val centerIdx = FixedApertureDialMath.nearestArchApertureGlobalIndex(-90f, archStops)
        assertNotNull(centerIdx)
        assertEquals("f/5.6", apertures[centerIdx!!].label)

        val wideAngle = FixedApertureDialMath.apertureAngleDeg(1.0)
        val wideIdx = FixedApertureDialMath.nearestArchApertureGlobalIndex(wideAngle, archStops)
        assertEquals("f/1.4", apertures[wideIdx!!].label)

        val stoppedDownAngle = FixedApertureDialMath.apertureAngleDeg(9.0)
        val smallIdx = FixedApertureDialMath.nearestArchApertureGlobalIndex(stoppedDownAngle, archStops)
        assertEquals("f/22", apertures[smallIdx!!].label)
    }

    @Test
    fun evNeedleMapsZeroToEighteenSymmetricallyAndClampsSafely() {
        assertEquals(-90f, EvNeedleMath.evToAngleDeg(9.0), 0.01f)
        assertEquals(-90f - EvNeedleMath.MAX_ANGLE_DEG, EvNeedleMath.evToAngleDeg(0.0), 0.01f)
        assertEquals(-90f + EvNeedleMath.MAX_ANGLE_DEG, EvNeedleMath.evToAngleDeg(18.0), 0.01f)
        assertTrue(EvNeedleMath.evToAngleDeg(-5.0) >= -90f - EvNeedleMath.MAX_ANGLE_DEG - 2f)
        assertTrue(EvNeedleMath.evToAngleDeg(24.0) <= -90f + EvNeedleMath.MAX_ANGLE_DEG + 2f)
    }
}
