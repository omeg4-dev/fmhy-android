package io.github.omeg4dev.fmhy.ui.whatsnew

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.data.model.ChangeKind

private val CHIP_ORDER: List<ChangeKind> = listOf(
    ChangeKind.ADDED,
    ChangeKind.REMOVED,
    ChangeKind.STARRED,
    ChangeKind.UNSTARRED,
    ChangeKind.URL_CHANGED,
    ChangeKind.RENAMED,
    ChangeKind.MOVED,
    ChangeKind.EDITED,
)

@Composable
internal fun KindFilterChips(
    counts: Map<ChangeKind, Int>,
    total: Int,
    selectedTypes: Set<ChangeKind>,
    onSelectAll: () -> Unit,
    onSelectKind: (ChangeKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAllSelected = selectedTypes.isEmpty() || selectedTypes == ChangeKind.entries.toSet()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = isAllSelected,
            onClick = onSelectAll,
            label = { Text("All $total") },
            leadingIcon = if (isAllSelected) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                }
            } else null,
        )

        CHIP_ORDER.forEach { kind ->
            val count = counts[kind] ?: 0
            if (count > 0) {
                val look = kind.style()
                val isSelected = selectedTypes == setOf(kind)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectKind(kind) },
                    label = { Text("${kind.label()} $count") },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = look.containerColor,
                        selectedLabelColor = look.contentColor,
                        selectedLeadingIconColor = look.contentColor,
                    ),
                )
            }
        }
    }
}
