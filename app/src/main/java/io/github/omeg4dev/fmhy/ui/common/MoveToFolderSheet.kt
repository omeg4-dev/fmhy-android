package io.github.omeg4dev.fmhy.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.data.user.Folder
import kotlinx.coroutines.launch

internal sealed interface MoveSheetRow {
    data object NewFolder : MoveSheetRow
    data class Target(
        val folderId: Long?,   // null = "No folder"
        val label: String,     // "No folder" or folder.name
        val count: Int,        // sites currently in it
        val isCurrent: Boolean,
    ) : MoveSheetRow
}

/** "Move to…" for one site, "Move N sites to…" for more (N >= 2). Uses the single ellipsis char U+2026. */
internal fun moveSheetTitle(siteCount: Int): String =
    if (siteCount <= 1) "Move to\u2026" else "Move $siteCount sites to\u2026"

/**
 * Rows in display order: NewFolder, then Target(null, "No folder"), then one Target per folder in the
 * given `folders` order. `counts` is keyed by folder id with null = unfiled; missing key = 0.
 * isCurrent: true only on the row whose id equals the single distinct value of `currentFolderIds`;
 * if `currentFolderIds` is empty or holds 2+ distinct values, no row is current.
 * (currentFolderIds = the folderId of each site being moved, null for unfiled.)
 */
internal fun moveSheetRows(
    folders: List<Folder>,
    counts: Map<Long?, Int>,
    currentFolderIds: Collection<Long?>,
): List<MoveSheetRow> {
    val distinctCurrent = currentFolderIds.distinct()
    val hasSingleCurrent = distinctCurrent.size == 1
    val singleCurrentId = if (hasSingleCurrent) distinctCurrent.single() else null

    return buildList {
        add(MoveSheetRow.NewFolder)
        add(
            MoveSheetRow.Target(
                folderId = null,
                label = "No folder",
                count = counts[null] ?: 0,
                isCurrent = hasSingleCurrent && singleCurrentId == null,
            ),
        )
        for (folder in folders) {
            add(
                MoveSheetRow.Target(
                    folderId = folder.id,
                    label = folder.name,
                    count = counts[folder.id] ?: 0,
                    isCurrent = hasSingleCurrent && singleCurrentId == folder.id,
                ),
            )
        }
    }
}

/** Count saved sites per folder id; null key = sites without folder. */
internal fun folderSiteCounts(folderIds: Iterable<Long?>): Map<Long?, Int> =
    folderIds.groupingBy { it }.eachCount()

@Composable
internal fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var folderName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New folder") },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { folderName = it },
                label = { Text("Folder name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = folderName.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreate(trimmed)
                    }
                    onDismiss()
                },
                enabled = folderName.isNotBlank(),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoveToFolderSheet(
    siteCount: Int,
    folders: List<Folder>,
    counts: Map<Long?, Int>,
    currentFolderIds: Collection<Long?>,
    onDismiss: () -> Unit,
    onMove: (folderId: Long?) -> Unit,
    onCreateAndMove: (name: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }
    val rows = remember(folders, counts, currentFolderIds) {
        moveSheetRows(folders = folders, counts = counts, currentFolderIds = currentFolderIds)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Text(
            text = moveSheetTitle(siteCount),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 0.dp, bottom = 8.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(
                items = rows,
                key = { row ->
                    when (row) {
                        MoveSheetRow.NewFolder -> "new_folder"
                        is MoveSheetRow.Target -> "target_${row.folderId}"
                    }
                },
            ) { row ->
                when (row) {
                    MoveSheetRow.NewFolder -> {
                        NewFolderSheetRow(onClick = { showCreate = true })
                        HorizontalDivider()
                    }
                    is MoveSheetRow.Target -> {
                        TargetFolderSheetRow(
                            row = row,
                            onClick = {
                                onMove(row.folderId)
                                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateFolderDialog(
            onDismiss = { showCreate = false },
            onCreate = { name ->
                onCreateAndMove(name)
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            },
        )
    }
}

@Composable
private fun NewFolderSheetRow(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.CreateNewFolder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = "New folder",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun TargetFolderSheetRow(
    row: MoveSheetRow.Target,
    onClick: () -> Unit,
) {
    val icon = when {
        row.folderId == null -> Icons.Outlined.FolderOff
        row.isCurrent -> Icons.Filled.Folder
        else -> Icons.Outlined.Folder
    }
    val tint = if (row.isCurrent) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .semantics { selected = row.isCurrent }
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = row.label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (row.isCurrent) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = row.count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .padding(start = 12.dp)
                .size(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (row.isCurrent) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
