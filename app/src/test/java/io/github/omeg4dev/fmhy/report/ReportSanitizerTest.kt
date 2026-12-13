package io.github.omeg4dev.fmhy.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportSanitizerTest {

    @Test
    fun nullAndBlankReturnNull() {
        assertNull(ReportSanitizer.message(null))
        assertNull(ReportSanitizer.message(""))
        assertNull(ReportSanitizer.message("   \n\t  "))
    }

    @Test
    fun stripsUrlsIncludingCredentials() {
        val result = ReportSanitizer.message("Failed loading https://user:pass@secret.com/x?q=1 now")
        assertEquals("Failed loading <url> now", result)
        assertFalse(result!!.contains("secret.com"))
        assertFalse(result.contains("pass"))

        assertEquals("open <url>", ReportSanitizer.message("open content://media/external/1"))
        assertEquals("open <url>", ReportSanitizer.message("open file:///sdcard/Download/a.apk"))
        assertEquals("open <url>", ReportSanitizer.message("open intent://host#Intent;end"))
    }

    @Test
    fun stripsEmailsAndIpAddresses() {
        assertEquals(
            "User <email> from <ip> failed",
            ReportSanitizer.message("User alice@example.com from 192.168.1.42:8443 failed"),
        )
        assertEquals("Connect <ip>", ReportSanitizer.message("Connect 10.0.0.1"))
    }

    @Test
    fun stripsMultiSegmentPaths() {
        val result = ReportSanitizer.message("Cannot open /data/user/0/io.github.omeg4dev.fmhy/files/x.db")
        assertEquals("Cannot open <path>", result)
    }

    @Test
    fun stripsHostNamesExceptAllowedPackageRoots() {
        assertEquals("Timeout talking to <host>", ReportSanitizer.message("Timeout talking to example.org"))
        assertEquals(
            "java.lang.String cannot be cast to java.lang.Integer",
            ReportSanitizer.message("java.lang.String cannot be cast to java.lang.Integer"),
        )
        assertEquals(
            "io.github.omeg4dev.fmhy.data.X missing",
            ReportSanitizer.message("io.github.omeg4dev.fmhy.data.X missing"),
        )
    }

    @Test
    fun stripsLongTokens() {
        val token = "AbCdEf0123456789+/=_-xyz99"
        assertEquals("Auth <token> rejected", ReportSanitizer.message("Auth $token rejected"))
    }

    @Test
    fun collapsesNewlinesAndTruncatesAt200WithEllipsis() {
        assertEquals("line one line two", ReportSanitizer.message("  line one\n\t  line two  "))

        val longInput = "a ".repeat(150) // 300 chars
        assertEquals(300, longInput.length)
        val out = ReportSanitizer.message(longInput)!!
        assertEquals(201, out.length)
        assertTrue(out.endsWith("\u2026"))
    }
}
