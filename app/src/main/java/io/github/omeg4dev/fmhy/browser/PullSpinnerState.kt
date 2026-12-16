package io.github.omeg4dev.fmhy.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Whether the pull-to-refresh circle spins (BUG-37). The loading flag alone is not enough: WebView can
 * refuse a reload without ever reporting progress, and a page can be on screen while its load never ends.
 */
internal class PullSpinnerState {
    var spinning by mutableStateOf(false)
        private set
    private var handledPulls = 0

    /**
     * Run from an effect keyed on all three values; [pulls] counts the pulls that asked for a reload.
     * [hide] moves the indicator away: it may sit at the threshold without ever having spun.
     */
    suspend fun run(isLoading: Boolean, pageVisible: Boolean, pulls: Int, hide: suspend () -> Unit) {
        if (isLoading) {
            handledPulls = pulls
            spinning = true
            if (!pageVisible) return
            delay(VISIBLE_GRACE_MS)
        } else if (pulls != handledPulls) {
            // The loading flag arrives a few frames after the pull, or never.
            delay(START_GRACE_MS)
            handledPulls = pulls
        }
        spinning = false
        hide()
    }

    companion object {
        const val START_GRACE_MS = 600L
        const val VISIBLE_GRACE_MS = 600L
    }
}
