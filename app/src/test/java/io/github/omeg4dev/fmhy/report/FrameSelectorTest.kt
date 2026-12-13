package io.github.omeg4dev.fmhy.report

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameSelectorTest {

    @Test
    fun selectsFirstThreePlusDeeperAppFramesWithGapMarkers() {
        val trace = arrayOf(
            StackTraceElement("okio.Buffer", "read", "Buffer.kt", 10),
            StackTraceElement("okio.RealBufferedSource", "require", "RealBufferedSource.kt", 20),
            StackTraceElement("okhttp3.internal.http.CallServerInterceptor", "intercept", "CallServer.kt", 30),
            StackTraceElement("okhttp3.internal.connection.RealCall", "getResponse", "RealCall.kt", 40),
            StackTraceElement("okhttp3.internal.connection.RealCall", "execute", "RealCall.kt", 50),
            StackTraceElement("io.github.omeg4dev.fmhy.data.Sync", "fetch", "Sync.kt", 60),
            StackTraceElement("kotlinx.coroutines.DispatchedTask", "run", "DispatchedTask.kt", 70),
            StackTraceElement("io.github.omeg4dev.fmhy.di.AppContainer", "runSync", "AppContainer.kt", 80),
            StackTraceElement("android.os.Handler", "handleCallback", "Handler.java", 90),
        )

        val selected = FrameSelector.select(trace, appPackage = "io.github.omeg4dev.fmhy", max = 12)

        assertEquals(
            listOf(
                "okio.Buffer.read(Buffer.kt:10)",
                "okio.RealBufferedSource.require(RealBufferedSource.kt:20)",
                "okhttp3.internal.http.CallServerInterceptor.intercept(CallServer.kt:30)",
                "\u2026 2 frames",
                "io.github.omeg4dev.fmhy.data.Sync.fetch(Sync.kt:60)",
                "\u2026 1 frames",
                "io.github.omeg4dev.fmhy.di.AppContainer.runSync(AppContainer.kt:80)",
            ),
            selected,
        )
    }

    @Test
    fun fallsBackToFirstMaxFramesWhenNoAppFrames() {
        val trace = Array(15) { i ->
            StackTraceElement("okio.Buffer", "m$i", "Buffer.kt", 100 + i)
        }

        val selected = FrameSelector.select(trace, appPackage = "io.github.omeg4dev.fmhy", max = 12)

        assertEquals(12, selected.size)
        assertEquals("okio.Buffer.m0(Buffer.kt:100)", selected.first())
        assertEquals("okio.Buffer.m11(Buffer.kt:111)", selected.last())
    }

    @Test
    fun respectsMaxCapWithoutCountingGapMarkers() {
        val trace = arrayOf(
            StackTraceElement("okio.A", "a", "A.kt", 1),
            StackTraceElement("okio.B", "b", "B.kt", 2),
            StackTraceElement("okio.C", "c", "C.kt", 3),
            StackTraceElement("okio.D", "d", "D.kt", 4),
            StackTraceElement("io.github.omeg4dev.fmhy.E", "e", "E.kt", 5),
            StackTraceElement("io.github.omeg4dev.fmhy.F", "f", "F.kt", 6),
            StackTraceElement("io.github.omeg4dev.fmhy.G", "g", "G.kt", 7),
            StackTraceElement("io.github.omeg4dev.fmhy.H", "h", "H.kt", 8),
        )

        val selected = FrameSelector.select(trace, appPackage = "io.github.omeg4dev.fmhy", max = 6)

        assertEquals(
            listOf(
                "okio.A.a(A.kt:1)",
                "okio.B.b(B.kt:2)",
                "okio.C.c(C.kt:3)",
                "\u2026 1 frames",
                "io.github.omeg4dev.fmhy.E.e(E.kt:5)",
                "io.github.omeg4dev.fmhy.F.f(F.kt:6)",
                "io.github.omeg4dev.fmhy.G.g(G.kt:7)",
            ),
            selected,
        )
    }

    @Test
    fun stringOverloadSelectsForAnrFrames() {
        val frames = listOf(
            "android.os.MessageQueue.nativePollOnce(Native method)",
            "android.os.MessageQueue.next(MessageQueue.java:335)",
            "android.os.Looper.loopOnce(Looper.java:161)",
            "android.os.Looper.loop(Looper.java:288)",
            "android.app.ActivityThread.main(ActivityThread.java:7898)",
            "io.github.omeg4dev.fmhy.MainActivity.onCreate(MainActivity.kt:42)",
        )

        val selected = FrameSelector.select(frames, appPackage = "io.github.omeg4dev.fmhy", max = 12)

        assertEquals(
            listOf(
                "android.os.MessageQueue.nativePollOnce(Native method)",
                "android.os.MessageQueue.next(MessageQueue.java:335)",
                "android.os.Looper.loopOnce(Looper.java:161)",
                "\u2026 2 frames",
                "io.github.omeg4dev.fmhy.MainActivity.onCreate(MainActivity.kt:42)",
            ),
            selected,
        )
    }
}
