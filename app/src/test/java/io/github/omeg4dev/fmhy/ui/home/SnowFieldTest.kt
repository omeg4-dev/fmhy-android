package io.github.omeg4dev.fmhy.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SnowFieldTest {

    @Test
    fun countIsStableAndDefaultsToNinety() {
        val field = SnowField(seed = 42L)
        assertEquals(90, field.count)
        assertEquals(90, field.positionsAt(0f).size)
        assertEquals(90, field.positionsAt(1.25f).size)
        assertEquals(90, field.positionsAt(2.5f).size)
    }

    @Test
    fun yIncreasesWithTimeForEveryFlakeAndMixMatchesSpec() {
        val field = SnowField(seed = 1234L)
        val p0 = field.positionsAt(0f)
        val p1 = field.positionsAt(0.5f)
        val p2 = field.positionsAt(1.5f)

        val starCount = p0.count { it.isStar }
        val roundCount = p0.count { !it.isStar }
        assertTrue("Expected ~25% star flakes, got $starCount / ${p0.size}", starCount in 18..28)
        assertTrue("Expected ~75% round flakes, got $roundCount / ${p0.size}", roundCount in 62..72)

        for (i in p0.indices) {
            assertTrue("Flake $i y did not increase from t=0 to t=0.5", p1[i].y > p0[i].y)
            assertTrue("Flake $i y did not increase from t=0.5 to t=1.5", p2[i].y > p1[i].y)
            assertTrue("Flake $i x out of 0..1 at t=0.5: ${p1[i].x}", p1[i].x in 0f..1f)
            if (p0[i].isStar) {
                assertTrue("Star flake $i arm radius out of 2.0..3.5 dp (4..7 dp span): ${p0[i].radiusDp}", p0[i].radiusDp in 2.0f..3.5f)
                val deltaDeg = abs(p1[i].angleDeg - p0[i].angleDeg) / 0.5f
                assertTrue("Star flake $i rotation speed out of 30..90 deg/s: $deltaDeg", deltaDeg in 29.9f..90.1f)
            } else {
                assertTrue("Round flake $i radiusDp out of 1.6..4.2 dp: ${p0[i].radiusDp}", p0[i].radiusDp in 1.6f..4.2f)
                assertEquals(0f, p1[i].angleDeg, 0.0001f)
            }
        }
    }

    @Test
    fun sameSeedProducesSameOutput() {
        val a = SnowField(seed = 999L)
        val b = SnowField(seed = 999L)
        assertEquals(a.positionsAt(0f), b.positionsAt(0f))
        assertEquals(a.positionsAt(1.2f), b.positionsAt(1.2f))
    }
}
