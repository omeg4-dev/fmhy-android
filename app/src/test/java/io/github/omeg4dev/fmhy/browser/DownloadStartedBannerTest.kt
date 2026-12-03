package io.github.omeg4dev.fmhy.browser

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadStartedBannerTest {

    @Test
    fun `notice text matches downloading and wifi-waiting formats`() {
        assertEquals(
            "Downloading a.zip",
            DownloadStartedNotice("a.zip", waitsForWifi = false).text,
        )
        assertEquals(
            "Waiting for Wi-Fi: a.zip",
            DownloadStartedNotice("a.zip", waitsForWifi = true).text,
        )
    }

    @Test
    fun `autoHide hides banner after 4000 ms`() = runTest {
        val state = DownloadStartedBannerState()
        val notice = DownloadStartedNotice("a.zip", waitsForWifi = false)

        state.show(notice)
        val job = launch { state.autoHide() }
        runCurrent()

        advanceTimeBy(3_999)
        runCurrent()
        assertEquals(notice, state.current)

        advanceTimeBy(1)
        runCurrent()
        assertNull(state.current)
        job.cancel()
    }

    @Test
    fun `second show at 3000 ms restarts 4000 ms timer`() = runTest {
        val state = DownloadStartedBannerState()
        val first = DownloadStartedNotice("a.zip", waitsForWifi = false)
        val second = DownloadStartedNotice("b.zip", waitsForWifi = true)

        state.show(first)
        val job1 = launch { state.autoHide() }
        runCurrent()

        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(first, state.current)

        state.show(second)
        val job2 = launch { state.autoHide() }
        runCurrent()
        assertEquals(second, state.current)

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(second, state.current)

        advanceTimeBy(2_999)
        runCurrent()
        assertEquals(second, state.current)

        advanceTimeBy(1)
        runCurrent()
        assertNull(state.current)

        job1.cancel()
        job2.cancel()
    }

    @Test
    fun `dismiss hides immediately and prevents stale autoHide on next show`() = runTest {
        val state = DownloadStartedBannerState()
        val first = DownloadStartedNotice("a.zip", waitsForWifi = false)
        val second = DownloadStartedNotice("b.zip", waitsForWifi = false)

        state.show(first)
        assertNotNull(state.current)
        val job1 = launch { state.autoHide() }
        runCurrent()

        advanceTimeBy(1_000)
        runCurrent()
        state.dismiss()
        assertNull(state.current)

        advanceTimeBy(1_000)
        runCurrent()
        state.show(second)
        val job2 = launch { state.autoHide() }
        runCurrent()

        // t = 4000: first timer expires, must not clear second notice
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(second, state.current)

        // t = 6000: second timer expires
        advanceTimeBy(2_000)
        runCurrent()
        assertNull(state.current)

        job1.cancel()
        job2.cancel()
    }
}
