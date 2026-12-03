package io.github.omeg4dev.fmhy.ui.common

import android.view.ContextThemeWrapper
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import io.github.omeg4dev.fmhy.R
import io.github.omeg4dev.fmhy.theme.LocalIsDarkTheme

private const val EMOJI_GRID_COLUMNS = 8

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
        AndroidView(
            factory = { ctx ->
                val themeRes = if (isDark) {
                    R.style.Theme_FMHY_EmojiPickerDark
                } else {
                    R.style.Theme_FMHY_EmojiPickerLight
                }
                EmojiPickerView(ContextThemeWrapper(ctx, themeRes)).apply {
                    emojiGridColumns = EMOJI_GRID_COLUMNS
                    setOnEmojiPickedListener { item -> currentOnPick(item.emoji) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .padding(horizontal = 8.dp),
        )
    }
}
