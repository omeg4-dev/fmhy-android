package io.github.omeg4dev.fmhy.report

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExitReasonsTest {

    @Test
    fun kindForMapsAllReasonsAndImportanceLevels() {
        assertEquals(
            CrashKind.ANR,
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_ANR,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED,
            ),
        )
        assertEquals(
            CrashKind.NATIVE,
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_CRASH_NATIVE,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
            ),
        )
        assertEquals(
            CrashKind.LOW_MEMORY,
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_LOW_MEMORY,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
            ),
        )
        assertEquals(
            CrashKind.LOW_MEMORY,
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_LOW_MEMORY,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE,
            ),
        )
        assertNull(
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_LOW_MEMORY,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED,
            ),
        )
        assertEquals(
            CrashKind.OTHER_EXIT,
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED,
            ),
        )
        assertEquals(
            CrashKind.OTHER_EXIT,
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
            ),
        )
        assertNull(
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_CRASH,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
            ),
        )
        assertNull(
            ExitReasons.kindFor(
                ApplicationExitInfo.REASON_USER_REQUESTED,
                ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
            ),
        )
    }

    @Test
    fun parseAnrMainFramesExtractsOnlyMainThreadFrames() {
        val trace = """
            "Binder:123_1" prio=5 tid=2 Native
              | group="main" sCount=1
              at android.os.BinderProxy.transactNative(Native method)
              at io.github.omeg4dev.fmhy.Other.shouldNotAppear(Other.kt:1)

            "main" prio=5 tid=1 Sleeping
              | group="main" sCount=1
              native: #00 pc 00001 libc.so
              at android.os.MessageQueue.nativePollOnce(Native method)
              at android.os.MessageQueue.next(MessageQueue.java:335)
              at android.os.Looper.loopOnce(Looper.java:161)
              at android.os.Looper.loop(Looper.java:288)
              at io.github.omeg4dev.fmhy.MainActivity.onCreate(MainActivity.kt:42)

            "AsyncTask #1" prio=5 tid=3 Waiting
              at io.github.omeg4dev.fmhy.Bg.bgWork(Bg.kt:99)
        """.trimIndent()

        val frames = ExitReasons.parseAnrMainFrames(trace.byteInputStream())

        assertEquals(
            listOf(
                "android.os.MessageQueue.nativePollOnce(Native method)",
                "android.os.MessageQueue.next(MessageQueue.java:335)",
                "android.os.Looper.loopOnce(Looper.java:161)",
                "\u2026 1 frames",
                "io.github.omeg4dev.fmhy.MainActivity.onCreate(MainActivity.kt:42)",
            ),
            frames,
        )
    }

    @Test
    fun parseAnrMainFramesReturnsEmptyWhenNoMainThread() {
        val trace = """
            "Binder:123_1" prio=5 tid=2 Native
              at android.os.BinderProxy.transactNative(Native method)

            "FinalizerDaemon" prio=5 tid=3 Waiting
              at java.lang.Object.wait(Native method)
        """.trimIndent()

        val frames = ExitReasons.parseAnrMainFrames(trace.byteInputStream())

        assertTrue(frames.isEmpty())
    }
}
