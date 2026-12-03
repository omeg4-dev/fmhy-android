package io.github.omeg4dev.fmhy.ui.check

import io.github.omeg4dev.fmhy.browser.download.ServiceResult

object CheckShareText {
    fun build(
        url: String,
        fmhyTitle: String?,
        crumb: List<String>,
        vt: ServiceResult?,
        finalUrl: String?,
    ): String {
        val lines = mutableListOf(url)
        if (!finalUrl.isNullOrBlank() && finalUrl.trimEnd('/') != url.trimEnd('/')) {
            lines += "Redirects to: $finalUrl"
        }
        if (!fmhyTitle.isNullOrBlank()) {
            val suffix = if (crumb.isNotEmpty()) " (${crumb.joinToString(" \u203A ")})" else ""
            lines += "FMHY: $fmhyTitle$suffix"
        }
        if (vt != null && vt.error == null && vt.flagged != null && vt.engines != null) {
            lines += "VirusTotal: ${vt.flagged}/${vt.engines} engines flagged"
            if (!vt.reportUrl.isNullOrBlank()) {
                lines += vt.reportUrl
            }
        }
        return lines.joinToString("\n")
    }
}
