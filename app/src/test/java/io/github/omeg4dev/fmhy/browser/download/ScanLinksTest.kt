package io.github.omeg4dev.fmhy.browser.download

import org.junit.Assert.assertEquals
import org.junit.Test

/** BUG-39: VT's web app decodes the search path once, so the link must be encoded twice. */
class ScanLinksTest {

    private val vt = "https://www.virustotal.com/gui/search/"

    @Test
    fun vtLinkReportForShortLinkIsDoubleEncoded() {
        assertEquals(
            vt + "https%253A%252F%252Fexample.com%252F",
            ScanLinks.linkReport(ScanService.VIRUSTOTAL, "https://example.com/"),
        )
    }

    @Test
    fun vtLinkReportForGithubReleaseAssetIsDoubleEncoded() {
        assertEquals(
            vt + "https%253A%252F%252Fgithub.com%252Fomeg4-dev%252Ffmhy-android%252Freleases%252Fdownload" +
                "%252Fv1.5.2%252Ffmhy-1.5.2-android.apk",
            ScanLinks.linkReport(
                ScanService.VIRUSTOTAL,
                "https://github.com/omeg4-dev/fmhy-android/releases/download/v1.5.2/fmhy-1.5.2-android.apk",
            ),
        )
    }

    @Test
    fun vtLinkReportKeepsEncodedQueryOfSignedAssetLink() {
        val signed = "https://release-assets.githubusercontent.com/github-production-release-asset/1425984177/0fbc" +
            "?sp=r&se=2026-12-16T23%3A31%3A03Z&rscd=attachment%3B+filename%3Dfmhy-1.5.2-android.apk"
        assertEquals(
            vt + "https%253A%252F%252Frelease-assets.githubusercontent.com%252Fgithub-production-release-asset" +
                "%252F1425984177%252F0fbc%253Fsp%253Dr%2526se%253D2026-12-16T23%25253A31%25253A03Z" +
                "%2526rscd%253Dattachment%25253B%252Bfilename%25253Dfmhy-1.5.2-android.apk",
            ScanLinks.linkReport(ScanService.VIRUSTOTAL, signed),
        )
    }

    @Test
    fun vtLinkReportHasNoRawSlashAfterSearch() {
        val link = ScanLinks.linkReport(ScanService.VIRUSTOTAL, "https://a.example/b/c?d=e")
        assertEquals(false, link.removePrefix(vt).contains('/'))
    }

    @Test
    fun hybridAnalysisLinkUnchanged() {
        assertEquals(
            "https://hybrid-analysis.com/search?query=https%3A%2F%2Fexample.com%2F",
            ScanLinks.linkReport(ScanService.HYBRID_ANALYSIS, "https://example.com/"),
        )
    }
}
