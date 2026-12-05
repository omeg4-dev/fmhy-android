package io.github.omeg4dev.fmhy.ui.home

import androidx.compose.ui.graphics.Color
import io.github.omeg4dev.fmhy.theme.CHRISTMAS_PALETTE
import io.github.omeg4dev.fmhy.theme.contrastRatio
import io.github.omeg4dev.fmhy.theme.paletteColorScheme
import io.github.omeg4dev.fmhy.theme.toPureBlack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FmhyWordmarkTest {

    @Test
    fun normalCollapsedRestsAtBaseColorAndSweepsThroughWordColors() {
        val base = Color.Black
        val palette = wordmarkPalette(christmas = false, isDark = false, expanded = false, baseColor = base)

        assertEquals(List(4) { base }, palette.idle)
        assertEquals(List(4) { base }, palette.sweepStart)
        assertEquals(
            listOf(
                Color(0xFF00E5FF),
                Color(0xFF7C5CFF),
                Color(0xFFFF3EC9),
                Color(0xFFFFC14D),
            ),
            palette.sweepPeak,
        )
    }

    @Test
    fun normalExpandedRestsAtWordColors() {
        val base = Color.White
        val palette = wordmarkPalette(christmas = false, isDark = true, expanded = true, baseColor = base)

        assertEquals(palette.sweepPeak, palette.idle)
        assertEquals(List(4) { base }, palette.sweepStart)
    }

    @Test
    fun christmasAlternatesRedAndGreenInBothCollapsedAndExpanded() {
        for (isDark in listOf(false, true)) {
            val collapsed = wordmarkPalette(christmas = true, isDark = isDark, expanded = false, baseColor = Color.Gray)
            val expanded = wordmarkPalette(christmas = true, isDark = isDark, expanded = true, baseColor = Color.Gray)

            assertEquals(collapsed, expanded)
            assertEquals(4, collapsed.idle.size)
            assertEquals(collapsed.idle[0], collapsed.idle[2])
            assertEquals(collapsed.idle[1], collapsed.idle[3])
            assertNotEquals(collapsed.idle[0], collapsed.idle[1])
            assertEquals(collapsed.idle, collapsed.sweepStart)
            assertEquals(1, collapsed.sweepPeak.distinct().size)
            assertNotEquals(collapsed.idle[0], collapsed.sweepPeak[0])
            assertNotEquals(collapsed.idle[1], collapsed.sweepPeak[0])
        }
    }

    @Test
    fun christmasColorsAreReadableAgainstTopBarSurfaces() {
        val lightSurface = paletteColorScheme(CHRISTMAS_PALETTE.seed, dark = false).surface
        val lightPalette = wordmarkPalette(christmas = true, isDark = false, expanded = false, baseColor = Color.Black)
        for (color in lightPalette.idle) {
            assertTrue("Expected light idle contrast >= 4.5, was ${contrastRatio(color, lightSurface)}", contrastRatio(color, lightSurface) >= 4.5)
        }
        assertTrue(
            "Expected light shimmer contrast >= 3.0, was ${contrastRatio(lightPalette.sweepPeak[0], lightSurface)}",
            contrastRatio(lightPalette.sweepPeak[0], lightSurface) >= 3.0,
        )

        val darkScheme = paletteColorScheme(CHRISTMAS_PALETTE.seed, dark = true)
        val darkSurfaces = listOf(darkScheme.surface, darkScheme.toPureBlack().surface)
        val darkPalette = wordmarkPalette(christmas = true, isDark = true, expanded = false, baseColor = Color.White)
        for (surface in darkSurfaces) {
            for (color in darkPalette.idle) {
                assertTrue("Expected dark idle contrast >= 4.5, was ${contrastRatio(color, surface)}", contrastRatio(color, surface) >= 4.5)
            }
            assertTrue(
                "Expected dark shimmer contrast >= 4.5, was ${contrastRatio(darkPalette.sweepPeak[0], surface)}",
                contrastRatio(darkPalette.sweepPeak[0], surface) >= 4.5,
            )
        }
    }
}
