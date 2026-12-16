package io.github.omeg4dev.fmhy.browser

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ZoomPillStateTest {
    private val pill = ZoomPillState()
    private var job: Job? = null

    /** Like LaunchedEffect: a new zoom state cancels the previous run. */
    private fun TestScope.zoom(tab: Long?, level: Float) {
        job?.cancel()
        job = launch { pill.onZoom(tab, level) }
        runCurrent()
    }

    @Test
    fun hidesAfterAZoomChange() = runTest {
        zoom(1L, 1f)
        zoom(1L, 2f)
        advanceTimeBy(1_499)
        assertTrue(pill.visible)
        advanceTimeBy(2)
        assertFalse(pill.visible)
    }

    @Test
    fun tinyLastChangeRestartsTheTimer() = runTest {
        zoom(1L, 1f)
        zoom(1L, 2f)
        advanceTimeBy(600)
        zoom(1L, 2.003f)
        advanceTimeBy(1_499)
        assertTrue(pill.visible)
        advanceTimeBy(2)
        assertFalse(pill.visible)
    }

    @Test
    fun tinyChangeWhileHiddenShowsNothing() = runTest {
        zoom(1L, 1f)
        zoom(1L, 1.003f)
        assertFalse(pill.visible)
    }

    @Test
    fun tabSwitchHidesIt() = runTest {
        zoom(1L, 1f)
        zoom(1L, 2f)
        zoom(2L, 3f)
        assertFalse(pill.visible)
        zoom(null, 1f)
        assertFalse(pill.visible)
    }
}
