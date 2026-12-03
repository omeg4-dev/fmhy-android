package io.github.omeg4dev.fmhy.ui.check

import io.github.omeg4dev.fmhy.browser.download.ScanError
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanVerdict
import io.github.omeg4dev.fmhy.browser.download.ServiceResult
import org.junit.Assert.assertEquals
import org.junit.Test

class CheckShareTextTest {

    @Test
    fun buildWithAllLines() {
        val vt = ServiceResult(
            service = ScanService.VIRUSTOTAL,
            verdict = ScanVerdict.SUSPICIOUS,
            flagged = 2,
            engines = 72,
            reportUrl = "https://www.virustotal.com/gui/search/abc",
        )
        val text = CheckShareText.build(
            url = "https://short.example/go",
            fmhyTitle = "Streamio",
            crumb = listOf("Streaming", "Movies"),
            vt = vt,
            finalUrl = "https://dest.example/watch",
        )
        assertEquals(
            "https://short.example/go\n" +
                "Redirects to: https://dest.example/watch\n" +
                "FMHY: Streamio (Streaming \u203A Movies)\n" +
                "VirusTotal: 2/72 engines flagged\n" +
                "https://www.virustotal.com/gui/search/abc",
            text,
        )
    }

    @Test
    fun buildWithoutVtAndWithEmptyCrumb() {
        val text = CheckShareText.build(
            url = "https://example.com",
            fmhyTitle = "Example Site",
            crumb = emptyList(),
            vt = null,
            finalUrl = "https://other.example",
        )
        assertEquals(
            "https://example.com\n" +
                "Redirects to: https://other.example\n" +
                "FMHY: Example Site",
            text,
        )
    }

    @Test
    fun buildOmitsSameFinalUrlIgnoringTrailingSlashAndErroredVt() {
        val erroredVt = ServiceResult(
            service = ScanService.VIRUSTOTAL,
            verdict = ScanVerdict.UNKNOWN,
            flagged = 0,
            engines = 0,
            reportUrl = "https://www.virustotal.com/gui/search/abc",
            error = ScanError.LIMIT,
        )
        val text = CheckShareText.build(
            url = "https://example.com",
            fmhyTitle = null,
            crumb = emptyList(),
            vt = erroredVt,
            finalUrl = "https://example.com/",
        )
        assertEquals("https://example.com", text)
    }
}
