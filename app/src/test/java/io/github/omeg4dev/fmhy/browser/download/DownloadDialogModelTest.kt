package io.github.omeg4dev.fmhy.browser.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadDialogModelTest {

    private fun scanResult(
        services: List<ServiceResult>,
    ) = ScanResult(
        kind = ScanKind.LINK,
        sha256 = null,
        services = services,
        checkedAt = 1_000L,
    )

    private fun sourceStatus(
        kind: SourceKind,
        entryId: String? = "entry-1",
    ) = DownloadSourceStatus(
        kind = kind,
        isMirror = false,
        fileHost = "example.com",
        pageHost = "example.com",
        differs = false,
        fileKind = kind,
        pageKind = kind,
        entryId = entryId,
        wikiDateMs = 1_000L,
        lookalikeOf = null,
    )

    @Test
    fun `sourceTone maps all 5 source kinds`() {
        assertEquals(NoticeTone.TIP, DownloadDialogModel.sourceTone(SourceKind.STARRED))
        assertEquals(NoticeTone.TIP, DownloadDialogModel.sourceTone(SourceKind.LISTED))
        assertEquals(NoticeTone.NOTE, DownloadDialogModel.sourceTone(SourceKind.NOT_LISTED))
        assertEquals(NoticeTone.DANGER, DownloadDialogModel.sourceTone(SourceKind.UNSAFE))
        assertEquals(NoticeTone.DANGER, DownloadDialogModel.sourceTone(SourceKind.LOOKALIKE))
    }

    @Test
    fun `resultTone maps all verdicts and error-only results`() {
        val noFlags = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 90)))
        val suspicious = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.SUSPICIOUS, flagged = 2, engines = 90)))
        val dangerous = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.DANGEROUS, flagged = 10, engines = 90)))
        val unknown = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN)))
        val errorOnly = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.LIMIT)))
        val dangerousWithError = scanResult(
            listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.DANGEROUS, flagged = 5, engines = 90),
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.UNKNOWN, error = ScanError.OFFLINE),
            ),
        )

        assertEquals(NoticeTone.TIP, DownloadDialogModel.resultTone(noFlags))
        assertEquals(NoticeTone.WARNING, DownloadDialogModel.resultTone(suspicious))
        assertEquals(NoticeTone.DANGER, DownloadDialogModel.resultTone(dangerous))
        assertEquals(NoticeTone.NOTE, DownloadDialogModel.resultTone(unknown))
        assertEquals(NoticeTone.NOTE, DownloadDialogModel.resultTone(errorOnly))
        assertEquals(NoticeTone.DANGER, DownloadDialogModel.resultTone(dangerousWithError))
    }

    @Test
    fun `fileBadge extracts short uppercase extension or null`() {
        assertEquals("APK", DownloadDialogModel.fileBadge("app.apk"))
        assertNull(DownloadDialogModel.fileBadge("file"))
        assertEquals("GZ", DownloadDialogModel.fileBadge("a.tar.gz"))
        assertNull(DownloadDialogModel.fileBadge("x.verylongext"))
        assertEquals("EXE", DownloadDialogModel.fileBadge("https://h/x.exe?y=1"))
    }

    @Test
    fun `metaLine formats size and host with fallbacks`() {
        assertEquals("24.6 MB · github.com", DownloadDialogModel.metaLine("24.6 MB", "github.com"))
        assertEquals("github.com", DownloadDialogModel.metaLine(null, "github.com"))
        assertEquals("unknown site", DownloadDialogModel.metaLine(null, ""))
        assertEquals("10 MB · unknown site", DownloadDialogModel.metaLine("10 MB", "   "))
    }

    @Test
    fun `engineCount returns first valid count or null`() {
        val withEngines = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.DANGEROUS, flagged = 12, engines = 94)))
        val errorOnly = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, flagged = 0, engines = 94, error = ScanError.LIMIT)))
        val zeroEngines = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, flagged = 0, engines = 0)))

        assertEquals("12/94", DownloadDialogModel.engineCount(withEngines))
        assertNull(DownloadDialogModel.engineCount(errorOnly))
        assertNull(DownloadDialogModel.engineCount(zeroEngines))
    }

    @Test
    fun `showInSectionId returns entryId only for starred and listed`() {
        assertEquals("entry-1", DownloadDialogModel.showInSectionId(sourceStatus(SourceKind.LISTED, "entry-1")))
        assertEquals("entry-2", DownloadDialogModel.showInSectionId(sourceStatus(SourceKind.STARRED, "entry-2")))
        assertNull(DownloadDialogModel.showInSectionId(sourceStatus(SourceKind.NOT_LISTED, "entry-3")))
        assertNull(DownloadDialogModel.showInSectionId(sourceStatus(SourceKind.UNSAFE, "entry-4")))
        assertNull(DownloadDialogModel.showInSectionId(sourceStatus(SourceKind.LOOKALIKE, "entry-5")))
        assertNull(DownloadDialogModel.showInSectionId(sourceStatus(SourceKind.LISTED, null)))
    }

    @Test
    fun `checkSlot follows precedence across all states`() {
        val services = listOf(ScanService.VIRUSTOTAL)
        val result = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 94)))

        assertEquals(
            CheckSlot.Hidden,
            DownloadDialogModel.checkSlot(emptyList(), emptyList(), null, checking = false, submitting = false, sendNote = false, emphasize = false),
        )
        assertEquals(
            CheckSlot.Idle(needsKey = true, emphasized = true),
            DownloadDialogModel.checkSlot(services, emptyList(), null, checking = false, submitting = false, sendNote = false, emphasize = true),
        )
        assertEquals(
            CheckSlot.Idle(needsKey = false, emphasized = false),
            DownloadDialogModel.checkSlot(services, services, null, checking = false, submitting = false, sendNote = false, emphasize = false),
        )
        assertEquals(
            CheckSlot.SendNote,
            DownloadDialogModel.checkSlot(services, services, null, checking = false, submitting = false, sendNote = true, emphasize = false),
        )
        assertEquals(
            CheckSlot.Busy(submitting = false),
            DownloadDialogModel.checkSlot(services, services, null, checking = true, submitting = false, sendNote = false, emphasize = false),
        )
        assertEquals(
            CheckSlot.Busy(submitting = true),
            DownloadDialogModel.checkSlot(services, services, result, checking = false, submitting = true, sendNote = false, emphasize = false),
        )
        assertEquals(
            CheckSlot.Result(result),
            DownloadDialogModel.checkSlot(services, services, result, checking = false, submitting = false, sendNote = false, emphasize = false),
        )
    }

    @Test
    fun `linkCheckSubtitle reflects key availability`() {
        assertEquals("Not checked yet", DownloadDialogModel.linkCheckSubtitle(needsKey = false, firstService = ScanService.VIRUSTOTAL))
        assertEquals("Opens the VirusTotal website", DownloadDialogModel.linkCheckSubtitle(needsKey = true, firstService = ScanService.VIRUSTOTAL))
        assertEquals("Opens the Hybrid Analysis website", DownloadDialogModel.linkCheckSubtitle(needsKey = true, firstService = ScanService.HYBRID_ANALYSIS))
    }

    @Test
    fun `checkSlot keeps results without a verdict in the link check card`() {
        val services = listOf(ScanService.VIRUSTOTAL)
        val unknown = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, detail = "Nobody has scanned this link yet.")))
        val limit = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.LIMIT)))
        for (r in listOf(unknown, limit)) {
            assertEquals(
                CheckSlot.Unresolved(r),
                DownloadDialogModel.checkSlot(services, services, r, checking = false, submitting = false, sendNote = false, emphasize = false),
            )
        }
    }

    @Test
    fun `unresolvedActions puts submit first, then open website, then reports`() {
        val ready = listOf(ScanService.VIRUSTOTAL)
        val unknown = scanResult(
            listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, reportUrl = "https://vt/report")),
        )
        assertEquals(
            listOf(UnresolvedAction.Submit(ScanService.VIRUSTOTAL), UnresolvedAction.Report("https://vt/report")),
            DownloadDialogModel.unresolvedActions(unknown, ready),
        )
        // Without a VirusTotal key nothing can be submitted.
        assertEquals(listOf(UnresolvedAction.Report("https://vt/report")), DownloadDialogModel.unresolvedActions(unknown, emptyList()))

        val limit = scanResult(
            listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, reportUrl = "https://vt/report", error = ScanError.LIMIT)),
        )
        assertEquals(listOf(UnresolvedAction.OpenWebsite(ScanService.VIRUSTOTAL)), DownloadDialogModel.unresolvedActions(limit, ready))

        val other = scanResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.OTHER)))
        assertEquals(emptyList<UnresolvedAction>(), DownloadDialogModel.unresolvedActions(other, ready))
    }

    @Test
    fun `unresolvedLines names services only when there are several and adds the running note`() {
        val vt = ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, detail = "Nobody has scanned this link yet.")
        val ha = ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.UNKNOWN, error = ScanError.OFFLINE)
        assertEquals(listOf("Nobody has scanned this link yet."), DownloadDialogModel.unresolvedLines(scanResult(listOf(vt))))
        assertEquals(
            listOf("VirusTotal: Nobody has scanned this link yet.", "Hybrid Analysis: Couldn't reach Hybrid Analysis. Check your connection."),
            DownloadDialogModel.unresolvedLines(scanResult(listOf(vt, ha))),
        )
        val running = scanResult(listOf(vt)).copy(pending = listOf(PendingAnalysis(ScanService.VIRUSTOTAL, "a1", 0L)))
        assertEquals(
            listOf("Nobody has scanned this link yet.", CheckUiText.ANALYSIS_RUNNING),
            DownloadDialogModel.unresolvedLines(running),
        )
    }
}
