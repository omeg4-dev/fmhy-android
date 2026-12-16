package io.github.omeg4dev.fmhy.baselineprofile

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.regex.Pattern

/**
 * The zoom % pill after PERF-03 (pinch steps feed only the pill): it shows on double-tap and pinch, hides 1.5 s
 * after the last change (BUG-38), and a tap on it zooms back to 100 %. Same page and run setup as [ZoomBenchmarks],
 * run with `-e class io.github.omeg4dev.fmhy.baselineprofile.ZoomPillCheck`.
 */
@RunWith(AndroidJUnit4::class)
class ZoomPillCheck {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val pill = By.text(Pattern.compile("\\d+ %"))

    @Test fun pillShowsHidesAndResets() {
        device.executeShellCommand("am force-stop $PACKAGE")
        device.executeShellCommand(
            "am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT " +
                "http://10.0.2.2:8791/ -n $PACKAGE/.CheckLinkActivity"
        )
        device.wait(Until.findObject(By.text("Open")), 15_000)?.click() ?: error("Check link sheet not shown")
        val page = device.wait(Until.findObject(By.clazz("android.webkit.WebView")), 15_000) ?: error("No WebView")
        Thread.sleep(3_000)

        doubleTap(page.visibleCenter.x.toFloat(), page.visibleCenter.y.toFloat())
        assertTrue("pill shows 250 % after double-tap", device.wait(Until.hasObject(By.text("250 %")), 3_000))
        assertTrue("pill hides after double-tap", device.wait(Until.gone(pill), 4_000))

        doubleTap(page.visibleCenter.x.toFloat(), page.visibleCenter.y.toFloat())
        assertTrue("pill shows 100 % after double-tap out", device.wait(Until.hasObject(By.text("100 %")), 3_000))
        assertTrue("pill hides after double-tap out", device.wait(Until.gone(pill), 4_000))

        page.setGestureMargin(device.displayWidth / 6)
        page.pinchOpen(0.8f, 900)
        val shown = device.wait(Until.findObject(pill), 3_000)
        assertTrue("pill shows after pinch", shown != null && shown.text != "100 %")
        shown!!.click()
        assertTrue("pill hides after the tap", device.wait(Until.gone(pill), 4_000))
        // Back at 100 %, a double-tap zooms in to 250 % (from above 150 % it would zoom out to 100 %).
        doubleTap(page.visibleCenter.x.toFloat(), page.visibleCenter.y.toFloat())
        assertTrue("pill tap had reset the zoom to 100 %", device.wait(Until.hasObject(By.text("250 %")), 3_000))
    }
}
