package io.github.omeg4dev.fmhy.ui.whatsnew

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omeg4dev.fmhy.data.model.ChangeKind

private val CHIP_ORDER: List<ChangeKind> = listOf(
    ChangeKind.ADDED,
    ChangeKind.REMOVED,
    ChangeKind.STARRED,
    ChangeKind.URL_CHANGED,
    ChangeKind.RENAMED,
    ChangeKind.MOVED,
    ChangeKind.UNSTARRED,
)

private fun shortChipLabel(kind: ChangeKind, count: Int): String = when (kind) {
    ChangeKind.ADDED -> "+ $count"
    ChangeKind.REMOVED -> "− $count"
    ChangeKind.STARRED -> "★ $count"
    ChangeKind.URL_CHANGED -> "Link $count"
    ChangeKind.RENAMED -> "Ren $count"
    ChangeKind.MOVED -> "Mov $count"
    ChangeKind.UNSTARRED -> "Unst $count"
    ChangeKind.EDITED -> "Edits $count"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KindFilterChips(
    counts: Map<ChangeKind, Int>,
    allCount: Int,
    selectedTypes: Set<ChangeKind>,
    onSelectAll: () -> Unit,
    onSelectKind: (ChangeKind) -> Unit,
    onToggleEdits: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isAllSelected = selectedTypes.isEmpty() ||
        selectedTypes == ChangeKind.entries.toSet() ||
        selectedTypes == WhatsNewGrouping.DEFAULT_TYPES
    val editsIncluded = selectedTypes.isEmpty() || ChangeKind.EDITED in selectedTypes
    val softAccentBg = colors.primary.copy(alpha = 0.14f).compositeOver(colors.surface)

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
        FlowRow(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            KindChipPill(
                text = "All $allCount",
                description = "All $allCount",
                selected = isAllSelected,
                selectedBg = softAccentBg,
                selectedFg = colors.primary,
                onClick = onSelectAll,
                showCheck = isAllSelected,
            )

            CHIP_ORDER.forEach { kind ->
                val count = counts[kind] ?: 0
                val isSelected = selectedTypes == setOf(kind)
                if (count > 0 || isSelected) {
                    val look = kind.style()
                    KindChipPill(
                        text = shortChipLabel(kind, count),
                        description = "${kind.label()} $count",
                        selected = isSelected || isAllSelected,
                        selectedBg = look.containerColor,
                        selectedFg = look.contentColor,
                        onClick = { onSelectKind(kind) },
                        showCheck = isSelected,
                    )
                }
            }

            val editCount = counts[ChangeKind.EDITED] ?: 0
            val editsIsolated = selectedTypes == setOf(ChangeKind.EDITED)
            if (editCount > 0 || editsIncluded) {
                val look = ChangeKind.EDITED.style()
                val active = editsIncluded
                KindChipPill(
                    text = if (active) shortChipLabel(ChangeKind.EDITED, editCount) else "+ $editCount Edits",
                    description = "${ChangeKind.EDITED.label()} $editCount",
                    selected = active,
                    selectedBg = look.containerColor,
                    selectedFg = look.contentColor,
                    onClick = onToggleEdits,
                    showCheck = editsIsolated,
                )
            }
        }
    }
}

@Composable
private fun KindChipPill(
    text: String,
    description: String,
    selected: Boolean,
    selectedBg: Color,
    selectedFg: Color,
    onClick: () -> Unit,
    showCheck: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) selectedBg else colors.surfaceContainerLow,
        border = if (selected) null else BorderStroke(0.5.dp, colors.outlineVariant),
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showCheck) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = selectedFg,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum",
                ),
                fontWeight = FontWeight.SemiBold,
                color = if (selected) selectedFg else colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
