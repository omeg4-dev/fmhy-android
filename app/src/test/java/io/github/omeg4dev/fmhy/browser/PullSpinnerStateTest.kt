package io.github.omeg4dev.fmhy.browser

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PullSpinnerStateTest {
    private val spinner = PullSpinnerState()
    private var job: Job? = null
    private var hides = 0

    /** Like LaunchedEffect: a new input cancels the previous run. */
    private fun TestScope.state(loading: Boolean, pageVisible: Boolean, pulls: Int) {
        job?.cancel()
        job = launch { spinner.run(loading, pageVisible, pulls) { hides++ } }
        runCurrent()
    }

    @Test
    fun hidesWhenLoadingEnds() = runTest {
        state(loading = true, pageVisible = false, pulls = 1)
        assertTrue(spinner.spinning)
        state(loading = false, pageVisible = true, pulls = 1)
        assertFalse(spinner.spinning)
        assertEquals(1, hides)
    }

    @Test
    fun hidesWhenTheReloadNeverStarts() = runTest {
        state(loading = false, pageVisible = true, pulls = 0)
        hides = 0
        state(loading = false, pageVisible = true, pulls = 1)
        advanceTimeBy(PullSpinnerState.START_GRACE_MS - 1)
        assertEquals(0, hides)
        advanceTimeBy(2)
        assertEquals(1, hides)
        assertFalse(spinner.spinning)
    }

    @Test
    fun aReloadThatStartsInsideTheGraceTimeKeepsSpinning() = runTest {
        state(loading = false, pageVisible = true, pulls = 1)
        advanceTimeBy(300)
        state(loading = true, pageVisible = false, pulls = 1)
        advanceTimeBy(10_000)
        assertTrue(spinner.spinning)
        assertEquals(0, hides)
    }

    @Test
    fun hidesShortlyAfterThePageIsVisibleEvenIfLoadingNeverEnds() = runTest {
        state(loading = true, pageVisible = false, pulls = 1)
        advanceTimeBy(5_000)
        assertTrue(spinner.spinning)
        state(loading = true, pageVisible = true, pulls = 1)
        advanceTimeBy(PullSpinnerState.VISIBLE_GRACE_MS - 1)
        assertTrue(spinner.spinning)
        advanceTimeBy(2)
        assertFalse(spinner.spinning)
        assertEquals(1, hides)
    }
}
