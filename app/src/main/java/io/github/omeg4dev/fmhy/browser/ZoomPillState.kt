package io.github.omeg4dev.fmhy.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Visibility of the zoom % pill. */
internal class ZoomPillState {
    var visible by mutableStateOf(false)
        private set
    private var tabId: Long? = null
    private var shownLevel = 1f

    fun hide() {
        visible = false
    }

    /**
     * Run from an effect keyed on tab and level. Every change cancels the previous run, also one too small
     * to show the pill, so a visible pill always starts its hide timer again (BUG-38).
     */
    suspend fun onZoom(id: Long?, level: Float) {
        if (id == null || id != tabId) {
            tabId = id
            shownLevel = level
            visible = false
            return
        }
        if (abs(level - shownLevel) > 0.005f) {
            shownLevel = level
            visible = true
        }
        if (visible) {
            delay(HIDE_AFTER_MS)
            visible = false
        }
    }

    companion object {
        const val HIDE_AFTER_MS = 1500L
    }
}
