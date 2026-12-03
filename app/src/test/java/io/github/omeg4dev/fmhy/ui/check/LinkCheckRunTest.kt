package io.github.omeg4dev.fmhy.ui.check

import io.github.omeg4dev.fmhy.browser.download.Hop
import io.github.omeg4dev.fmhy.browser.download.RedirectTraceResult
import io.github.omeg4dev.fmhy.browser.download.ScanError
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanVerdict
import io.github.omeg4dev.fmhy.browser.download.ServiceResult
import io.github.omeg4dev.fmhy.browser.download.TraceError
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.data.safety.Verdict
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LinkCheckRunTest {

    private class FakeDeps : LinkCheckDeps {
        val calls = mutableListOf<String>()
        var ready: Boolean = true
        var fmhyImpl: suspend (String) -> Verdict = { input ->
            Verdict(
                status = SafetyStatus.NO_DATA,
                input = input,
                normalizedUrl = if (input.startsWith("http")) input else "https://$input",
                host = "example.com",
                reason = null,
                matches = emptyList(),
            )
        }
        var traceImpl: suspend (String) -> RedirectTraceResult = { url ->
            RedirectTraceResult(
                hops = listOf(Hop(url, "example.com", 200, SafetyStatus.NO_DATA, null, false)),
                finalUrl = url,
                error = null,
            )
        }
        var lookupImpl: suspend (String) -> ServiceResult = {
            ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 70, reportUrl = "https://vt/rep")
        }
        var submitImpl: suspend (String, (Int, Int?) -> Unit) -> ServiceResult = { _, _ ->
            ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 70, reportUrl = "https://vt/rep")
        }

        override suspend fun fmhy(input: String): Verdict {
            calls += "fmhy:$input"
            return fmhyImpl(input)
        }

        override suspend fun trace(url: String): RedirectTraceResult {
            calls += "trace:$url"
            return traceImpl(url)
        }

        override fun vtReady(): Boolean = ready

        override suspend fun vtLookup(url: String): ServiceResult {
            calls += "vtLookup:$url"
            return lookupImpl(url)
        }

        override suspend fun vtSubmit(url: String, onProgress: (Int, Int?) -> Unit): ServiceResult {
            calls += "vtSubmit:$url"
            return submitImpl(url, onProgress)
        }
    }

    private fun newRun(scope: TestScope, deps: FakeDeps): LinkCheckRun =
        LinkCheckRun(scope, deps)

    @Test
    fun typedNeverCallsTraceOrVt() = runTest(StandardTestDispatcher()) {
        val deps = FakeDeps()
        val run = newRun(this, deps)

        run.typed("example.com")
        advanceUntilIdle()

        assertEquals(listOf("fmhy:example.com"), deps.calls)
        val state = run.state.value
        assertFalse(state.deliberate)
        assertTrue(state.fmhy is StepState.Done)
        assertEquals(StepState.Idle, state.redirects)
        assertEquals(VtStepState.Idle, state.vt)
        assertNull(state.vtUrl)

        run.typed("   ")
        assertEquals(CheckRunState(), run.state.value)
    }

    @Test
    fun deliberateRunsFmhyThenTraceThenVtLookupInOrder() = runTest(StandardTestDispatcher()) {
        val deps = FakeDeps()
        val run = newRun(this, deps)

        run.deliberate("https://example.com/page#frag")
        advanceUntilIdle()

        assertEquals(
            listOf(
                "fmhy:https://example.com/page#frag",
                "trace:https://example.com/page#frag",
                "vtLookup:https://example.com/page",
            ),
            deps.calls,
        )
        val state = run.state.value
        assertTrue(state.deliberate)
        assertEquals("https://example.com/page", state.vtUrl)
        assertTrue(state.fmhy is StepState.Done)
        assertTrue(state.redirects is StepState.Done)
        assertTrue(state.vt is VtStepState.Done)
    }

    @Test
    fun invalidVerdictStopsAfterFmhy() = runTest(StandardTestDispatcher()) {
        val deps = FakeDeps().apply {
            fmhyImpl = { input -> Verdict(SafetyStatus.INVALID, input, null, null, null, emptyList()) }
        }
        val run = newRun(this, deps)

        run.deliberate("not valid")
        advanceUntilIdle()

        assertEquals(listOf("fmhy:not valid"), deps.calls)
        assertTrue(run.state.value.fmhy is StepState.Done)
        assertEquals(StepState.Idle, run.state.value.redirects)
        assertEquals(VtStepState.Idle, run.state.value.vt)
    }

    @Test
    fun vtReadyFalseSetsNoKeyAndMakesNoVtCalls() = runTest(StandardTestDispatcher()) {
        val deps = FakeDeps().apply { ready = false }
        val run = newRun(this, deps)

        run.deliberate("https://example.com")
        advanceUntilIdle()

        assertEquals(listOf("fmhy:https://example.com", "trace:https://example.com"), deps.calls)
        assertEquals(VtStepState.NoKey, run.state.value.vt)
        assertEquals("https://example.com", run.state.value.vtUrl)
    }

    @Test
    fun lookupUnknownThenSubmitEmitsProgressAndDone() = runTest(StandardTestDispatcher()) {
        val seenStates = mutableListOf<VtStepState>()
        val progressGate = CompletableDeferred<Unit>()
        val finishGate = CompletableDeferred<Unit>()
        val unknownResult = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, reportUrl = "https://vt/u")
        val doneResult = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.SUSPICIOUS, flagged = 2, engines = 72, reportUrl = "https://vt/u")

        val deps = FakeDeps().apply {
            lookupImpl = { unknownResult }
            submitImpl = { _, onProgress ->
                onProgress(10, 72)
                progressGate.await()
                onProgress(41, 72)
                finishGate.await()
                doneResult
            }
        }
        val run = newRun(this, deps)

        run.deliberate("https://example.com")
        advanceUntilIdle()
        assertEquals(VtStepState.Unknown(unknownResult), run.state.value.vt)

        run.submit()
        assertEquals(VtStepState.Running(0, null, submitting = true), run.state.value.vt)
        testScheduler.runCurrent()
        seenStates += run.state.value.vt

        progressGate.complete(Unit)
        testScheduler.runCurrent()
        seenStates += run.state.value.vt

        finishGate.complete(Unit)
        advanceUntilIdle()
        seenStates += run.state.value.vt

        assertEquals(
            listOf(
                VtStepState.Running(10, 72, submitting = true),
                VtStepState.Running(41, 72, submitting = true),
                VtStepState.Done(doneResult),
            ),
            seenStates,
        )
    }

    @Test
    fun lookupErrorLimitMapsToErrorState() = runTest(StandardTestDispatcher()) {
        val limitResult = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.LIMIT)
        val deps = FakeDeps().apply { lookupImpl = { limitResult } }
        val run = newRun(this, deps)

        run.deliberate("https://example.com")
        advanceUntilIdle()

        assertEquals(VtStepState.Error(ScanError.LIMIT, limitResult), run.state.value.vt)
    }

    @Test
    fun secondDeliberateCancelsFirstSlowTrace() = runTest(StandardTestDispatcher()) {
        val firstTraceGate = CompletableDeferred<RedirectTraceResult>()
        val deps = FakeDeps().apply {
            traceImpl = { url ->
                if (url.contains("first")) {
                    firstTraceGate.await()
                } else {
                    RedirectTraceResult(emptyList(), url, null)
                }
            }
        }
        val run = newRun(this, deps)

        run.deliberate("https://first.example")
        testScheduler.runCurrent()

        run.deliberate("https://second.example")
        advanceUntilIdle()

        firstTraceGate.complete(RedirectTraceResult(emptyList(), "https://first.example", null))
        advanceUntilIdle()

        assertEquals("https://second.example", run.state.value.input)
        assertEquals("https://second.example", (run.state.value.redirects as StepState.Done).value.finalUrl)
    }

    @Test
    fun traceThrowingProducesUnreachableAndVtStillRuns() = runTest(StandardTestDispatcher()) {
        val deps = FakeDeps().apply {
            traceImpl = { throw IllegalStateException("boom") }
        }
        val run = newRun(this, deps)

        run.deliberate("https://example.com")
        advanceUntilIdle()

        val redirects = run.state.value.redirects
        assertTrue(redirects is StepState.Done)
        assertEquals(TraceError.UNREACHABLE, (redirects as StepState.Done).value.error)
        assertTrue(run.state.value.vt is VtStepState.Done)
        assertTrue(deps.calls.contains("vtLookup:https://example.com"))
    }
}
