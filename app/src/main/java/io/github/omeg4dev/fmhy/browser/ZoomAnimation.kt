package io.github.omeg4dev.fmhy.browser

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.animation.PathInterpolator
import android.webkit.WebView
import io.github.omeg4dev.fmhy.ui.common.Motion
import kotlin.math.abs

/**
 * Animates the page zoom from [fromLevel] to [targetLevel], one `zoomBy` per display frame (PERF-03: fixed 30 ms
 * steps looked stepped at ~30 fps). With [tapX]/[tapY] the content under that point stays in place. A new
 * animation on the tab cancels the running one, which keeps the level it reached.
 */
internal fun animateZoom(
    webView: WebView,
    record: TabRecord,
    targetLevel: Float,
    tapX: Float? = null,
    tapY: Float? = null,
    fromLevel: Float? = null,
    durationMs: Long = Motion.MEDIUM.toLong(),
    onFinish: () -> Unit = {},
) {
    record.zoomAnimator?.cancel()
    val from = fromLevel ?: ZoomLogic.clamp(record.zoomLevel)
    val to = ZoomLogic.clamp(targetLevel)
    if (from <= 0f || abs(to / from - 1f) < 0.005f) return

    record.isProgrammaticZoom = true
    var applied = from
    val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = durationMs
        interpolator = EMPHASIZED
    }
    animator.addUpdateListener {
        if (record.webView !== webView) {
            animator.cancel()
            return@addUpdateListener
        }
        val level = ZoomMath.levelAt(from, to, it.animatedFraction)
        val factor = level / applied
        if (abs(factor - 1f) < 0.0005f) return@addUpdateListener
        val scrollBeforeX = webView.scrollX
        val scrollBeforeY = webView.scrollY
        webView.zoomBy(factor)
        applied = level
        if (tapX != null && tapY != null) {
            val dx = ZoomMath.scrollDelta(ZoomMath.targetScroll(scrollBeforeX, tapX, factor), webView.scrollX)
            val dy = ZoomMath.scrollDelta(ZoomMath.targetScroll(scrollBeforeY, tapY, factor), webView.scrollY)
            if (dx != 0 || dy != 0) webView.scrollBy(dx, dy)
        }
    }
    animator.addListener(object : AnimatorListenerAdapter() {
        private var cancelled = false

        override fun onAnimationCancel(animation: Animator) {
            cancelled = true
        }

        override fun onAnimationEnd(animation: Animator) {
            if (record.zoomAnimator === animator) record.zoomAnimator = null
            record.isProgrammaticZoom = false
            record.zoomLevel = ZoomLogic.clamp(if (cancelled) applied else to)
            onFinish()
        }
    })
    record.zoomAnimator = animator
    animator.start()
}

/**
 * Eases a pinch that went past 100–500 % back to the limit, but only once no finger is down: settling while the
 * pinch still runs fights the fingers (PERF-03). [rawLevel] is the unclamped level.
 */
internal fun settleZoomIfOutOfRange(webView: WebView, record: TabRecord, rawLevel: Float, onFinish: () -> Unit) {
    if (record.multiTouch || record.zoomAnimator != null) return
    if (!ZoomMath.isZoomOutBelowNormal(rawLevel) && !ZoomMath.isZoomInAboveMax(rawLevel)) return
    val target = ZoomLogic.clamp(ZoomLogic.softLimit(rawLevel))
    animateZoom(webView, record, target, fromLevel = rawLevel, durationMs = Motion.SHORT.toLong(), onFinish = onFinish)
}

/**
 * Keeps [TabRecord.multiTouch] in step with the fingers on the page; when a pinch ends past the limits, settles it.
 * Call from the WebView's touch listener for every event.
 */
internal fun trackPinchFingers(webView: WebView, record: TabRecord, event: MotionEvent, onFinish: () -> Unit) {
    val fingers = when (event.actionMasked) {
        MotionEvent.ACTION_POINTER_UP -> event.pointerCount - 1
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> 0
        else -> event.pointerCount
    }
    val wasPinching = record.multiTouch
    record.multiTouch = fingers >= 2
    if (wasPinching && !record.multiTouch) {
        rawZoomLevel(webView, record)?.let { settleZoomIfOutOfRange(webView, record, it, onFinish) }
    }
}

/** The tab's current unclamped zoom level, or null before the page's 1x scale is known. */
internal fun rawZoomLevel(webView: WebView, record: TabRecord): Float? {
    if (record.zoomBaseScale <= 0f) return null
    @Suppress("DEPRECATION")
    val scale = webView.scale
    return if (scale > 0f) scale / record.zoomBaseScale else null
}

/** [Motion.Emphasized] as a View interpolator. */
private val EMPHASIZED = PathInterpolator(0.2f, 0f, 0f, 1f)
