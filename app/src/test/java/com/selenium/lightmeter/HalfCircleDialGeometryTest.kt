package com.selenium.lightmeter

import com.selenium.lightmeter.domain.ExposureMath
import com.selenium.lightmeter.domain.StopIncrement
import com.selenium.lightmeter.domain.StopScales
import com.selenium.lightmeter.ui.components.DialEdge
import com.selenium.lightmeter.ui.components.DialRect
import com.selenium.lightmeter.ui.components.HalfCircleDialGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HalfCircleDialGeometryTest {

    private fun approxTextWidth(label: String, textSizePx: Float): Float {
        // Approximate condensed monospace glyph width (~0.56 * textSize per char)
        return label.length * textSizePx * 0.56f
    }

    private fun assertNoOverlapForScale(
        edge: DialEdge,
        labels: List<String>,
        degreesPerStep: Float,
        majorInterval: Int,
        radiusPx: Float,
        labelRadiusFraction: Float,
        textSizePx: Float
    ) {
        val centerX = if (edge == DialEdge.LEFT) 0f else radiusPx + 30f
        val centerY = radiusPx
        val canvasWidth = radiusPx + 30f
        val labelRadius = radiusPx * 0.94f * 0.88f * labelRadiusFraction
        val widths = labels.map { approxTextWidth(it, textSizePx) }
        val labelHeight = textSizePx * 0.95f
        val slotMargin = 16f
        val clearance = 8f

        for (selectedIdx in labels.indices) {
            val placements = HalfCircleDialGeometry.computeArcPlacements(
                edge = edge,
                tickCount = labels.size,
                animatedStep = selectedIdx.toFloat(),
                selectedIndex = selectedIdx,
                degreesPerStep = degreesPerStep,
                majorLabelInterval = majorInterval,
                centerX = centerX,
                centerY = centerY,
                canvasWidth = canvasWidth,
                labelRadius = labelRadius,
                labelWidths = widths,
                labelHeight = labelHeight,
                slotMarginPx = slotMargin,
                minClearancePx = clearance
            )

            val shown = placements.filter { it.showLabel }
            assertTrue("Expected at least 1 visible label at idx=$selectedIdx", shown.isNotEmpty())

            // Verify selected major stop is always shown
            if (selectedIdx % majorInterval == 0) {
                val currentPlacement = placements.firstOrNull { it.isCurrent }
                assertTrue("Current major stop $selectedIdx (${labels[selectedIdx]}) must be shown", currentPlacement?.showLabel == true)
            }

            // Build rects with zero extra padding to assert strict non-intersection
            val rects = shown.map { p ->
                val hw = widths[p.index] / 2f
                val hh = labelHeight / 2f
                DialRect(p.labelX - hw, p.labelY - hh, p.labelX + hw, p.labelY + hh)
            }

            for (i in rects.indices) {
                val r = rects[i]
                if (edge == DialEdge.LEFT) {
                    assertTrue("Label '${labels[shown[i].index]}' clipped left slot: ${r.left}", r.left >= slotMargin - 0.1f)
                } else {
                    assertTrue("Label '${labels[shown[i].index]}' clipped right slot: ${r.right} > $canvasWidth", r.right <= canvasWidth - slotMargin + 0.1f)
                }
                for (j in i + 1 until rects.size) {
                    assertFalse(
                        "Labels '${labels[shown[i].index]}' and '${labels[shown[j].index]}' overlap at selectedIdx=$selectedIdx",
                        rects[i].overlaps(rects[j])
                    )
                }
            }
        }
    }

    @Test
    fun isoApertureShutterNeverOverlapAcrossAllIncrementsAndEdges() {
        val density = 2.75f
        for (inc in StopIncrement.entries) {
            val majorInterval = when (inc) {
                StopIncrement.FULL -> 1
                StopIncrement.HALF -> 2
                StopIncrement.THIRD -> 3
            }
            val primaryStep = when (inc) {
                StopIncrement.FULL -> 26f
                StopIncrement.HALF -> 17f
                StopIncrement.THIRD -> 13f
            }
            val isoStep = when (inc) {
                StopIncrement.FULL -> 28f
                StopIncrement.HALF -> 18f
                StopIncrement.THIRD -> 14f
            }

            val isoLabels = StopScales.isoStops(inc).map { it.label }
            val apLabels = StopScales.apertureStops(inc).map { StopScales.formatApertureCompact(it.label) }
            val shLabels = StopScales.shutterStops(inc).map { StopScales.formatShutterCompact(it.label) }

            for (edge in DialEdge.entries) {
                assertNoOverlapForScale(
                    edge = edge,
                    labels = isoLabels,
                    degreesPerStep = isoStep,
                    majorInterval = majorInterval,
                    radiusPx = 70f * density,
                    labelRadiusFraction = 0.68f,
                    textSizePx = 9.5f * density
                )
                assertNoOverlapForScale(
                    edge = edge,
                    labels = apLabels,
                    degreesPerStep = primaryStep,
                    majorInterval = majorInterval,
                    radiusPx = 110f * density,
                    labelRadiusFraction = 0.68f,
                    textSizePx = 11.5f * density
                )
                assertNoOverlapForScale(
                    edge = edge,
                    labels = shLabels,
                    degreesPerStep = primaryStep,
                    majorInterval = majorInterval,
                    radiusPx = 110f * density,
                    labelRadiusFraction = 0.68f,
                    textSizePx = 11.5f * density
                )
            }
        }
    }

    @Test
    fun coupledDialRingsNeverOverlapAcrossAllIncrements() {
        val density = 2.75f
        val radiusPx = 114f * density
        val textSizePx = 10.5f * density
        for (inc in StopIncrement.entries) {
            val eval = ExposureMath.evaluateExposure(
                ev100 = 8.2,
                iso = 100,
                dialedAperture = StopScales.nearestAperture(5.0, inc),
                dialedShutter = StopScales.nearestShutter(6.0, inc),
                increment = inc
            )
            val stepDeg = if (eval.equivalentPairs.size <= 16) 25f else 22f
            val shLabels = eval.equivalentPairs.map { StopScales.formatShutterCompact(it.shutter.label) }
            val apLabels = eval.equivalentPairs.map { StopScales.formatApertureCompact(it.aperture.label) }

            assertNoOverlapForScale(
                edge = DialEdge.RIGHT,
                labels = shLabels,
                degreesPerStep = stepDeg,
                majorInterval = 1,
                radiusPx = radiusPx,
                labelRadiusFraction = 0.775f / (0.94f * 0.88f),
                textSizePx = textSizePx
            )
            assertNoOverlapForScale(
                edge = DialEdge.RIGHT,
                labels = apLabels,
                degreesPerStep = stepDeg,
                majorInterval = 1,
                radiusPx = radiusPx,
                labelRadiusFraction = 0.515f / (0.94f * 0.88f),
                textSizePx = textSizePx
            )
        }
    }

    @Test
    fun leftAndRightEdgesMirrorSymmetricallyAroundWitnessCenter() {
        val widths = List(12) { 28f }
        val left = HalfCircleDialGeometry.computeArcPlacements(
            edge = DialEdge.LEFT,
            tickCount = 12,
            animatedStep = 5f,
            selectedIndex = 5,
            degreesPerStep = 26f,
            majorLabelInterval = 1,
            centerX = 0f,
            centerY = 250f,
            canvasWidth = 280f,
            labelRadius = 150f,
            labelWidths = widths,
            labelHeight = 26f
        )
        val right = HalfCircleDialGeometry.computeArcPlacements(
            edge = DialEdge.RIGHT,
            tickCount = 12,
            animatedStep = 5f,
            selectedIndex = 5,
            degreesPerStep = 26f,
            majorLabelInterval = 1,
            centerX = 280f,
            centerY = 250f,
            canvasWidth = 280f,
            labelRadius = 150f,
            labelWidths = widths,
            labelHeight = 26f
        )
        assertEquals(left.size, right.size)
        for (i in left.indices) {
            assertEquals(left[i].index, right[i].index)
            assertEquals(left[i].showLabel, right[i].showLabel)
            assertEquals(left[i].labelY, right[i].labelY, 0.01f)
            assertEquals(left[i].labelX, 280f - right[i].labelX, 0.01f)
        }
    }
}
