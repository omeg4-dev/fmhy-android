package io.github.omeg4dev.fmhy.browser.download

import io.github.omeg4dev.fmhy.browser.RiskyDownload

enum class NoticeTone { TIP, NOTE, WARNING, DANGER }

sealed interface CheckSlot {
    data object Hidden : CheckSlot
    data class Idle(val needsKey: Boolean, val emphasized: Boolean) : CheckSlot
    data object SendNote : CheckSlot
    data class Busy(val submitting: Boolean) : CheckSlot
    data class Result(val result: ScanResult) : CheckSlot

    /** No verdict yet (unknown link, key/limit/network error, analysis still running): stays a Link check card. */
    data class Unresolved(val result: ScanResult) : CheckSlot
}

/** What the Link check card offers after a check without a verdict; the first one is the card's main button. */
sealed interface UnresolvedAction {
    data class Submit(val service: ScanService) : UnresolvedAction
    data class OpenWebsite(val service: ScanService) : UnresolvedAction
    data class Report(val url: String) : UnresolvedAction
}

object DownloadDialogModel {
    private const val MAX_BADGE_LENGTH = 4

    fun sourceTone(kind: SourceKind): NoticeTone = when (kind) {
        SourceKind.STARRED,
        SourceKind.LISTED -> NoticeTone.TIP
        SourceKind.NOT_LISTED -> NoticeTone.NOTE
        SourceKind.UNSAFE,
        SourceKind.LOOKALIKE -> NoticeTone.DANGER
    }

    fun resultTone(result: ScanResult): NoticeTone = when (result.verdict) {
        ScanVerdict.DANGEROUS -> NoticeTone.DANGER
        ScanVerdict.SUSPICIOUS -> NoticeTone.WARNING
        ScanVerdict.NO_FLAGS -> NoticeTone.TIP
        ScanVerdict.UNKNOWN -> NoticeTone.NOTE
    }

    fun fileBadge(fileName: String): String? {
        val ext = RiskyDownload.extractExtension(fileName)
        if (ext.isEmpty() || ext.length > MAX_BADGE_LENGTH) return null
        return ext.uppercase()
    }

    fun metaLine(sizeText: String?, host: String): String {
        val site = host.ifBlank { "unknown site" }
        return if (!sizeText.isNullOrBlank()) "$sizeText · $site" else site
    }

    fun engineCount(result: ScanResult): String? {
        val sr = result.services.firstOrNull {
            it.error == null && it.flagged != null && it.engines != null && it.engines > 0
        } ?: return null
        return "${sr.flagged}/${sr.engines}"
    }

    fun showInSectionId(status: DownloadSourceStatus): String? =
        if (status.kind == SourceKind.STARRED || status.kind == SourceKind.LISTED) status.entryId else null

    fun checkSlot(
        checkServices: List<ScanService>,
        readyServices: List<ScanService>,
        result: ScanResult?,
        checking: Boolean,
        submitting: Boolean,
        sendNote: Boolean,
        emphasize: Boolean,
    ): CheckSlot {
        val busy = checking || submitting
        return when {
            checkServices.isEmpty() && result == null && !busy -> CheckSlot.Hidden
            busy -> CheckSlot.Busy(submitting = submitting)
            result != null && result.verdict == ScanVerdict.UNKNOWN -> CheckSlot.Unresolved(result)
            result != null -> CheckSlot.Result(result)
            sendNote -> CheckSlot.SendNote
            else -> CheckSlot.Idle(needsKey = readyServices.isEmpty(), emphasized = emphasize)
        }
    }

    fun linkCheckSubtitle(needsKey: Boolean, firstService: ScanService): String =
        if (needsKey) "Opens the ${firstService.label} website" else "Not checked yet"

    /** One line per service ("VirusTotal: …" only when several services answered); running analyses say so. */
    fun unresolvedLines(result: ScanResult): List<String> {
        val lines = if (result.services.size == 1) {
            listOf(CheckUiText.serviceLine(result.services.first()))
        } else {
            result.services.map { "${it.service.label}: ${CheckUiText.serviceLine(it)}" }
        }
        return if (result.isRunning) lines + CheckUiText.ANALYSIS_RUNNING else lines
    }

    fun unresolvedActions(result: ScanResult, readyServices: List<ScanService>): List<UnresolvedAction> {
        val submit = CheckPolicy.linkSubmitService(result, readyServices)?.let { UnresolvedAction.Submit(it) }
        val open = result.services
            .filter { it.error in OPEN_WEBSITE_ERRORS }
            .map { UnresolvedAction.OpenWebsite(it.service) }
        val reports = result.services
            .filter { it.error == null }
            .mapNotNull { sr -> sr.reportUrl?.let { UnresolvedAction.Report(it) } }
        return listOfNotNull(submit) + open + reports
    }

    private val OPEN_WEBSITE_ERRORS = setOf(ScanError.BAD_KEY, ScanError.LIMIT, ScanError.OFFLINE)
}
