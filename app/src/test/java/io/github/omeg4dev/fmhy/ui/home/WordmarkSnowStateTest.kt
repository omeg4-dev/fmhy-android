package io.github.omeg4dev.fmhy.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordmarkSnowStateTest {

    private fun registerAllLetters(state: WordmarkSnowState, overlayX: Float = 10f, overlayY: Float = 20f) {
        state.setOverlayOrigin(overlayX, overlayY)
        for (i in 0 until WordmarkSnowState.LETTER_COUNT) {
            state.updateLetterPosition(i, rootX = 100f + i * 30f, rootY = 60f)
            state.updateLetterLayout(i, leftPx = 0f, rightPx = 20f, capTopOffsetPx = 5f)
        }
    }

    @Test
    fun capThinsByStepAndStopsAtFloor() {
        val state = WordmarkSnowState(seed = 1L)
        assertEquals(1.0f, state.capAmount, 0.0001f)

        val t0 = 1_000_000_000L
        state.onTap(t0)
        assertEquals(0.85f, state.capAmount, 0.0001f)

        state.onTap(t0 + 100_000_000L)
        assertEquals(0.70f, state.capAmount, 0.0001f)

        state.onTap(t0 + 200_000_000L)
        assertEquals(0.55f, state.capAmount, 0.0001f)

        state.onTap(t0 + 300_000_000L)
        assertEquals(0.40f, state.capAmount, 0.0001f)

        state.onTap(t0 + 400_000_000L)
        assertEquals(0.35f, state.capAmount, 0.0001f)

        // Further taps stay at the 0.35 floor.
        state.onTap(t0 + 500_000_000L)
        assertEquals(0.35f, state.capAmount, 0.0001f)
    }

    @Test
    fun regrowWaitsOnePointFiveSecondsThenLinearlyReachesOneOverTenSeconds() {
        val state = WordmarkSnowState(seed = 2L)
        val t0 = 10_000_000_000L
        // Tap 5 times within 4 ms to hit 0.35 floor.
        repeat(5) { idx ->
            state.onTap(t0 + idx * 1_000_000L)
        }
        val lastTap = t0 + 4_000_000L
        assertEquals(0.35f, state.capAmountAt(lastTap), 0.0001f)

        // Still 0.35 during the 1.5 s delay.
        assertEquals(0.35f, state.capAmountAt(lastTap + 1_000_000_000L), 0.0001f)
        assertEquals(0.35f, state.capAmountAt(lastTap + 1_500_000_000L), 0.0001f)

        // 5 s into the 10 s regrow (at +6.5 s): halfway between 0.35 and 1.0 -> 0.675.
        assertEquals(0.675f, state.capAmountAt(lastTap + 6_500_000_000L), 0.001f)

        // 10 s into regrow (at +11.5 s): fully regrown to 1.0.
        state.advanceCap(lastTap + 11_500_000_000L)
        assertEquals(1.0f, state.capAmount, 0.0001f)

        // Tapping mid-regrow reduces from the current regrown value and resets the 1.5 s delay.
        val tap2 = lastTap + 12_000_000_000L
        state.onTap(tap2) // 0.85
        state.onTap(tap2 + 1_000_000L) // 0.70
        val tap2End = tap2 + 1_000_000L
        val midRegrow = tap2End + 6_500_000_000L // halfway 0.70 -> 1.0 = 0.85
        assertEquals(0.85f, state.capAmountAt(midRegrow), 0.001f)
        state.onTap(midRegrow)
        assertEquals(0.70f, state.capAmount, 0.001f)
        assertEquals(0.70f, state.capAmountAt(midRegrow + 1_500_000_000L), 0.001f)
    }

    @Test
    fun liveFlakesAreCappedAtEightyDroppingOldest() {
        val state = WordmarkSnowState(seed = 3L)
        registerAllLetters(state)
        val t0 = 5_000_000_000L

        // Each tap spawns 12..20 flakes; 10 rapid taps always exceed 80.
        repeat(10) { idx ->
            state.onTap(t0 + idx * 10_000_000L)
        }
        assertEquals(80, state.liveFlakes.size)
        // Oldest flakes (from tap 0) must have been dropped.
        assertTrue(state.liveFlakes.all { it.spawnNanos > t0 })
        assertTrue(state.hasActiveFlakes)
    }

    @Test
    fun flakesAreRemovedAfterTheirLifetimeAndOverlayCoordinatesApplied() {
        val state = WordmarkSnowState(seed = 4L)
        registerAllLetters(state, overlayX = 10f, overlayY = 20f)
        val t0 = 1_000_000_000L

        state.onTap(t0)
        assertTrue(state.liveFlakes.size in 12..20)
        assertTrue(state.hasActiveFlakes)

        // Every flake y = rootY(60) + capTopOffsetPx(5) - overlayY(20) = 45.
        assertTrue(state.liveFlakes.all { it.spawnY == 45f })
        assertTrue(state.liveFlakes.all { it.fallDistanceDp in 140f..220f })

        // Before minimum lifetime (1.2 s), all flakes are still alive.
        assertTrue(state.stepFlakes(t0 + 1_100_000_000L))
        assertTrue(state.liveFlakes.isNotEmpty())

        // After maximum lifetime (1.8 s), all flakes are removed and loop stops.
        assertFalse(state.stepFlakes(t0 + 1_850_000_000L))
        assertTrue(state.liveFlakes.isEmpty())
        assertFalse(state.hasActiveFlakes)
    }
}
