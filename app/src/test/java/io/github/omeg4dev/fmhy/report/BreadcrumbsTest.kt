package io.github.omeg4dev.fmhy.report

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class BreadcrumbsTest {
    private var fakeNow = 0L

    @Before
    fun setUp() {
        Breadcrumbs.reset()
        Breadcrumbs.clock = { fakeNow }
    }

    @After
    fun tearDown() {
        Breadcrumbs.reset()
    }

    @Test
    fun ringBufferHolds20AndSnapshotReturnsLast15OldestFirstFormatted() {
        for (i in 1..25) {
            fakeNow = i * 1000L
            Breadcrumbs.add("ev$i")
        }

        // Snapshot at 37.3s elapsed:
        // Last 15 events are ev11 (11.0s) .. ev25 (25.0s).
        // Relative to 37.3s: ev11 -> -26.3s, ..., ev25 -> -12.3s.
        val snap = Breadcrumbs.snapshot(nowElapsed = 37_300L)

        assertEquals(15, snap.size)
        assertEquals("-26.3s ev11", snap.first())
        assertEquals("-12.3s ev25", snap.last())
    }

    @Test
    fun snapshotAppliesSanitizerToRenderedEvents() {
        fakeNow = 1000L
        Breadcrumbs.add("hit https://user:pass@secret.com/a")

        val snap = Breadcrumbs.snapshot(nowElapsed = 2500L)

        assertEquals(listOf("-1.5s hit <url>"), snap)
    }
}
