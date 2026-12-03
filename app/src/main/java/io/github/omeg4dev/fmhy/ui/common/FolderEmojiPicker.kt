package io.github.omeg4dev.fmhy.ui.common

import android.content.Context
import android.text.TextPaint
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import io.github.omeg4dev.fmhy.R
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme

/** Text size EmojiView (emoji2-emojipicker 1.7.0) draws each emoji at, into a bitmap it then scales to the cell. */
private const val EMOJI_DRAW_TEXT_SIZE_SP = 30f
private val PICKER_HORIZONTAL_PADDING = 8.dp

/**
 * Columns for the emoji grid so a cell is never wider than the emoji bitmap: EmojiView stretches its
 * fixed-size bitmap to the cell without filtering, so any upscaling looks pixelated.
 */
internal fun emojiPickerColumns(availableWidthPx: Int, emojiBitmapPx: Int): Int {
    if (availableWidthPx <= 0 || emojiBitmapPx <= 0) return 1
    return ((availableWidthPx + emojiBitmapPx - 1) / emojiBitmapPx).coerceAtLeast(1)
}

/** Same size EmojiView gives its offscreen bitmap: font-metrics height of a 30 sp TextPaint. */
private fun emojiBitmapPx(context: Context): Int {
    val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG or TextPaint.FILTER_BITMAP_FLAG).apply {
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, EMOJI_DRAW_TEXT_SIZE_SP, context.resources.displayMetrics)
    }
    val metrics = paint.fontMetricsInt
    return metrics.bottom - metrics.top
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderEmojiPickerSheet(
    currentIcon: String,
    onPick: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val currentOnPick by rememberUpdatedState(onPick)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetGesturesEnabled = false,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        ) {
            Text(
                text = "Folder icon",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (currentIcon.isNotEmpty()) {
                TextButton(onClick = onRemove) {
                    Text("Remove")
                }
            }
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .padding(horizontal = PICKER_HORIZONTAL_PADDING),
        ) {
            val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
            AndroidView(
                factory = { ctx ->
                    val themeRes = if (isDark) {
                        R.style.Theme_FMHY_EmojiPickerDark
                    } else {
                        R.style.Theme_FMHY_EmojiPickerLight
                    }
                    EmojiPickerView(ContextThemeWrapper(ctx, themeRes)).apply {
                        emojiGridColumns = emojiPickerColumns(widthPx, emojiBitmapPx(ctx))
                        setOnEmojiPickedListener { item -> currentOnPick(item.emoji) }
                    }
                },
                update = { view ->
                    val columns = emojiPickerColumns(widthPx, emojiBitmapPx(view.context))
                    if (view.emojiGridColumns != columns) view.emojiGridColumns = columns
                },
                modifier = Modifier.fillMaxWidth().height(360.dp),
            )
        }
    }
}
