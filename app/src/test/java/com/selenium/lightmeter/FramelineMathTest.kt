package com.selenium.lightmeter

import com.selenium.lightmeter.domain.FramelineOption
import com.selenium.lightmeter.ui.components.FramelineMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FramelineMathTest {

    @Test
    fun framelineOptionsMatchRequestedFocalLengthsWithout28mm() {
        val labels = FramelineOption.entries.map { it.label }
        assertEquals(listOf("OFF", "35mm", "45mm", "50mm", "135mm"), labels)
        assertEquals(listOf(null, 35, 45, 50, 135), FramelineOption.entries.map { it.focalLengthMm })
    }

    @Test
    fun framelinesMaintain3To2AspectAndScaleMonotonicallyIncluding135mm() {
        val vw = 1000f
        val vh = 650f
        val camEq = 24f

        val r35 = FramelineMath.computeFramelineRect(vw, vh, camEq, 35)
        val r45 = FramelineMath.computeFramelineRect(vw, vh, camEq, 45)
        val r50 = FramelineMath.computeFramelineRect(vw, vh, camEq, 50)
        val r135 = FramelineMath.computeFramelineRect(vw, vh, camEq, 135)

        assertTrue(r35.width > r45.width)
        assertTrue(r45.width > r50.width)
        assertTrue(r50.width > r135.width)

        // Verify 135mm scales accurately relative to 50mm (not clamped at 0.24)
        assertEquals(50f / 135f, r135.width / r50.width, 0.005f)

        for (rect in listOf(r35, r45, r50, r135)) {
            assertEquals(1.5f, rect.width / rect.height, 0.001f)
            assertTrue(rect.left >= 0f && rect.right <= vw)
            assertTrue(rect.top >= 0f && rect.bottom <= vh)
        }
    }

    @Test
    fun computeZoomRatioScalesWithFocalLengthAndClampsToDeviceBounds() {
        val camEq = 24f
        assertEquals(1.0f, FramelineMath.computeZoomRatio(camEq, null, 1.0f, 8.0f), 0.001f)
        assertEquals(35f / 24f, FramelineMath.computeZoomRatio(camEq, 35, 1.0f, 8.0f), 0.001f)
        assertEquals(45f / 24f, FramelineMath.computeZoomRatio(camEq, 45, 1.0f, 8.0f), 0.001f)
        assertEquals(50f / 24f, FramelineMath.computeZoomRatio(camEq, 50, 1.0f, 8.0f), 0.001f)
        assertEquals(135f / 24f, FramelineMath.computeZoomRatio(camEq, 135, 1.0f, 8.0f), 0.001f)
        assertEquals(4.0f, FramelineMath.computeZoomRatio(camEq, 135, 1.0f, 4.0f), 0.001f)
    }
}
