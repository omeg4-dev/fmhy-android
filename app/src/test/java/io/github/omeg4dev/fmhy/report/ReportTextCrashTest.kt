package io.github.omeg4dev.fmhy.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTextCrashTest {

    @Test
    fun goldenFullCrashOutput() {
        val env = CrashEnv(
            versionName = "1.6.0",
            versionCode = 26,
            flavor = "github",
            buildType = "release",
            sdkInt = 33,
            abi = "arm64-v8a",
            heapMaxMb = 64,
            heapUsedMb = 61,
            memoryClassMb = 64,
            deviceRamMb = 3800,
            deviceAvailMb = 412,
            lowRamDevice = true,
            lowMemoryNow = true,
            pssKb = 210L * 1024L,
            rssKb = 260L * 1024L,
            uptimeMs = 4000L,
            sinceInstallMs = 120_000L,
        )
        val crash = CrashDetails(
            exceptionClass = "java.lang.OutOfMemoryError",
            frames = listOf(
                "z7.d.i(SourceFile:615)",
                "\u2026 3 frames",
                "x.y.run(SourceFile:12)",
            ),
            timestamp = 1_000_000L,
            kind = CrashKind.CRASH,
            message = "Failed to allocate a 48 byte allocation with 583824 free bytes and 570KB until OOM, target footprint 67108864, growth limit 67108864; giving up\u2026",
            thread = "main",
            wrappedIn = listOf(
                ThrowableInfo(
                    className = "java.lang.RuntimeException",
                    message = "outer msg",
                    frames = listOf("io.github.omeg4dev.fmhy.a.b(SourceFile:3)"),
                ),
            ),
            suppressed = listOf(
                ThrowableInfo(
                    className = "kotlinx.coroutines.internal.DiagnosticCoroutineContextException",
                    message = "[t1{Cancelling}@23b6f55, Dispatchers.Main.immediate]",
                ),
            ),
            env = env,
            screen = "Main / Home",
            events = listOf("-4.1s start", "-3.0s screen Home"),
            repeatCount = 3,
            exitDescription = "low memory killer",
        )
        val draft = ReportDraft(
            area = ReportArea.OTHER,
            whatWentWrong = "",
            expected = "",
            includeTechnical = true,
            includePageUrl = false,
            pageUrl = null,
            isPrivateTab = false,
            technical = TechnicalInfo("1.6.0", "13", "INFINIX Infinix X6525"),
            crash = crash,
        )

        val expected = """
            ## What happened
            Area: Other
            (not described)

            ## What was expected
            (not described)

            ## Technical details
            App version: 1.6.0 (26, github release)
            Android version: 13 (API 33)
            Device model: INFINIX Infinix X6525
            Crash: java.lang.OutOfMemoryError
            Message: Failed to allocate a 48 byte allocation with 583824 free bytes and 570KB until OOM, target footprint 67108864, growth limit 67108864; giving up…
            Thread: main
            Where:
            z7.d.i(SourceFile:615)
            … 3 frames
            x.y.run(SourceFile:12)
            Wrapped in: java.lang.RuntimeException: outer msg
              io.github.omeg4dev.fmhy.a.b(SourceFile:3)
            Suppressed: kotlinx.coroutines.internal.DiagnosticCoroutineContextException: [t1{Cancelling}@23b6f55, Dispatchers.Main.immediate]
            Exit reason: low memory killer
            Memory: app heap 61 of 64 MB (memory class 64 MB) · device RAM 3,800 MB, 412 MB free, low-RAM device: yes, low memory: yes
            Memory at exit: PSS 210 MB, RSS 260 MB
            CPU ABI: arm64-v8a
            Timing: 4 s after start · installed 2 min before · same crash 3 times in a row
            Screen: Main / Home
            Recent events (oldest first):
            -4.1s start
            -3.0s screen Home
        """.trimIndent()

        assertEquals(expected, ReportText.build(draft))
    }

    @Test
    fun legacyMinimalRecordRendersExactMinimalLines() {
        val crash = CrashDetails(
            exceptionClass = "java.lang.IllegalStateException",
            frames = listOf("MainActivity.onCreate(MainActivity.kt:42)"),
            timestamp = 1000L,
        )
        val draft = ReportDraft(
            area = ReportArea.OTHER,
            whatWentWrong = "",
            expected = "",
            includeTechnical = true,
            includePageUrl = false,
            pageUrl = null,
            isPrivateTab = false,
            technical = TechnicalInfo("1.5.1", "14", "Pixel 8"),
            crash = crash,
        )

        val expected = """
            ## What happened
            Area: Other
            (not described)

            ## What was expected
            (not described)

            ## Technical details
            App version: 1.5.1
            Android version: 14
            Device model: Pixel 8
            Crash: java.lang.IllegalStateException
            Where:
            MainActivity.onCreate(MainActivity.kt:42)
        """.trimIndent()

        assertEquals(expected, ReportText.build(draft))
    }

    @Test
    fun worstCaseCrashSectionStaysWithin4000Chars() {
        val longMsg = "x".repeat(200) + "\u2026"
        val longClass = "io.github.omeg4dev.fmhy.feature.subpackage.VeryLongClassNameForWorstCaseSizeTesting"
        val longFrames12 = List(12) { i ->
            "io.github.omeg4dev.fmhy.feature.subpackage.VeryLongClassNameForWorstCaseSizeTesting.veryLongMethodNameHere$i(SourceFile:${100 + i})"
        }
        val longWrappedFrames6 = List(6) { i ->
            "io.github.omeg4dev.fmhy.feature.subpackage.WrapperClassForWorstCaseTesting.handleWrapperMethod$i(SourceFile:${200 + i})"
        }
        val longEvents15 = List(15) { i -> "-1${i}.5s adblock build start" }

        val env = CrashEnv(
            versionName = "1.6.0",
            versionCode = 26,
            flavor = "github",
            buildType = "release",
            sdkInt = 36,
            abi = "arm64-v8a",
            heapMaxMb = 512,
            heapUsedMb = 480,
            memoryClassMb = 256,
            deviceRamMb = 12288,
            deviceAvailMb = 1024,
            lowRamDevice = false,
            lowMemoryNow = true,
            pssKb = 300_000L,
            rssKb = 400_000L,
            uptimeMs = 5_000_000L,
            sinceInstallMs = 9_000_000L,
        )
        val crash = CrashDetails(
            exceptionClass = longClass,
            frames = longFrames12,
            kind = CrashKind.CRASH,
            message = longMsg,
            thread = "DefaultDispatcher-worker-12",
            wrappedIn = List(3) { ThrowableInfo(longClass, longMsg, longWrappedFrames6) },
            suppressed = List(2) { ThrowableInfo(longClass, longMsg, emptyList()) },
            env = env,
            screen = "Main / SettingsPage",
            events = longEvents15,
            repeatCount = 5,
            exitDescription = longMsg,
        )

        val section = ReportText.buildCrashSection(
            tech = TechnicalInfo("1.6.0", "16", "Some Very Long Device Model Name"),
            crash = crash,
        )

        assertTrue("Expected <= 4000 chars, was ${section.length}", section.length <= 4000)
        assertTrue(section.contains("Crash: $longClass"))
        assertTrue(section.contains("Where:"))
    }

    @Test
    fun buildsTitlesForAllCrashKinds() {
        fun draftFor(kind: CrashKind, cls: String = "java.lang.OutOfMemoryError") = ReportDraft(
            area = ReportArea.OTHER,
            whatWentWrong = "",
            includeTechnical = true,
            includePageUrl = false,
            pageUrl = null,
            isPrivateTab = false,
            technical = null,
            crash = CrashDetails(exceptionClass = cls, frames = emptyList(), kind = kind),
        )

        assertEquals("[Crash] OutOfMemoryError", IssueUrlBuilder.buildTitle(draftFor(CrashKind.CRASH)))
        assertEquals("[ANR] App not responding", IssueUrlBuilder.buildTitle(draftFor(CrashKind.ANR, "ANR")))
        assertEquals("[Crash] Native crash", IssueUrlBuilder.buildTitle(draftFor(CrashKind.NATIVE, "Native crash")))
        assertEquals("[Killed] Low memory", IssueUrlBuilder.buildTitle(draftFor(CrashKind.LOW_MEMORY, "Killed (low memory)")))
        assertEquals("[Killed] Killed (9)", IssueUrlBuilder.buildTitle(draftFor(CrashKind.OTHER_EXIT, "Killed (9)")))
    }
}
