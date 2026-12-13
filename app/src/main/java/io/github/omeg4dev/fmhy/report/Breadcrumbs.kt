package io.github.omeg4dev.fmhy.report

import android.os.SystemClock
import java.util.Locale

/**
 * Fixed-capacity ring buffer of recent compile-time-constant lifecycle/work breadcrumbs
 * and current screen label, safe to call from crash handlers without allocating coroutines.
 */
object Breadcrumbs {
    private const val CAPACITY = 20
    private const val SNAPSHOT_LIMIT = 15

    private val lock = Any()
    private val timestamps = LongArray(CAPACITY)
    private val labels = arrayOfNulls<String>(CAPACITY)
    private var head = 0
    private var count = 0

    @Volatile
    var screen: String? = null

    @Volatile
    private var lastMainScreen: String? = null

    internal var clock: () -> Long = ::defaultElapsedMs

    fun add(label: String) {
        val now = clock()
        synchronized(lock) {
            timestamps[head] = now
            labels[head] = label
            head = (head + 1) % CAPACITY
            if (count < CAPACITY) {
                count++
            }
        }
    }

    fun setMainScreen(label: String) {
        lastMainScreen = label
        screen = "Main / $label"
    }

    fun onMainActivityResumed() {
        add("activity Main")
        val label = lastMainScreen
        screen = if (label != null) "Main / $label" else "Main"
    }

    fun snapshot(nowElapsed: Long): List<String> {
        val out = ArrayList<String>(SNAPSHOT_LIMIT)
        synchronized(lock) {
            val n = minOf(count, SNAPSHOT_LIMIT)
            val start = (head - n + CAPACITY) % CAPACITY
            for (i in 0 until n) {
                val idx = (start + i) % CAPACITY
                val label = labels[idx] ?: continue
                val deltaMs = (nowElapsed - timestamps[idx]).coerceAtLeast(0L)
                val rendered = String.format(Locale.US, "-%.1fs %s", deltaMs / 1000.0, label)
                ReportSanitizer.message(rendered)?.let { out.add(it) }
            }
        }
        return out
    }

    internal fun reset() {
        synchronized(lock) {
            timestamps.fill(0L)
            labels.fill(null)
            head = 0
            count = 0
            screen = null
            lastMainScreen = null
            clock = ::defaultElapsedMs
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun defaultElapsedMs(): Long = try {
        SystemClock.elapsedRealtime()
    } catch (_: RuntimeException) {
        // Unit tests run without Robolectric; Android framework stubs throw RuntimeException.
        0L
    }
}
