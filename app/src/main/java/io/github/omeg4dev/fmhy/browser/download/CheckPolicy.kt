package io.github.omeg4dev.fmhy.browser.download

import io.github.omeg4dev.fmhy.browser.RiskyDownload
import io.github.omeg4dev.fmhy.data.CheckPrefs

data class AfterDownload(val hold: Boolean, val checkNow: Boolean, val keyPrompt: Boolean)

sealed interface AutoUpload {
    data object None : AutoUpload
    data object AskConsent : AutoUpload
    data class Upload(val services: List<ScanService>) : AutoUpload
}

object CheckPolicy {
    private val ARCHIVE_EXTENSIONS = setOf("zip", "apk", "xapk", "apks")

    /** What happens when a download's bytes are complete. */
    fun afterDownload(fileName: String, prefs: CheckPrefs): AfterDownload {
        val ready = prefs.readyServices.isNotEmpty()
        val risky = RiskyDownload.isAutoCheckType(fileName)
        val eligible = prefs.checkAllDownloads || (prefs.autoCheckRisky && risky)
        val hold = prefs.holdUntilChecked
        val checkNow = ready && (hold || eligible)
        val keyPrompt = !ready && !prefs.keyPromptShown && (eligible || hold)
        return AfterDownload(hold = hold, checkNow = checkNow, keyPrompt = keyPrompt)
    }

    fun isArchive(fileName: String): Boolean =
        RiskyDownload.extractExtension(fileName) in ARCHIVE_EXTENSIONS

    fun isUploadEligible(fileName: String): Boolean =
        RiskyDownload.isAutoCheckType(fileName) || isArchive(fileName)

    fun shouldLookInside(fileName: String, check: ScanResult, readyServices: List<ScanService>): Boolean {
        if (!isArchive(fileName) || readyServices.isEmpty() || check.pending.isNotEmpty()) return false
        return readyServices.all { service ->
            val sr = check.services.firstOrNull { it.service == service }
            sr != null && sr.verdict == ScanVerdict.UNKNOWN && sr.error == null
        }
    }

    fun autoUpload(
        fileName: String,
        fileSize: Long,
        check: ScanResult,
        prefs: CheckPrefs,
        maxUploadBytes: (ScanService) -> Long,
    ): AutoUpload {
        if (!isUploadEligible(fileName)) return AutoUpload.None
        if (check.verdict != ScanVerdict.UNKNOWN) return AutoUpload.None
        val candidates = prefs.readyServices.filter { service ->
            val sr = check.services.firstOrNull { it.service == service }
            sr != null &&
                sr.verdict == ScanVerdict.UNKNOWN &&
                sr.error == null &&
                check.pending.none { it.service == service } &&
                fileSize in 1..maxUploadBytes(service)
        }
        if (candidates.isEmpty()) return AutoUpload.None
        // autoUpload on (e.g. turned on in settings or restored from a backup) already counts as consent.
        if (!prefs.autoUploadAsked && !prefs.autoUpload) return AutoUpload.AskConsent
        if (!prefs.autoUpload) return AutoUpload.None
        return AutoUpload.Upload(candidates)
    }

    /** Status an entry gets back after an app restart. */
    fun restoredStatus(status: DownloadStatus): DownloadStatus = when (status) {
        DownloadStatus.RUNNING -> DownloadStatus.WAITING
        DownloadStatus.CHECKING -> DownloadStatus.AWAITING_DECISION
        else -> status
    }

    /** Open / Install need an extra confirmation. */
    fun needsExtraConfirm(item: DownloadItem): Boolean =
        item.check?.verdict == ScanVerdict.DANGEROUS

    /** VirusTotal answered "nobody has scanned this link" and can be asked to scan it now. */
    fun linkSubmitService(result: ScanResult?, readyServices: List<ScanService>): ScanService? {
        if (result == null || ScanService.VIRUSTOTAL !in readyServices) return null
        if (result.pending.any { it.service == ScanService.VIRUSTOTAL }) return null
        val vt = result.services.firstOrNull { it.service == ScanService.VIRUSTOTAL } ?: return null
        return ScanService.VIRUSTOTAL.takeIf { vt.verdict == ScanVerdict.UNKNOWN && vt.error == null }
    }

    /** [result] with [service]'s entry replaced by the one in [update]; other services stay. */
    fun replaceService(result: ScanResult, update: ScanResult, service: ScanService): ScanResult = result.copy(
        services = result.services.filter { it.service != service } + update.services.filter { it.service == service },
        pending = result.pending.filter { it.service != service } + update.pending.filter { it.service == service },
        checkedAt = update.checkedAt,
    )

    /**
     * Service behind "Upload for scan" on a download nobody has scanned, or null when the button stays hidden.
     * A service that answered "unknown" wins, one with a key first. Without any key, an unchecked risky or
     * unlisted file offers VirusTotal (the button then leads to "Add API key" / the upload page).
     */
    fun uploadService(
        check: ScanResult?,
        readyServices: List<ScanService>,
        checking: Boolean,
        riskyOrUnlisted: Boolean,
    ): ScanService? {
        if (checking) return null
        if (check == null) {
            return ScanService.VIRUSTOTAL.takeIf { readyServices.isEmpty() && riskyOrUnlisted }
        }
        val unknown = check.services
            .filter { it.verdict == ScanVerdict.UNKNOWN && it.error == null }
            .map { it.service }
            .filter { service -> check.pending.none { it.service == service } }
        return unknown.firstOrNull { it in readyServices } ?: unknown.firstOrNull()
    }

    /** The page address the site menu submits: the full URL, without the in-page #fragment. */
    fun pageSubmitUrl(tabUrl: String): String = tabUrl.substringBefore('#')

    /**
     * A clean scan of [url] may mark the whole site only when it is the site's front page
     * (no path, no query): one clean page says nothing about the rest of the site.
     */
    fun isSiteRoot(url: String): Boolean {
        val uri = try {
            java.net.URI(pageSubmitUrl(url))
        } catch (_: java.net.URISyntaxException) {
            return false
        }
        return uri.host != null && uri.rawPath.orEmpty().let { it.isEmpty() || it == "/" } && uri.rawQuery == null
    }
}
