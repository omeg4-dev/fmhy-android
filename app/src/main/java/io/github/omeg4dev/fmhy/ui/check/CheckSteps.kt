package io.github.omeg4dev.fmhy.ui.check

import io.github.omeg4dev.fmhy.browser.LookalikeText
import io.github.omeg4dev.fmhy.browser.WarningReason
import io.github.omeg4dev.fmhy.browser.download.RedirectTraceResult
import io.github.omeg4dev.fmhy.browser.download.ScanLinks
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanText
import io.github.omeg4dev.fmhy.browser.download.ScanVerdict
import io.github.omeg4dev.fmhy.browser.download.TraceError
import io.github.omeg4dev.fmhy.data.model.Tier
import io.github.omeg4dev.fmhy.data.safety.SafeGuard
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.data.safety.Verdict
import java.net.URI

enum class StepTone {
    IDLE,
    RUNNING,
    OK,
    WARN,
    DANGER,
    NEUTRAL,
}

data class StepDisplay(
    val tone: StepTone,
    val summary: String,
    val visible: Boolean = true,
)

fun verdictUrlToOpen(verdict: Verdict): String =
    if (verdict.input.contains("://")) verdict.input else verdict.normalizedUrl ?: "https://${verdict.input}"

fun urlHasPath(url: String): Boolean = try {
    val p = URI(url).path
    !p.isNullOrEmpty() && p != "/"
} catch (_: Exception) {
    false
}

fun showCheckJustHost(verdict: Verdict, urlToOpen: String): Boolean =
    !verdict.host.isNullOrBlank() &&
        urlHasPath(urlToOpen) &&
        verdict.sharedHostListedCount == 0 &&
        (verdict.status == SafetyStatus.NO_DATA || verdict.status == SafetyStatus.DOMAIN_LISTED)

fun fmhyTone(verdict: Verdict): StepTone = when (verdict.status) {
    SafetyStatus.FMHY_SITE,
    SafetyStatus.STARRED,
    SafetyStatus.LISTED,
    SafetyStatus.DOMAIN_LISTED,
    SafetyStatus.SEARCH_ENGINE -> StepTone.OK
    SafetyStatus.POTENTIALLY_UNSAFE -> StepTone.WARN
    SafetyStatus.UNSAFE -> StepTone.DANGER
    SafetyStatus.NO_DATA -> if (verdict.lookalikes.isNotEmpty()) StepTone.WARN else StepTone.NEUTRAL
    SafetyStatus.INVALID -> StepTone.NEUTRAL
}

fun fmhyStepDisplay(
    step: StepState<Verdict>,
    verdict: Verdict,
    sectionTitles: Map<String, String>,
): StepDisplay {
    if (step is StepState.Running) {
        return StepDisplay(StepTone.RUNNING, "Checking FMHY lists\u2026")
    }
    val tone = fmhyTone(verdict)
    val primary = verdict.matches.firstOrNull()
    val summary = if (primary != null) {
        val crumbs = matchBreadcrumb(sectionTitles[primary.sectionId], primary.headingPath)
        val base = crumbs.joinToString(" \u203A ").ifEmpty { verdictTitle(verdict.status) }
        if (primary.tier != Tier.NORMAL) "$base \u00B7 \u2605 Starred" else base
    } else {
        verdictTitle(verdict.status)
    }
    return StepDisplay(tone, summary)
}

fun redirectSummary(result: RedirectTraceResult): StepDisplay {
    return when (result.error) {
        TraceError.INVALID -> StepDisplay(StepTone.NEUTRAL, "", visible = false)
        TraceError.UNREACHABLE -> StepDisplay(StepTone.WARN, "Couldn't reach the site")
        TraceError.TOO_MANY -> StepDisplay(StepTone.WARN, "More than 10 redirects")
        null -> {
            if (result.redirectCount == 0) {
                StepDisplay(StepTone.OK, "No redirects")
            } else {
                val afterStart = result.hops.drop(1)
                val lastHost = result.hops.lastOrNull()?.host
                    ?: result.finalUrl?.let { SafeGuard.extractHostFromUrl(it) }
                    ?: ""
                if (afterStart.any { it.flag != null || it.insecure }) {
                    val tone = if (afterStart.any { it.status == SafetyStatus.UNSAFE }) {
                        StepTone.DANGER
                    } else {
                        StepTone.WARN
                    }
                    StepDisplay(tone, "Redirects to $lastHost \u00B7 check the path")
                } else {
                    val n = result.redirectCount
                    val noun = if (n == 1) "redirect" else "redirects"
                    StepDisplay(StepTone.OK, "$n $noun \u2192 $lastHost")
                }
            }
        }
    }
}

fun redirectStepDisplay(
    step: StepState<RedirectTraceResult>,
    deliberate: Boolean,
    verdictInvalid: Boolean = false,
): StepDisplay = when (step) {
    StepState.Idle -> when {
        verdictInvalid -> StepDisplay(StepTone.IDLE, "Not checked")
        !deliberate -> StepDisplay(StepTone.IDLE, "Runs when you press Check")
        else -> StepDisplay(StepTone.IDLE, "Waiting\u2026")
    }
    StepState.Running -> StepDisplay(StepTone.RUNNING, "Following redirects\u2026")
    is StepState.Done -> redirectSummary(step.value)
}

fun hopFlagLabel(reason: WarningReason, lookalikeOf: String? = null): String = when (reason) {
    WarningReason.UNSAFE -> "Flagged: unsafe"
    WarningReason.POTENTIALLY_UNSAFE -> "Flagged: potentially unsafe"
    WarningReason.LOOKALIKE -> LookalikeText.line(lookalikeOf)
    WarningReason.FILTER_BLOCK -> "Flagged: blocked by filter"
}

fun vtStepDisplay(
    state: VtStepState,
    deliberate: Boolean,
    verdictInvalid: Boolean = false,
): StepDisplay = when (state) {
    VtStepState.Idle -> when {
        verdictInvalid -> StepDisplay(StepTone.IDLE, "Not checked")
        !deliberate -> StepDisplay(StepTone.IDLE, "Runs when you press Check")
        else -> StepDisplay(StepTone.IDLE, "Waiting\u2026")
    }
    VtStepState.NoKey -> StepDisplay(StepTone.NEUTRAL, "Needs a free VirusTotal key")
    is VtStepState.Running -> {
        val text = when {
            state.total != null && state.reported > 0 -> "${state.reported}/${state.total} engines"
            state.submitting -> "Submitting for scan\u2026"
            else -> "Looking up\u2026"
        }
        StepDisplay(StepTone.RUNNING, text)
    }
    is VtStepState.Unknown -> StepDisplay(StepTone.NEUTRAL, "Nobody has scanned this link yet")
    is VtStepState.Error -> StepDisplay(StepTone.WARN, ScanText.error(ScanService.VIRUSTOTAL, state.error))
    is VtStepState.Done -> {
        val tone = when (state.result.verdict) {
            ScanVerdict.NO_FLAGS -> StepTone.OK
            ScanVerdict.SUSPICIOUS -> StepTone.WARN
            ScanVerdict.DANGEROUS -> StepTone.DANGER
            ScanVerdict.UNKNOWN -> StepTone.NEUTRAL
        }
        val flagged = state.result.flagged ?: 0
        val engines = state.result.engines ?: 0
        StepDisplay(tone, "$flagged/$engines engines flagged")
    }
}

fun checkResultFooter(vt: VtStepState): String =
    if (vt is VtStepState.Idle || vt is VtStepState.NoKey) {
        "Based on FMHY's lists and FMHY SafeGuard"
    } else {
        "Based on FMHY's lists, FMHY SafeGuard and VirusTotal"
    }

fun vtReportUrl(state: CheckRunState, verdict: Verdict): String {
    val fromResult = when (val vt = state.vt) {
        is VtStepState.Done -> vt.result.reportUrl
        is VtStepState.Unknown -> vt.result.reportUrl
        is VtStepState.Error -> vt.result?.reportUrl
        else -> null
    }
    return fromResult ?: ScanLinks.linkReport(
        ScanService.VIRUSTOTAL,
        state.vtUrl ?: verdict.normalizedUrl ?: verdict.input,
    )
}
