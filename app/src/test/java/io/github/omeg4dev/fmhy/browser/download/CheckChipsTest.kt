package io.github.omeg4dev.fmhy.browser.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CheckChipsTest {

    private fun makeResult(
        services: List<ServiceResult> = emptyList(),
        pending: List<PendingAnalysis> = emptyList(),
        inner: List<InnerResult> = emptyList(),
        innerChecking: Boolean = false,
    ): ScanResult = ScanResult(
        kind = ScanKind.FILE,
        sha256 = "dummy_sha256",
        services = services,
        checkedAt = 1000L,
        pending = pending,
        inner = inner,
        innerChecking = innerChecking,
    )

    @Test
    fun bothKeysSetNoFlagsCombinesIntoOneChip() {
        val result = makeResult(
            services = listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 72),
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.NO_FLAGS),
            ),
        )
        val chips = CheckChips.build(
            result = result,
            readyServices = listOf(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS),
        )
        assertEquals(1, chips.size)
        val chip = chips.single()
        assertNull(chip.service)
        assertEquals(CheckChipIcon.SHIELD_CHECK, chip.icon)
        assertEquals(CheckChipTone.OK, chip.tone)
        assertEquals("No flags · VT 0/72 · HA no flags", chip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, chip.action)
    }

    @Test
    fun dangerousFlagWinsEvenWhileOtherServiceIsPending() {
        val result = makeResult(
            services = listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.DANGEROUS, flagged = 12, engines = 70),
            ),
            pending = listOf(
                PendingAnalysis(ScanService.HYBRID_ANALYSIS, "ha-1", 500L),
            ),
        )
        val chips = CheckChips.build(
            result = result,
            readyServices = listOf(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS),
        )
        assertEquals(1, chips.size)
        val chip = chips.single()
        assertNull(chip.service)
        assertEquals(CheckChipIcon.SHIELD_X, chip.icon)
        assertEquals(CheckChipTone.DANGER, chip.tone)
        assertEquals("Dangerous · VT 12/70", chip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, chip.action)
    }

    @Test
    fun suspiciousWithBothServices() {
        val result = makeResult(
            services = listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 70),
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.SUSPICIOUS),
            ),
        )
        val chip = CheckChips.build(result, emptyList()).single()
        assertNull(chip.service)
        assertEquals(CheckChipIcon.WARNING, chip.icon)
        assertEquals(CheckChipTone.WARN, chip.tone)
        assertEquals("Suspicious · VT 0/70 · HA suspicious", chip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, chip.action)
    }

    @Test
    fun innerOnlyFlagShowsInnerFileSuffix() {
        val result = makeResult(
            services = listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN),
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.NO_FLAGS),
            ),
            inner = listOf(
                InnerResult("payload.exe", "sha", listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.DANGEROUS, 8, 70))),
            ),
        )
        val chip = CheckChips.build(result, listOf(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS)).single()
        assertNull(chip.service)
        assertEquals(CheckChipIcon.SHIELD_X, chip.icon)
        assertEquals(CheckChipTone.DANGER, chip.tone)
        assertEquals("Dangerous · inner file", chip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, chip.action)
    }

    @Test
    fun pendingAndInnerCheckingShowRunningStates() {
        val pendingOnly = makeResult(
            services = listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN)),
            pending = listOf(PendingAnalysis(ScanService.VIRUSTOTAL, "id-1", 500L)),
        )
        val pendingChip = CheckChips.build(pendingOnly, listOf(ScanService.VIRUSTOTAL)).single()
        assertNull(pendingChip.service)
        assertEquals(CheckChipIcon.SPINNER, pendingChip.icon)
        assertEquals(CheckChipTone.RUNNING, pendingChip.tone)
        assertEquals("Analysis running", pendingChip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, pendingChip.action)

        val innerOnly = makeResult(
            services = listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN)),
            innerChecking = true,
        )
        val innerChip = CheckChips.build(innerOnly, listOf(ScanService.VIRUSTOTAL)).single()
        assertEquals(CheckChipIcon.SPINNER, innerChip.icon)
        assertEquals(CheckChipTone.RUNNING, innerChip.tone)
        assertEquals("Checking inside", innerChip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, innerChip.action)
    }

    @Test
    fun allUnknownErrorsMapToRetryOrProblemChips() {
        val retryOffline = makeResult(
            services = listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN),
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.UNKNOWN, error = ScanError.OFFLINE),
            ),
        )
        val retryChip = CheckChips.build(retryOffline, listOf(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS)).single()
        assertEquals(CheckChipIcon.CLOUD_OFF, retryChip.icon)
        assertEquals(CheckChipTone.NEUTRAL, retryChip.tone)
        assertEquals("Retry", retryChip.text)
        assertEquals(CheckChipAction.RETRY, retryChip.action)

        val badKey = makeResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.BAD_KEY)))
        val badKeyChip = CheckChips.build(badKey, listOf(ScanService.VIRUSTOTAL)).single()
        assertEquals("Key problem", badKeyChip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, badKeyChip.action)

        val limit = makeResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.LIMIT)))
        val limitChip = CheckChips.build(limit, listOf(ScanService.VIRUSTOTAL)).single()
        assertEquals("Limit reached", limitChip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, limitChip.action)

        val tooBig = makeResult(listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.TOO_BIG)))
        val tooBigChip = CheckChips.build(tooBig, listOf(ScanService.VIRUSTOTAL)).single()
        assertEquals("Too big", tooBigChip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, tooBigChip.action)
    }

    @Test
    fun allUnknownOffersUploadWhenUploadServiceExistsOtherwisePlainUnknown() {
        val unknownResult = makeResult(
            services = listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN),
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.UNKNOWN),
            ),
        )

        val uploadChip = CheckChips.build(unknownResult, listOf(ScanService.VIRUSTOTAL)).single()
        assertNull(uploadChip.service)
        assertEquals(CheckChipIcon.SHIELD_UNKNOWN, uploadChip.icon)
        assertEquals(CheckChipTone.NEUTRAL, uploadChip.tone)
        assertEquals("Unknown · Upload", uploadChip.text)
        assertEquals(CheckChipAction.UPLOAD, uploadChip.action)

        // With empty services list (nothing to upload to), plain Unknown
        val emptyResult = makeResult(services = emptyList())
        val plainChip = CheckChips.build(emptyResult, listOf(ScanService.VIRUSTOTAL)).single()
        assertEquals("Unknown", plainChip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, plainChip.action)
    }

    @Test
    fun pendingAtServiceWithoutKeyNamesServiceAndOpensReport() {
        val result = makeResult(pending = listOf(PendingAnalysis(ScanService.VIRUSTOTAL, "a", 0L)))
        val chip = CheckChips.build(result = result, readyServices = emptyList()).single()
        assertEquals(ScanService.VIRUSTOTAL, chip.service)
        assertEquals("Analysis running", chip.text)
        assertEquals(CheckChipIcon.SPINNER, chip.icon)
        assertEquals(CheckChipAction.OPEN_REPORT, chip.action)
    }

    @Test
    fun pendingAtReadyServiceKeepsCombinedRunningChip() {
        val result = makeResult(pending = listOf(PendingAnalysis(ScanService.VIRUSTOTAL, "a", 0L)))
        val chip = CheckChips.build(result = result, readyServices = listOf(ScanService.VIRUSTOTAL)).single()
        assertNull(chip.service)
        assertEquals("Analysis running", chip.text)
        assertEquals(CheckChipAction.SHOW_RESULT, chip.action)
    }
}
