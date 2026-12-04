package io.github.omeg4dev.fmhy.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class SnowLedgesTest {
    private val n = Float.NaN

    @Test
    fun fTopBarIsOneLedge() {
        val tops = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0.5f, 1f)
        assertEquals(listOf(0..7), snowLedges(tops, tolerancePx = 1f, minWidth = 2))
    }

    @Test
    fun hStemsAreTwoLedgesAndTheCrossbarGetsNone() {
        val tops = floatArrayOf(0f, 0f, 0f, 20f, 20f, 20f, 20f, 0f, 0f, 0f)
        assertEquals(listOf(0..2, 7..9), snowLedges(tops, tolerancePx = 1f, minWidth = 2))
    }

    @Test
    fun gapsWithoutInkSplitLedgesAndNarrowSpikesAreDropped() {
        val tops = floatArrayOf(n, 0f, 0f, n, 0f, n, 0.4f, 0.8f, 0f)
        assertEquals(listOf(1..2, 6..8), snowLedges(tops, tolerancePx = 1f, minWidth = 2))
    }

    @Test
    fun noInkMeansNoLedges() {
        assertEquals(emptyList<IntRange>(), snowLedges(floatArrayOf(n, n), tolerancePx = 1f, minWidth = 1))
    }
}
