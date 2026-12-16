package io.github.omeg4dev.fmhy.ui.check

import io.github.omeg4dev.fmhy.browser.WarningReason
import io.github.omeg4dev.fmhy.browser.download.Hop
import io.github.omeg4dev.fmhy.browser.download.HopFlag
import io.github.omeg4dev.fmhy.browser.download.RedirectTraceResult
import io.github.omeg4dev.fmhy.browser.download.ScanError
import io.github.omeg4dev.fmhy.browser.download.ScanLinks
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanText
import io.github.omeg4dev.fmhy.browser.download.ScanVerdict
import io.github.omeg4dev.fmhy.browser.download.ServiceResult
import io.github.omeg4dev.fmhy.browser.download.TraceError
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.model.Tier
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.data.safety.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckStepsTest {

    private fun entry(
        id: String = "e1",
        sectionId: String = "streaming",
        headingPath: String = "Streaming > Movies",
        tier: Tier = Tier.NORMAL,
    ) = Entry(
        id = id,
        num = 1,
        sectionId = sectionId,
        headingId = "h1",
        ord = 1,
        name = "Example",
        url = "https://example.com",
        originalUrl = null,
        description = "",
        tags = emptyList(),
        headingPath = headingPath,
        tier = tier,
        isInlineMore = false,
        isBase64 = false,
        mirrors = emptyList(),
        extraLinks = emptyList(),
        firstSeen = 0L,
        lastChanged = 0L,
        starredAt = null,
    )

    private fun verdict(
        status: SafetyStatus,
        input: String = "https://example.com",
        host: String? = "example.com",
        matches: List<Entry> = emptyList(),
        lookalikes: List<Entry> = emptyList(),
        sharedHostListedCount: Int = 0,
    ) = Verdict(
        status = status,
        input = input,
        normalizedUrl = if (status == SafetyStatus.INVALID) null else input,
        host = host,
        reason = null,
        matches = matches,
        lookalikes = lookalikes,
        sharedHostListedCount = sharedHostListedCount,
    )

    @Test
    fun fmhyToneCoversAllStatusesAndLookalikes() {
        assertEquals(StepTone.OK, fmhyTone(verdict(SafetyStatus.FMHY_SITE)))
        assertEquals(StepTone.OK, fmhyTone(verdict(SafetyStatus.STARRED)))
        assertEquals(StepTone.OK, fmhyTone(verdict(SafetyStatus.LISTED)))
        assertEquals(StepTone.OK, fmhyTone(verdict(SafetyStatus.DOMAIN_LISTED)))
        assertEquals(StepTone.OK, fmhyTone(verdict(SafetyStatus.SEARCH_ENGINE)))
        assertEquals(StepTone.WARN, fmhyTone(verdict(SafetyStatus.POTENTIALLY_UNSAFE)))
        assertEquals(StepTone.WARN, fmhyTone(verdict(SafetyStatus.NO_DATA, lookalikes = listOf(entry()))))
        assertEquals(StepTone.NEUTRAL, fmhyTone(verdict(SafetyStatus.NO_DATA)))
        assertEquals(StepTone.DANGER, fmhyTone(verdict(SafetyStatus.UNSAFE)))
        assertEquals(StepTone.NEUTRAL, fmhyTone(verdict(SafetyStatus.INVALID)))
    }

    @Test
    fun fmhyStepDisplayFormatsSummaryForRunningMatchStarredAndNoMatch() {
        val titles = mapOf("streaming" to "Streaming")
        val normalVerdict = verdict(SafetyStatus.LISTED, matches = listOf(entry(tier = Tier.NORMAL)))
        assertEquals(
            StepDisplay(StepTone.RUNNING, "Checking FMHY lists\u2026"),
            fmhyStepDisplay(StepState.Running, normalVerdict, titles),
        )
        assertEquals(
            StepDisplay(StepTone.OK, "Streaming \u203A Movies"),
            fmhyStepDisplay(StepState.Done(normalVerdict), normalVerdict, titles),
        )

        val starredVerdict = verdict(SafetyStatus.STARRED, matches = listOf(entry(tier = Tier.STAR)))
        assertEquals(
            StepDisplay(StepTone.OK, "Streaming \u203A Movies \u00B7 \u2605 Starred"),
            fmhyStepDisplay(StepState.Done(starredVerdict), starredVerdict, titles),
        )

        val noMatchVerdict = verdict(SafetyStatus.NO_DATA)
        assertEquals(
            StepDisplay(StepTone.NEUTRAL, "Not on FMHY"),
            fmhyStepDisplay(StepState.Done(noMatchVerdict), noMatchVerdict, titles),
        )
    }

    @Test
    fun redirectStepDisplayIdleAndRunning() {
        assertEquals(
            StepDisplay(StepTone.IDLE, "Runs when you press Check"),
            redirectStepDisplay(StepState.Idle, deliberate = false),
        )
        assertEquals(
            StepDisplay(StepTone.IDLE, "Waiting\u2026"),
            redirectStepDisplay(StepState.Idle, deliberate = true),
        )
        assertEquals(
            StepDisplay(StepTone.IDLE, "Not checked"),
            redirectStepDisplay(StepState.Idle, deliberate = true, verdictInvalid = true),
        )
        assertEquals(
            StepDisplay(StepTone.RUNNING, "Following redirects\u2026"),
            redirectStepDisplay(StepState.Running, deliberate = true),
        )
    }

    @Test
    fun redirectSummaryCoversErrorsCleanAndFlaggedHops() {
        assertFalse(redirectSummary(RedirectTraceResult(emptyList(), null, TraceError.INVALID)).visible)

        assertEquals(
            StepDisplay(StepTone.WARN, "Couldn't reach the site"),
            redirectSummary(RedirectTraceResult(emptyList(), null, TraceError.UNREACHABLE)),
        )
        assertEquals(
            StepDisplay(StepTone.WARN, "More than 10 redirects"),
            redirectSummary(RedirectTraceResult(emptyList(), null, TraceError.TOO_MANY)),
        )

        val singleClean = Hop("https://example.com", "example.com", 200, SafetyStatus.LISTED, null, false)
        assertEquals(
            StepDisplay(StepTone.OK, "No redirects"),
            redirectSummary(RedirectTraceResult(listOf(singleClean), "https://example.com", null)),
        )

        // Start URL flagged with 0 redirects still reports ok "No redirects".
        val singleUnsafeStart = Hop(
            "https://bad.example",
            "bad.example",
            200,
            SafetyStatus.UNSAFE,
            HopFlag("bad.example", "https://bad.example", WarningReason.UNSAFE),
            false,
        )
        assertEquals(
            StepDisplay(StepTone.OK, "No redirects"),
            redirectSummary(RedirectTraceResult(listOf(singleUnsafeStart), "https://bad.example", null)),
        )

        val hop0 = Hop("https://short.example", "short.example", 301, SafetyStatus.NO_DATA, null, false)
        val hop1 = Hop("https://mid.example", "mid.example", 302, SafetyStatus.NO_DATA, null, false)
        val hop2 = Hop("https://dest.example", "dest.example", 200, SafetyStatus.STARRED, null, false)

        assertEquals(
            StepDisplay(StepTone.OK, "1 redirect \u2192 dest.example"),
            redirectSummary(RedirectTraceResult(listOf(hop0, hop2), "https://dest.example", null)),
        )
        assertEquals(
            StepDisplay(StepTone.OK, "2 redirects \u2192 dest.example"),
            redirectSummary(RedirectTraceResult(listOf(hop0, hop1, hop2), "https://dest.example", null)),
        )

        // Flag on hop 0 alone does not warn when later hops are clean.
        assertEquals(
            StepDisplay(StepTone.OK, "1 redirect \u2192 dest.example"),
            redirectSummary(RedirectTraceResult(listOf(singleUnsafeStart, hop2), "https://dest.example", null)),
        )

        // Flag on hop after first warns (or danger if UNSAFE).
        val flaggedHop = Hop(
            "https://warn.example",
            "warn.example",
            200,
            SafetyStatus.POTENTIALLY_UNSAFE,
            HopFlag("warn.example", "https://warn.example", WarningReason.POTENTIALLY_UNSAFE),
            false,
        )
        assertEquals(
            StepDisplay(StepTone.WARN, "Redirects to warn.example \u00B7 check the path"),
            redirectSummary(RedirectTraceResult(listOf(hop0, flaggedHop), "https://warn.example", null)),
        )

        val insecureHop = Hop("http://plain.example", "plain.example", 200, SafetyStatus.NO_DATA, null, true)
        assertEquals(
            StepDisplay(StepTone.WARN, "Redirects to plain.example \u00B7 check the path"),
            redirectSummary(RedirectTraceResult(listOf(hop0, insecureHop), "http://plain.example", null)),
        )

        val unsafeHop = Hop(
            "https://evil.example",
            "evil.example",
            200,
            SafetyStatus.UNSAFE,
            HopFlag("evil.example", "https://evil.example", WarningReason.UNSAFE),
            false,
        )
        assertEquals(
            StepDisplay(StepTone.DANGER, "Redirects to evil.example \u00B7 check the path"),
            redirectSummary(RedirectTraceResult(listOf(hop0, unsafeHop), "https://evil.example", null)),
        )
    }

    @Test
    fun hopFlagLabelsMatchExpectedStrings() {
        assertEquals("Flagged: unsafe", hopFlagLabel(WarningReason.UNSAFE))
        assertEquals("Flagged: potentially unsafe", hopFlagLabel(WarningReason.POTENTIALLY_UNSAFE))
        assertEquals("Name looks like a site FMHY lists", hopFlagLabel(WarningReason.LOOKALIKE))
        assertEquals("Name looks like a listed site: fluxer.app", hopFlagLabel(WarningReason.LOOKALIKE, "fluxer.app"))
    }

    @Test
    fun vtStepDisplayCoversAllStates() {
        assertEquals(
            StepDisplay(StepTone.IDLE, "Runs when you press Check"),
            vtStepDisplay(VtStepState.Idle, deliberate = false),
        )
        assertEquals(
            StepDisplay(StepTone.IDLE, "Waiting\u2026"),
            vtStepDisplay(VtStepState.Idle, deliberate = true),
        )
        assertEquals(
            StepDisplay(StepTone.NEUTRAL, "Needs a free VirusTotal key"),
            vtStepDisplay(VtStepState.NoKey, deliberate = true),
        )
        assertEquals(
            StepDisplay(StepTone.RUNNING, "12/70 engines"),
            vtStepDisplay(VtStepState.Running(12, 70, submitting = true), deliberate = true),
        )
        assertEquals(
            StepDisplay(StepTone.RUNNING, "Submitting for scan\u2026"),
            vtStepDisplay(VtStepState.Running(0, null, submitting = true), deliberate = true),
        )
        assertEquals(
            StepDisplay(StepTone.RUNNING, "Looking up\u2026"),
            vtStepDisplay(VtStepState.Running(0, 70, submitting = false), deliberate = true),
        )

        val unknownRes = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN)
        assertEquals(
            StepDisplay(StepTone.NEUTRAL, "Nobody has scanned this link yet"),
            vtStepDisplay(VtStepState.Unknown(unknownRes), deliberate = true),
        )

        for (err in listOf(ScanError.BAD_KEY, ScanError.LIMIT, ScanError.OFFLINE, ScanError.OTHER)) {
            assertEquals(
                StepDisplay(StepTone.WARN, ScanText.error(ScanService.VIRUSTOTAL, err)),
                vtStepDisplay(VtStepState.Error(err, null), deliberate = true),
            )
        }

        val clean = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 72)
        assertEquals(
            StepDisplay(StepTone.OK, "0/72 engines flagged"),
            vtStepDisplay(VtStepState.Done(clean), deliberate = true),
        )

        val suspicious = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.SUSPICIOUS, flagged = 2, engines = 72)
        assertEquals(
            StepDisplay(StepTone.WARN, "2/72 engines flagged"),
            vtStepDisplay(VtStepState.Done(suspicious), deliberate = true),
        )

        val dangerous = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.DANGEROUS, flagged = 9, engines = 72)
        assertEquals(
            StepDisplay(StepTone.DANGER, "9/72 engines flagged"),
            vtStepDisplay(VtStepState.Done(dangerous), deliberate = true),
        )
    }

    @Test
    fun footerAndReportUrlAndCheckHostHelpers() {
        assertEquals(
            "Based on FMHY's lists and FMHY SafeGuard",
            checkResultFooter(VtStepState.Idle),
        )
        assertEquals(
            "Based on FMHY's lists and FMHY SafeGuard",
            checkResultFooter(VtStepState.NoKey),
        )
        assertEquals(
            "Based on FMHY's lists, FMHY SafeGuard and VirusTotal",
            checkResultFooter(VtStepState.Running(0, null, submitting = false)),
        )
        assertEquals(
            "Based on FMHY's lists, FMHY SafeGuard and VirusTotal",
            checkResultFooter(VtStepState.Done(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, 0, 70))),
        )

        val v = verdict(SafetyStatus.NO_DATA, input = "https://example.com/sub", host = "example.com")
        assertTrue(showCheckJustHost(v, "https://example.com/sub"))
        assertFalse(showCheckJustHost(v, "https://example.com"))

        val withReport = CheckRunState(
            input = "https://example.com",
            vt = VtStepState.Done(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, 0, 70, reportUrl = "https://vt/r"),
            ),
            vtUrl = "https://example.com",
        )
        assertEquals("https://vt/r", vtReportUrl(withReport, v))

        val withoutReport = CheckRunState(
            input = "https://example.com",
            vt = VtStepState.NoKey,
            vtUrl = "https://example.com",
        )
        assertEquals(
            ScanLinks.linkReport(ScanService.VIRUSTOTAL, "https://example.com"),
            vtReportUrl(withoutReport, v),
        )
    }
}
