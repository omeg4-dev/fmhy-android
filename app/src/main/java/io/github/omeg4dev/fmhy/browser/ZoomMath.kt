package io.github.omeg4dev.fmhy.browser

import kotlin.math.pow
import kotlin.math.roundToInt

object ZoomMath {
    /**
     * Zoom level at [fraction] (0..1) of an animation from [from] to [to]. Geometric, so every frame scales the
     * page by the same ratio and zooming in and out feel equally fast.
     */
    fun levelAt(from: Float, to: Float, fraction: Float): Float {
        if (from <= 0f || to <= 0f) return to
        val f = fraction.coerceIn(0f, 1f)
        return (from.toDouble() * (to.toDouble() / from).pow(f.toDouble())).toFloat()
    }

    /**
     * Computes the new scroll position so that content under [tapPos] stays at [tapPos]
     * after scaling by [factor].
     */
    fun targetScroll(scrollBefore: Int, tapPos: Float, factor: Float): Int {
        return ((scrollBefore + tapPos) * factor - tapPos).roundToInt()
    }

    /** Difference between [targetScroll] and [currentScroll]. */
    fun scrollDelta(targetScroll: Int, currentScroll: Int): Int = targetScroll - currentScroll

    /** True when the raw zoom level has fallen below normal page width by more than tolerance. */
    fun isZoomOutBelowNormal(level: Float): Boolean = level < (ZoomLogic.MIN - 0.02f)

    /** True when the raw zoom level has exceeded maximum limit by more than tolerance. */
    fun isZoomInAboveMax(level: Float): Boolean = level > (ZoomLogic.MAX + 0.02f)
}
