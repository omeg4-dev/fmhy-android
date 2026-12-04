package io.github.omeg4dev.fmhy.browser.download

import io.github.omeg4dev.fmhy.data.CheckPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckPolicyTest {

    private fun sampleItem(verdict: ScanVerdict? = null): DownloadItem {
        val check = verdict?.let {
            ScanResult(
                kind = ScanKind.FILE,
                sha256 = "dummy-sha",
                services = listOf(
                    ServiceResult(
                        service = ScanService.VIRUSTOTAL,
                        verdict = it,
                    ),
                ),
                checkedAt = 1000L,
            )
        }
        return DownloadItem(
            id = 1L,
            url = "https://example.com/file",
            fileName = "file.bin",
            check = check,
        )
    }

    @Test
    fun testAfterDownloadSpecificCases() {
        val defaultPrefs = CheckPrefs()

        // default prefs + x.apk -> (false, false, true)
        assertEquals(
            AfterDownload(hold = false, checkNow = false, keyPrompt = true),
            CheckPolicy.afterDownload("x.apk", defaultPrefs),
        )

        // default + x.pdf -> (false, false, false)
        assertEquals(
            AfterDownload(hold = false, checkNow = false, keyPrompt = false),
            CheckPolicy.afterDownload("x.pdf", defaultPrefs),
        )

        val vtKeyPrefs = CheckPrefs(virusTotalOn = true, virusTotalKey = "valid-key")

        // VT key + x.apk -> (false, true, false)
        assertEquals(
            AfterDownload(hold = false, checkNow = true, keyPrompt = false),
            CheckPolicy.afterDownload("x.apk", vtKeyPrefs),
        )

        // VT key + x.pdf -> (false, false, false)
        assertEquals(
            AfterDownload(hold = false, checkNow = false, keyPrompt = false),
            CheckPolicy.afterDownload("x.pdf", vtKeyPrefs),
        )

        // VT key + autoCheckRisky=false + x.apk -> no check: (false, false, false)
        val vtKeyNoAutoPrefs = vtKeyPrefs.copy(autoCheckRisky = false)
        assertEquals(
            AfterDownload(hold = false, checkNow = false, keyPrompt = false),
            CheckPolicy.afterDownload("x.apk", vtKeyNoAutoPrefs),
        )

        // hold + no key -> (true, false, true)
        val holdNoKeyPrefs = CheckPrefs(holdUntilChecked = true)
        assertEquals(
            AfterDownload(hold = true, checkNow = false, keyPrompt = true),
            CheckPolicy.afterDownload("x.pdf", holdNoKeyPrefs),
        )
        assertEquals(
            AfterDownload(hold = true, checkNow = false, keyPrompt = true),
            CheckPolicy.afterDownload("x.apk", holdNoKeyPrefs),
        )

        // hold + no key + keyPromptShown -> (true, false, false)
        val holdPromptShownPrefs = holdNoKeyPrefs.copy(keyPromptShown = true)
        assertEquals(
            AfterDownload(hold = true, checkNow = false, keyPrompt = false),
            CheckPolicy.afterDownload("x.pdf", holdPromptShownPrefs),
        )

        // hold + key + x.pdf -> (true, true, false)
        val holdKeyPrefs = vtKeyPrefs.copy(holdUntilChecked = true)
        assertEquals(
            AfterDownload(hold = true, checkNow = true, keyPrompt = false),
            CheckPolicy.afterDownload("x.pdf", holdKeyPrefs),
        )

        // service on but blank key counts as not ready
        val blankKeyPrefs = CheckPrefs(virusTotalOn = true, virusTotalKey = "   ")
        assertEquals(
            AfterDownload(hold = false, checkNow = false, keyPrompt = true),
            CheckPolicy.afterDownload("x.apk", blankKeyPrefs),
        )
    }

    @Test
    fun testAfterDownloadTruthTable() {
        val holds = listOf(false, true)
        val readies = listOf(false, true)
        val autoCheckRiskies = listOf(false, true)
        val checkAlls = listOf(false, true)
        val fileNames = listOf("app.apk" to true, "doc.pdf" to false)
        val keyPromptShowns = listOf(false, true)

        for (hold in holds) {
            for (ready in readies) {
                for (autoCheckRisky in autoCheckRiskies) {
                    for (checkAll in checkAlls) {
                        for ((fileName, risky) in fileNames) {
                            for (keyPromptShown in keyPromptShowns) {
                                val prefs = CheckPrefs(
                                    virusTotalOn = ready,
                                    virusTotalKey = if (ready) "key" else "",
                                    holdUntilChecked = hold,
                                    autoCheckRisky = autoCheckRisky,
                                    checkAllDownloads = checkAll,
                                    keyPromptShown = keyPromptShown,
                                )

                                val eligible = checkAll || (autoCheckRisky && risky)
                                val expectedHold = hold
                                val expectedCheckNow = ready && (hold || eligible)
                                val expectedKeyPrompt = !ready && !keyPromptShown && (eligible || hold)

                                val result = CheckPolicy.afterDownload(fileName, prefs)
                                assertEquals(
                                    "Truth table mismatch for hold=$hold, ready=$ready, autoCheckRisky=$autoCheckRisky, checkAll=$checkAll, risky=$risky, keyPromptShown=$keyPromptShown",
                                    AfterDownload(expectedHold, expectedCheckNow, expectedKeyPrompt),
                                    result,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun testRestoredStatus() {
        assertEquals(DownloadStatus.WAITING, CheckPolicy.restoredStatus(DownloadStatus.WAITING))
        assertEquals(DownloadStatus.WAITING_WIFI, CheckPolicy.restoredStatus(DownloadStatus.WAITING_WIFI))
        assertEquals(DownloadStatus.WAITING, CheckPolicy.restoredStatus(DownloadStatus.RUNNING))
        assertEquals(DownloadStatus.PAUSED, CheckPolicy.restoredStatus(DownloadStatus.PAUSED))
        assertEquals(DownloadStatus.FAILED, CheckPolicy.restoredStatus(DownloadStatus.FAILED))
        assertEquals(DownloadStatus.AWAITING_DECISION, CheckPolicy.restoredStatus(DownloadStatus.CHECKING))
        assertEquals(DownloadStatus.AWAITING_DECISION, CheckPolicy.restoredStatus(DownloadStatus.AWAITING_DECISION))
        assertEquals(DownloadStatus.FINISHED, CheckPolicy.restoredStatus(DownloadStatus.FINISHED))
    }

    @Test
    fun testNeedsExtraConfirm() {
        val itemNoCheck = sampleItem(verdict = null)
        assertFalse(CheckPolicy.needsExtraConfirm(itemNoCheck))

        val itemNoFlags = sampleItem(verdict = ScanVerdict.NO_FLAGS)
        assertFalse(CheckPolicy.needsExtraConfirm(itemNoFlags))

        val itemSuspicious = sampleItem(verdict = ScanVerdict.SUSPICIOUS)
        assertFalse(CheckPolicy.needsExtraConfirm(itemSuspicious))

        val itemUnknown = sampleItem(verdict = ScanVerdict.UNKNOWN)
        assertFalse(CheckPolicy.needsExtraConfirm(itemUnknown))

        val itemDangerous = sampleItem(verdict = ScanVerdict.DANGEROUS)
        assertTrue(CheckPolicy.needsExtraConfirm(itemDangerous))
    }

    private val vt = ScanService.VIRUSTOTAL
    private val ha = ScanService.HYBRID_ANALYSIS

    private fun result(
        vararg services: ServiceResult,
        pending: List<PendingAnalysis> = emptyList(),
        at: Long = 1L,
    ) = ScanResult(ScanKind.LINK, null, services.toList(), at, pending)

    private fun unknown(s: ScanService) = ServiceResult(s, ScanVerdict.UNKNOWN)

    @Test
    fun linkSubmitOnlyForUnknownVirusTotalWithKey() {
        assertEquals(vt, CheckPolicy.linkSubmitService(result(unknown(vt)), listOf(vt)))
        assertEquals(vt, CheckPolicy.linkSubmitService(result(unknown(ha), unknown(vt)), listOf(vt, ha)))
        assertEquals(null, CheckPolicy.linkSubmitService(result(unknown(vt)), emptyList()))
        assertEquals(null, CheckPolicy.linkSubmitService(null, listOf(vt)))
        assertEquals(null, CheckPolicy.linkSubmitService(result(unknown(ha)), listOf(vt, ha)))
        assertEquals(null, CheckPolicy.linkSubmitService(result(ServiceResult(vt, ScanVerdict.NO_FLAGS)), listOf(vt)))
        assertEquals(
            null,
            CheckPolicy.linkSubmitService(result(ServiceResult(vt, ScanVerdict.UNKNOWN, error = ScanError.LIMIT)), listOf(vt)),
        )
        assertEquals(
            null,
            CheckPolicy.linkSubmitService(result(unknown(vt), pending = listOf(PendingAnalysis(vt, "a", 1L))), listOf(vt)),
        )
    }

    @Test
    fun replaceServiceKeepsOtherServices() {
        val before = result(unknown(vt), ServiceResult(ha, ScanVerdict.NO_FLAGS), at = 1L)
        val update = result(ServiceResult(vt, ScanVerdict.SUSPICIOUS, flagged = 2, engines = 90), at = 5L)
        val merged = CheckPolicy.replaceService(before, update, vt)
        assertEquals(ScanVerdict.SUSPICIOUS, merged.services.single { it.service == vt }.verdict)
        assertEquals(ScanVerdict.NO_FLAGS, merged.services.single { it.service == ha }.verdict)
        assertEquals(5L, merged.checkedAt)
        assertEquals(ScanVerdict.SUSPICIOUS, merged.verdict)
    }

    @Test
    fun uploadServiceForUnknownFiles() {
        // Checked and unknown: always offered, keyed service first, also without a key.
        assertEquals(vt, CheckPolicy.uploadService(result(unknown(vt)), listOf(vt), checking = false, riskyOrUnlisted = false))
        assertEquals(vt, CheckPolicy.uploadService(result(unknown(vt)), emptyList(), checking = false, riskyOrUnlisted = false))
        assertEquals(ha, CheckPolicy.uploadService(result(unknown(vt), unknown(ha)), listOf(ha), checking = false, riskyOrUnlisted = false))
        // Known, failed, running or being checked: hidden.
        assertEquals(null, CheckPolicy.uploadService(result(ServiceResult(vt, ScanVerdict.NO_FLAGS)), listOf(vt), false, true))
        assertEquals(
            null,
            CheckPolicy.uploadService(result(ServiceResult(vt, ScanVerdict.UNKNOWN, error = ScanError.OFFLINE)), listOf(vt), false, true),
        )
        assertEquals(
            null,
            CheckPolicy.uploadService(result(unknown(vt), pending = listOf(PendingAnalysis(vt, "a", 1L))), listOf(vt), false, true),
        )
        assertEquals(null, CheckPolicy.uploadService(result(unknown(vt)), listOf(vt), checking = true, riskyOrUnlisted = true))
        // Never checked: only without a key (with a key, "Check file" comes first), only for risky/unlisted files.
        assertEquals(vt, CheckPolicy.uploadService(null, emptyList(), checking = false, riskyOrUnlisted = true))
        assertEquals(null, CheckPolicy.uploadService(null, emptyList(), checking = false, riskyOrUnlisted = false))
        assertEquals(null, CheckPolicy.uploadService(null, listOf(vt), checking = false, riskyOrUnlisted = true))
    }

    @Test
    fun pageSubmitUrlKeepsPathAndQuery() {
        assertEquals("http://a.example:8793/dir/page?x=1", CheckPolicy.pageSubmitUrl("http://a.example:8793/dir/page?x=1#top"))
        assertEquals("https://a.example/", CheckPolicy.pageSubmitUrl("https://a.example/"))
    }

    @Test
    fun onlyTheFrontPageMarksTheWholeSite() {
        assertTrue(CheckPolicy.isSiteRoot("https://a.example/"))
        assertTrue(CheckPolicy.isSiteRoot("https://a.example"))
        assertTrue(CheckPolicy.isSiteRoot("http://a.example:8793/#top"))
        assertFalse(CheckPolicy.isSiteRoot("https://a.example/dir/page"))
        assertFalse(CheckPolicy.isSiteRoot("http://a.example:8793/?bug32=page"))
        assertFalse(CheckPolicy.isSiteRoot("https://a.example/?"))
        assertFalse(CheckPolicy.isSiteRoot("not a url"))
    }

    @Test
    fun isArchiveAndUploadEligibility() {
        assertTrue(CheckPolicy.isArchive("files.zip"))
        assertTrue(CheckPolicy.isArchive("app.APK"))
        assertTrue(CheckPolicy.isArchive("bundle.xapk"))
        assertTrue(CheckPolicy.isArchive("split.apks"))
        assertFalse(CheckPolicy.isArchive("installer.exe"))
        assertFalse(CheckPolicy.isArchive("report.pdf"))

        assertTrue(CheckPolicy.isUploadEligible("files.zip"))
        assertTrue(CheckPolicy.isUploadEligible("app.apk"))
        assertTrue(CheckPolicy.isUploadEligible("script.sh"))
        assertFalse(CheckPolicy.isUploadEligible("report.pdf"))
        assertFalse(CheckPolicy.isUploadEligible("photo.png"))
    }

    @Test
    fun shouldLookInsideRequiresArchiveReadyServicesAndAllUnknownNoErrors() {
        val readyBoth = listOf(vt, ha)
        val bothUnknown = ScanResult(ScanKind.FILE, "sha", listOf(unknown(vt), unknown(ha)), 1L)
        assertTrue(CheckPolicy.shouldLookInside("app.apk", bothUnknown, readyBoth))
        assertTrue(CheckPolicy.shouldLookInside("pack.zip", bothUnknown, readyBoth))
        assertFalse(CheckPolicy.shouldLookInside("app.exe", bothUnknown, readyBoth))
        assertFalse(CheckPolicy.shouldLookInside("app.apk", bothUnknown, emptyList()))

        val pendingVt = bothUnknown.copy(pending = listOf(PendingAnalysis(vt, "a", 1L)))
        assertFalse(CheckPolicy.shouldLookInside("app.apk", pendingVt, readyBoth))

        val oneKnown = ScanResult(
            ScanKind.FILE,
            "sha",
            listOf(ServiceResult(vt, ScanVerdict.NO_FLAGS), unknown(ha)),
            1L,
        )
        assertFalse(CheckPolicy.shouldLookInside("app.apk", oneKnown, readyBoth))

        val oneError = ScanResult(
            ScanKind.FILE,
            "sha",
            listOf(ServiceResult(vt, ScanVerdict.UNKNOWN, error = ScanError.LIMIT), unknown(ha)),
            1L,
        )
        assertFalse(CheckPolicy.shouldLookInside("app.apk", oneError, readyBoth))
    }

    @Test
    fun autoUploadDecisionMatrix() {
        val prefsBase = CheckPrefs(
            virusTotalOn = true,
            virusTotalKey = "vt",
            hybridOn = true,
            hybridKey = "ha",
            autoUploadAsked = true,
            autoUpload = true,
        )
        val maxBytes: (ScanService) -> Long = {
            when (it) {
                ScanService.VIRUSTOTAL -> 32L
                ScanService.HYBRID_ANALYSIS -> 100L
            }
        }
        val bothUnknown = ScanResult(ScanKind.FILE, "sha", listOf(unknown(vt), unknown(ha)), 1L)

        // Not upload eligible (even if checkAllDownloads is true)
        assertEquals(
            AutoUpload.None,
            CheckPolicy.autoUpload("doc.pdf", 10L, bothUnknown, prefsBase.copy(checkAllDownloads = true), maxBytes),
        )

        // Verdict not unknown (outer or inner) -> None
        val innerFlagged = bothUnknown.copy(
            inner = listOf(InnerResult("a.dex", "s", listOf(ServiceResult(vt, ScanVerdict.DANGEROUS)))),
        )
        assertEquals(AutoUpload.None, CheckPolicy.autoUpload("app.apk", 10L, innerFlagged, prefsBase, maxBytes))

        // File size <= 0 or > maxUploadBytes -> filtered out
        assertEquals(AutoUpload.None, CheckPolicy.autoUpload("app.apk", 0L, bothUnknown, prefsBase, maxBytes))
        assertEquals(
            AutoUpload.Upload(listOf(ha)),
            CheckPolicy.autoUpload("app.apk", 50L, bothUnknown, prefsBase, maxBytes),
        )
        assertEquals(AutoUpload.None, CheckPolicy.autoUpload("app.apk", 200L, bothUnknown, prefsBase, maxBytes))

        // Consent not yet asked -> AskConsent
        assertEquals(
            AutoUpload.AskConsent,
            CheckPolicy.autoUpload("app.apk", 10L, bothUnknown, prefsBase.copy(autoUploadAsked = false, autoUpload = false), maxBytes),
        )

        // Consent asked and declined -> None
        assertEquals(
            AutoUpload.None,
            CheckPolicy.autoUpload("app.apk", 10L, bothUnknown, prefsBase.copy(autoUploadAsked = true, autoUpload = false), maxBytes),
        )

        // Setting on but flag not set (restored backup) -> counts as consent
        assertEquals(
            AutoUpload.Upload(listOf(vt, ha)),
            CheckPolicy.autoUpload("app.apk", 10L, bothUnknown, prefsBase.copy(autoUploadAsked = false, autoUpload = true), maxBytes),
        )

        // Both candidates -> Upload in readyServices order
        assertEquals(
            AutoUpload.Upload(listOf(vt, ha)),
            CheckPolicy.autoUpload("app.apk", 10L, bothUnknown, prefsBase, maxBytes),
        )
    }
}
