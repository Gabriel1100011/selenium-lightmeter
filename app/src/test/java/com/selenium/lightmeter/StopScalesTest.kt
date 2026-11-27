package com.selenium.lightmeter

import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StopScalesTest {

    @Test
    fun allIncrementsCoverFullFilmRangesAndStayMonotonic() {
        for (inc in StopIncrement.entries) {
            val isos = StopScales.isoStops(inc)
            val apertures = StopScales.apertureStops(inc)
            val shutters = StopScales.shutterStops(inc)

            assertEquals(6, isos.first().iso)
            assertEquals(12800, isos.last().iso)
            assertEquals("f/1.0", apertures.first().label)
            assertEquals("f/64", apertures.last().label)
            assertEquals("1/8000", shutters.first().label)
            assertEquals("60\"", shutters.last().label)

            // ISO & Aperture stopValues strictly increase; Shutter Tv strictly decreases (fastest -> slowest)
            for (i in 1 until isos.size) {
                assertTrue(isos[i].stopValue > isos[i - 1].stopValue)
            }
            for (i in 1 until apertures.size) {
                assertTrue(apertures[i].stopValue > apertures[i - 1].stopValue)
            }
            for (i in 1 until shutters.size) {
                assertTrue(shutters[i].stopValue < shutters[i - 1].stopValue)
            }
        }
    }

    @Test
    fun compactFormattingAndEvCompLabelsAreClean() {
        assertEquals("125", StopScales.formatShutterCompact("1/125"))
        assertEquals("4\"", StopScales.formatShutterCompact("4\""))
        assertEquals("5.6", StopScales.formatApertureCompact("f/5.6"))

        assertEquals("0.0", StopScales.formatEvComp(0.0))
        assertEquals("+1", StopScales.formatEvComp(1.0))
        assertEquals("-1½", StopScales.formatEvComp(-1.5))
        assertEquals("+⅓", StopScales.formatEvComp(1.0 / 3.0))
        assertEquals("-⅔", StopScales.formatEvComp(-2.0 / 3.0))
    }

    @Test
    fun exposureCompRangeCoversMinus3ToPlus3() {
        for (inc in StopIncrement.entries) {
            val vals = StopScales.exposureCompValues(inc)
            assertEquals(-3.0, vals.first(), 0.001)
            assertEquals(+3.0, vals.last(), 0.001)
            assertEquals(0.0, vals[vals.size / 2], 0.001)
        }
    }
}
