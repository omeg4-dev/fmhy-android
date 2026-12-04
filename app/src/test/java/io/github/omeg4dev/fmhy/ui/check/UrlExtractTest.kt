package io.github.omeg4dev.fmhy.ui.check

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlExtractTest {

    @Test
    fun testUrlExtractWithSurroundingText() {
        val input = "check this https://x.com/a lol"
        assertEquals("https://x.com/a", extractFirstUrl(input))
    }

    @Test
    fun testPlainHostExtract() {
        val input = "example.com"
        assertEquals("example.com", extractFirstUrl(input))
    }

    @Test
    fun testMultipleUrlsExtractsFirst() {
        val input = "Here is one https://first.com/a and here is another https://second.com/b"
        assertEquals("https://first.com/a", extractFirstUrl(input))
    }

    @Test
    fun testGarbageReturnsTrimmedText() {
        val input = "   garbage   "
        assertEquals("garbage", extractFirstUrl(input))
    }

    @Test
    fun testUrlWithTrailingPunctuation() {
        val input = "Check this site: https://x.com/a."
        assertEquals("https://x.com/a", extractFirstUrl(input))
    }

    @Test
    fun localhostWithPortKeepsFullAddress() {
        val url = "http://localhost:8793/bug32-test-1796326441.apk"
        assertEquals(url, extractFirstUrl(url))
    }

    @Test
    fun ipHostWithPortKeepsFullAddress() {
        val url = "http://10.0.2.2:8793/x.apk"
        assertEquals(url, extractFirstUrl(url))
    }

    @Test
    fun domainWithPortPathAndQueryKeepsFullAddress() {
        val url = "https://example.com:8443/dl/file.zip?a=1&b=2"
        assertEquals(url, extractFirstUrl(url))
    }

    @Test
    fun portUrlInTheMiddleOfASentence() {
        val input = "grab it from http://localhost:8793/dl/app.apk, then tell me"
        assertEquals("http://localhost:8793/dl/app.apk", extractFirstUrl(input))
    }

    @Test
    fun schemeUrlWinsOverEarlierFileNameTitle() {
        val input = "bug32-test.apk\nhttp://localhost:8793/bug32-test.apk"
        assertEquals("http://localhost:8793/bug32-test.apk", extractFirstUrl(input))
    }

    @Test
    fun bareSchemeIsNotAUrl() {
        assertEquals("example.com", extractFirstUrl("http:// example.com"))
    }
}
