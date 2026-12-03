package io.github.omeg4dev.fmhy.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.browser.download.DownloadOfferText
import io.github.omeg4dev.fmhy.ui.common.Motion
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

internal const val DOWNLOAD_BANNER_AUTO_HIDE_MS = 4_000L

data class DownloadStartedNotice(
    val fileName: String,
    val waitsForWifi: Boolean,
) {
    val text: String get() = DownloadOfferText.started(fileName, waitsForWifi)
}

@Stable
class DownloadStartedBannerState {
    var current by mutableStateOf<DownloadStartedNotice?>(null)
        private set

    var generation by mutableIntStateOf(0)
        private set

    fun show(notice: DownloadStartedNotice) {
        current = notice
        generation++
    }

    fun dismiss() {
        current = null
    }

    suspend fun autoHide(delayMs: Long = DOWNLOAD_BANNER_AUTO_HIDE_MS) {
        val gen = generation
        if (current == null) return
        delay(delayMs)
        if (generation == gen) {
            current = null
        }
    }
}

@Composable
fun DownloadStartedPill(
    notice: DownloadStartedNotice?,
    onShow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = remember { mutableStateOf(notice) }
    if (notice != null) shown.value = notice

    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val prevVisible = remember { mutableStateOf(false) }
    val isVisible = notice != null
    if (isVisible && !prevVisible.value) {
        dragOffsetPx = 0f
    }
    if (prevVisible.value != isVisible) {
        prevVisible.value = isVisible
    }

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 24.dp.toPx() }
    val flingThresholdPx = with(density) { 300.dp.toPx() }

    AnimatedVisibility(
        visible = isVisible,
        modifier = modifier,
        enter = fadeIn(Motion.enter()) + slideInVertically(Motion.enter()) { -it },
        exit = fadeOut(Motion.exit()) + slideOutVertically(Motion.exit()) { -it },
    ) {
        shown.value?.let { item ->
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 480.dp)
                    .offset { IntOffset(0, dragOffsetPx.roundToInt()) }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = rememberDraggableState { delta ->
                            dragOffsetPx = (dragOffsetPx + delta).coerceAtMost(0f)
                        },
                        onDragStopped = { velocity ->
                            if (dragOffsetPx < -dismissThresholdPx || velocity < -flingThresholdPx) {
                                onDismiss()
                            } else {
                                dragOffsetPx = 0f
                            }
                        },
                    )
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    TextButton(
                        onClick = onShow,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Text("Show")
                    }
                }
            }
        }
    }
}
