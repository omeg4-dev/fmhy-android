package io.github.omeg4dev.fmhy.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomMathTest {

    @Test
    fun targetScrollAndScrollDeltaPreserveContentPosition() {
        // Tapped at 100 with scroll 0, zoomed by factor 2.0
        val target = ZoomMath.targetScroll(scrollBefore = 0, tapPos = 100f, factor = 2.0f)
        assertEquals(100, target)
        assertEquals(100, ZoomMath.scrollDelta(target, currentScroll = 0))

        // Tapped at 100 with scroll 50, zoomed by factor 2.0
        val target2 = ZoomMath.targetScroll(scrollBefore = 50, tapPos = 100f, factor = 2.0f)
        assertEquals(200, target2)
        assertEquals(150, ZoomMath.scrollDelta(target2, currentScroll = 50))

        // Zoom out: tap at 100 with scroll 200, factor 0.5
        val targetOut = ZoomMath.targetScroll(scrollBefore = 200, tapPos = 100f, factor = 0.5f)
        assertEquals(50, targetOut)
        assertEquals(-150, ZoomMath.scrollDelta(targetOut, currentScroll = 200))
    }

    @Test
    fun levelAtInterpolatesGeometrically() {
        assertEquals(1.0f, ZoomMath.levelAt(1.0f, 4.0f, 0f), 0.0001f)
        assertEquals(2.0f, ZoomMath.levelAt(1.0f, 4.0f, 0.5f), 0.0001f)
        assertEquals(4.0f, ZoomMath.levelAt(1.0f, 4.0f, 1f), 0.0001f)
        assertEquals(2.0f, ZoomMath.levelAt(4.0f, 1.0f, 0.5f), 0.0001f)
        // Fractions outside 0..1 (overshooting interpolators) stay at the ends.
        assertEquals(4.0f, ZoomMath.levelAt(1.0f, 4.0f, 1.2f), 0.0001f)
        assertEquals(1.0f, ZoomMath.levelAt(1.0f, 4.0f, -0.1f), 0.0001f)
        assertEquals(2.5f, ZoomMath.levelAt(0f, 2.5f, 0.3f), 0.0001f)
    }

    @Test
    fun outOfBoundsTolerances() {
        assertTrue(ZoomMath.isZoomOutBelowNormal(0.97f))
        assertFalse(ZoomMath.isZoomOutBelowNormal(0.985f))
        assertFalse(ZoomMath.isZoomOutBelowNormal(1.0f))

        assertTrue(ZoomMath.isZoomInAboveMax(5.03f))
        assertFalse(ZoomMath.isZoomInAboveMax(5.01f))
        assertFalse(ZoomMath.isZoomInAboveMax(5.0f))
    }
}
