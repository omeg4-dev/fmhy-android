package io.github.omeg4dev.fmhy.report

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashDetailsTest {

    @Test
    fun capturesRootCauseAndWrappedInInnermostFirstMaxThree() {
        val root = IllegalArgumentException("bad size")
        root.stackTrace = arrayOf(
            StackTraceElement("io.github.omeg4dev.fmhy.Root", "r", "Root.kt", 10),
        )
        val w1 = IllegalStateException("w1", root)
        val w2 = RuntimeException("w2", w1)
        val w3 = SecurityException("w3", w2)
        val w4 = UnsupportedOperationException("w4", w3)

        val details = CrashDetails.from(w4, appPackage = "io.github.omeg4dev.fmhy", timestamp = 1000L)

        assertEquals("java.lang.IllegalArgumentException", details.exceptionClass)
        assertEquals("bad size", details.message)
        assertEquals(CrashKind.CRASH, details.kind)
        assertEquals(3, details.wrappedIn.size)
        assertEquals("java.lang.IllegalStateException", details.wrappedIn[0].className)
        assertEquals("java.lang.RuntimeException", details.wrappedIn[1].className)
        assertEquals("java.lang.SecurityException", details.wrappedIn[2].className)
    }

    @Test
    fun capturesSuppressedMaxTwoWithNoFrames() {
        val root = IllegalStateException("root")
        val s1 = IllegalArgumentException("sup1").apply {
            stackTrace = arrayOf(StackTraceElement("io.github.omeg4dev.fmhy.S1", "f", "S1.kt", 1))
        }
        val s2 = RuntimeException("sup2")
        val s3 = SecurityException("sup3")
        root.addSuppressed(s1)
        root.addSuppressed(s2)

        val outer = RuntimeException("outer", root)
        outer.addSuppressed(s3)

        val details = CrashDetails.from(outer)

        assertEquals(2, details.suppressed.size)
        assertEquals("java.lang.IllegalArgumentException", details.suppressed[0].className)
        assertEquals("sup1", details.suppressed[0].message)
        assertTrue(details.suppressed[0].frames.isEmpty())
        assertEquals("java.lang.RuntimeException", details.suppressed[1].className)
    }

    @Test
    fun crashDetailsFromSanitizesSecretMessagesAndSelectsFrames() {
        val secretMessage = "Confidential Token 12345: https://user:pass@secret.com"
        val rootCause = IllegalArgumentException(secretMessage)
        val intermediate = RuntimeException("Wrapper https://user:pass@wrapper.com", rootCause)

        val appTrace = StackTraceElement("io.github.omeg4dev.fmhy.MainActivity", "onCreate", "MainActivity.kt", 42)
        val appTrace2 = StackTraceElement("io.github.omeg4dev.fmhy.report.CrashReportStore", "save", "CrashReportStore.kt", 15)
        val thirdPartyTrace = StackTraceElement("android.app.Activity", "performCreate", "Activity.java", 100)
        val thirdPartyTrace2 = StackTraceElement("okhttp3.OkHttpClient", "newCall", "OkHttpClient.kt", 50)

        rootCause.stackTrace = arrayOf(thirdPartyTrace, appTrace, thirdPartyTrace2, appTrace2)

        val crashDetails = CrashDetails.from(intermediate, appPackage = "io.github.omeg4dev.fmhy")

        assertEquals("java.lang.IllegalArgumentException", crashDetails.exceptionClass)
        assertFalse(crashDetails.toString().contains("secret.com"))
        assertFalse(crashDetails.toString().contains("wrapper.com"))
        assertFalse(crashDetails.toString().contains("pass"))
        assertEquals("Confidential Token 12345: <url>", crashDetails.message)
        assertEquals("Wrapper <url>", crashDetails.wrappedIn.single().message)
        assertEquals(
            listOf(
                "android.app.Activity.performCreate(Activity.java:100)",
                "io.github.omeg4dev.fmhy.MainActivity.onCreate(MainActivity.kt:42)",
                "okhttp3.OkHttpClient.newCall(OkHttpClient.kt:50)",
                "io.github.omeg4dev.fmhy.report.CrashReportStore.save(CrashReportStore.kt:15)",
            ),
            crashDetails.frames,
        )
    }

    @Test
    fun legacy15xJsonDecodesWithDefaults() {
        val legacyJson = """{"exceptionClass":"java.lang.NullPointerException","frames":["A.b(A.kt:1)"],"timestamp":12345}"""
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString<CrashDetails>(legacyJson)

        assertEquals("java.lang.NullPointerException", decoded.exceptionClass)
        assertEquals(listOf("A.b(A.kt:1)"), decoded.frames)
        assertEquals(12345L, decoded.timestamp)
        assertEquals(CrashKind.CRASH, decoded.kind)
        assertNull(decoded.message)
        assertNull(decoded.thread)
        assertTrue(decoded.wrappedIn.isEmpty())
        assertTrue(decoded.suppressed.isEmpty())
        assertNull(decoded.env)
        assertNull(decoded.screen)
        assertTrue(decoded.events.isEmpty())
        assertEquals(1, decoded.repeatCount)
        assertNull(decoded.exitDescription)
    }
}
