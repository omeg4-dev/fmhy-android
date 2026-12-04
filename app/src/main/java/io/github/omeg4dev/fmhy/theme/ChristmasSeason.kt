package io.github.omeg4dev.fmhy.theme

import java.time.LocalDate
import java.time.Month

object ChristmasSeason {
    fun inSeason(date: LocalDate): Boolean =
        date.month == Month.DECEMBER || (date.month == Month.JANUARY && date.dayOfMonth <= 6)

    fun seasonYear(date: LocalDate): Int =
        if (date.month == Month.JANUARY) date.year - 1 else date.year

    fun lastSeasonYear(date: LocalDate): Int =
        if (date.monthValue == 12) date.year else date.year - 1

    fun today(): LocalDate = LocalDate.now()
}
