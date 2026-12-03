package io.github.omeg4dev.fmhy.ui.check

import io.github.omeg4dev.fmhy.browser.download.CheckPolicy
import io.github.omeg4dev.fmhy.browser.download.RedirectTraceResult
import io.github.omeg4dev.fmhy.browser.download.ScanError
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanVerdict
import io.github.omeg4dev.fmhy.browser.download.ServiceResult
import io.github.omeg4dev.fmhy.browser.download.TraceError
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.data.safety.Verdict
import io.github.omeg4dev.fmhy.di.AppContainer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface StepState<out T> {
    data object Idle : StepState<Nothing>
    data object Running : StepState<Nothing>
    data class Done<T>(val value: T) : StepState<T>
}

sealed interface VtStepState {
    data object Idle : VtStepState
    data object NoKey : VtStepState
    data class Running(val reported: Int, val total: Int?, val submitting: Boolean) : VtStepState
    data class Done(val result: ServiceResult) : VtStepState
    data class Unknown(val result: ServiceResult) : VtStepState
    data class Error(val error: ScanError, val result: ServiceResult?) : VtStepState
}

data class CheckRunState(
    val input: String = "",
    val deliberate: Boolean = false,
    val fmhy: StepState<Verdict> = StepState.Idle,
    val redirects: StepState<RedirectTraceResult> = StepState.Idle,
    val vt: VtStepState = VtStepState.Idle,
    val vtUrl: String? = null,
)

interface LinkCheckDeps {
    suspend fun fmhy(input: String): Verdict
    suspend fun trace(url: String): RedirectTraceResult
    fun vtReady(): Boolean
    suspend fun vtLookup(url: String): ServiceResult
    suspend fun vtSubmit(url: String, onProgress: (Int, Int?) -> Unit): ServiceResult
}

class LinkCheckRun(
    private val scope: CoroutineScope,
    private val deps: LinkCheckDeps,
) {
    private val _state = MutableStateFlow(CheckRunState())
    val state: StateFlow<CheckRunState> = _state.asStateFlow()

    private var runJob: Job? = null
    private var vtJob: Job? = null

    fun typed(input: String) {
        if (input.isBlank()) {
            clear()
            return
        }
        cancelAll()
        val prevFmhy = _state.value.fmhy
        val initialFmhy = if (prevFmhy is StepState.Done) prevFmhy else StepState.Running
        _state.value = CheckRunState(
            input = input,
            deliberate = false,
            fmhy = initialFmhy,
        )
        runJob = scope.launch {
            val verdict = runFmhy(input)
            _state.update { it.copy(fmhy = StepState.Done(verdict)) }
        }
    }

    fun deliberate(input: String) {
        cancelAll()
        val prevFmhy = _state.value.fmhy
        val initialFmhy = if (prevFmhy is StepState.Done) prevFmhy else StepState.Running
        _state.value = CheckRunState(
            input = input,
            deliberate = true,
            fmhy = initialFmhy,
        )
        runJob = scope.launch {
            val verdict = runFmhy(input)
            _state.update { it.copy(fmhy = StepState.Done(verdict)) }
            val normalizedUrl = verdict.normalizedUrl
            if (verdict.status == SafetyStatus.INVALID || normalizedUrl == null) {
                return@launch
            }

            _state.update { it.copy(redirects = StepState.Running) }
            val traceResult = try {
                deps.trace(normalizedUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                RedirectTraceResult(emptyList(), null, TraceError.UNREACHABLE)
            }
            _state.update { it.copy(redirects = StepState.Done(traceResult)) }

            val targetVtUrl = CheckPolicy.pageSubmitUrl(normalizedUrl)
            if (!deps.vtReady()) {
                _state.update { it.copy(vtUrl = targetVtUrl, vt = VtStepState.NoKey) }
                return@launch
            }

            _state.update {
                it.copy(
                    vtUrl = targetVtUrl,
                    vt = VtStepState.Running(reported = 0, total = null, submitting = false),
                )
            }
            vtJob = launchVtLookup(targetVtUrl)
        }
    }

    fun submit() = startVtSubmit()

    fun rescan() = startVtSubmit()

    fun retryVt() {
        vtJob?.cancel()
        vtJob = null
        val url = _state.value.vtUrl
        if (url == null || !deps.vtReady()) {
            _state.update { it.copy(vt = VtStepState.NoKey) }
            return
        }
        _state.update { it.copy(vt = VtStepState.Running(reported = 0, total = null, submitting = false)) }
        vtJob = launchVtLookup(url)
    }

    fun clear() {
        cancelAll()
        _state.value = CheckRunState()
    }

    private fun cancelAll() {
        runJob?.cancel()
        runJob = null
        vtJob?.cancel()
        vtJob = null
    }

    private fun startVtSubmit() {
        vtJob?.cancel()
        vtJob = null
        val url = _state.value.vtUrl
        if (url == null || !deps.vtReady()) {
            _state.update { it.copy(vt = VtStepState.NoKey) }
            return
        }
        _state.update { it.copy(vt = VtStepState.Running(reported = 0, total = null, submitting = true)) }
        vtJob = scope.launch {
            val result = try {
                deps.vtSubmit(url) { reported, total ->
                    _state.update { current ->
                        if (current.vt is VtStepState.Running) {
                            current.copy(vt = VtStepState.Running(reported, total, submitting = true))
                        } else {
                            current
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            _state.update { it.copy(vt = mapVtResult(result)) }
        }
    }

    private fun launchVtLookup(url: String): Job = scope.launch {
        val result = try {
            deps.vtLookup(url)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        _state.update { it.copy(vt = mapVtResult(result)) }
    }

    private suspend fun runFmhy(input: String): Verdict = try {
        deps.fmhy(input)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        Verdict(SafetyStatus.INVALID, input, null, null, null, emptyList())
    }

    private fun mapVtResult(result: ServiceResult?): VtStepState = when {
        result == null -> VtStepState.Error(ScanError.OTHER, null)
        result.error != null -> VtStepState.Error(result.error, result)
        result.verdict == ScanVerdict.UNKNOWN -> VtStepState.Unknown(result)
        else -> VtStepState.Done(result)
    }
}

fun linkCheckDeps(container: AppContainer): LinkCheckDeps = object : LinkCheckDeps {
    override suspend fun fmhy(input: String): Verdict = container.safeGuard.check(input)
    override suspend fun trace(url: String): RedirectTraceResult = container.redirectTracer.trace(url)
    override fun vtReady(): Boolean = ScanService.VIRUSTOTAL in container.checks.prefs.value.readyServices
    override suspend fun vtLookup(url: String): ServiceResult =
        container.checks.client(ScanService.VIRUSTOTAL).lookupLink(url)
    override suspend fun vtSubmit(url: String, onProgress: (Int, Int?) -> Unit): ServiceResult =
        container.checks.submitLinkWithProgress(url, onProgress)
}
