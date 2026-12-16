package io.github.omeg4dev.fmhy.baselineprofile

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PERF-03 zoom scenarios: frame timings while pinching and during the double-tap zoom animation.
 * Needs a page at [PAGE_URL]: on the host run `python3 tools/scroll-flicker-check.py serve 8791`.
 * Run only on the emulator (ANDROID_SERIAL=emulator-5554), compare before/after on the same boot conditions:
 *   ./gw :baselineprofile:connectedGithubBenchmarkReleaseAndroidTest \
 *     -Pandroid.testInstrumentationRunnerArguments.class=io.github.omeg4dev.fmhy.baselineprofile.ZoomBenchmarks \
 *     -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR \
 *     -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
 */
@RunWith(AndroidJUnit4::class)
class ZoomBenchmarks {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test fun pinchZoom() = zoom {
        repeat(3) {
            pinch(open = true)
            pinch(open = false)
        }
    }

    @Test fun doubleTapZoom() = zoom {
        val page = webView()
        val x = page.visibleCenter.x.toFloat()
        val y = page.visibleCenter.y.toFloat()
        repeat(3) {
            doubleTap(x, y)
            Thread.sleep(700)
            doubleTap(x, y)
            Thread.sleep(700)
        }
    }

    private fun zoom(measure: MacrobenchmarkScope.() -> Unit) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = null,
        iterations = 8,
        setupBlock = {
            killProcess()
            pressHome()
            openTestPage()
        },
        measureBlock = measure,
    )
}

/** Override with -Pandroid.testInstrumentationRunnerArguments.zoomPage=URL (e.g. a page without a viewport tag). */
private val PAGE_URL: String
    get() = InstrumentationRegistry.getArguments().getString("zoomPage") ?: "http://10.0.2.2:8791/"
private const val TIMEOUT = 15_000L

private fun MacrobenchmarkScope.openTestPage() {
    device.executeShellCommand(
        "am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT $PAGE_URL " +
            "-n $PACKAGE/.CheckLinkActivity"
    )
    val open = device.wait(Until.findObject(By.text("Open")), TIMEOUT) ?: error("Check link sheet not shown")
    open.click()
    webView()
    // Let the page paint and the bars settle before measuring.
    Thread.sleep(2_500)
    device.waitForIdle()
}

private fun MacrobenchmarkScope.webView(): UiObject2 =
    device.wait(Until.findObject(By.clazz("android.webkit.WebView")), TIMEOUT) ?: error("No WebView on screen")

private fun MacrobenchmarkScope.pinch(open: Boolean) {
    val page = webView()
    page.setGestureMargin(device.displayWidth / 6)
    if (open) page.pinchOpen(0.8f, 900) else page.pinchClose(0.8f, 900)
    Thread.sleep(400)
}

/** Two taps 70 ms apart, injected directly: two UiDevice.click calls are too slow for a double tap. */
internal fun doubleTap(x: Float, y: Float) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    fun inject(action: Int, downTime: Long, time: Long) {
        val ev = MotionEvent.obtain(downTime, time, action, x, y, 0)
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        automation.injectInputEvent(ev, true)
        ev.recycle()
    }
    repeat(2) { i ->
        val down = SystemClock.uptimeMillis()
        inject(MotionEvent.ACTION_DOWN, down, down)
        SystemClock.sleep(40)
        inject(MotionEvent.ACTION_UP, down, SystemClock.uptimeMillis())
        if (i == 0) SystemClock.sleep(70)
    }
}
