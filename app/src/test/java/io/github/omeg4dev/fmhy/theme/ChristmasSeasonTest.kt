package io.github.omeg4dev.fmhy.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChristmasSeasonTest {

    @Test
    fun inSeasonCoversDec1ThroughJan6() {
        assertFalse(ChristmasSeason.inSeason(LocalDate.of(2026, 11, 30)))
        assertTrue(ChristmasSeason.inSeason(LocalDate.of(2026, 12, 1)))
        assertTrue(ChristmasSeason.inSeason(LocalDate.of(2026, 12, 31)))
        assertTrue(ChristmasSeason.inSeason(LocalDate.of(2027, 1, 1)))
        assertTrue(ChristmasSeason.inSeason(LocalDate.of(2027, 1, 6)))
        assertFalse(ChristmasSeason.inSeason(LocalDate.of(2027, 1, 7)))
        assertFalse(ChristmasSeason.inSeason(LocalDate.of(2026, 7, 1)))
    }

    @Test
    fun seasonYearMapsDecemberAndEarlyJanuaryToSameSeason() {
        assertEquals(2026, ChristmasSeason.seasonYear(LocalDate.of(2026, 12, 10)))
        assertEquals(2026, ChristmasSeason.seasonYear(LocalDate.of(2027, 1, 3)))
    }

    @Test
    fun lastSeasonYearMapsOutOfSeasonAndDecemberToEndedOrCurrentSeason() {
        assertEquals(2026, ChristmasSeason.lastSeasonYear(LocalDate.of(2027, 1, 10)))
        assertEquals(2026, ChristmasSeason.lastSeasonYear(LocalDate.of(2027, 11, 30)))
        assertEquals(2026, ChristmasSeason.lastSeasonYear(LocalDate.of(2026, 12, 10)))
    }
}
