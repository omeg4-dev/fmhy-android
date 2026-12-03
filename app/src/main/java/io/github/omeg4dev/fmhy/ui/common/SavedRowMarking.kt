package io.github.omeg4dev.fmhy.ui.common

internal data class SavedRowMarking(
    val folderLabel: String?,
    val notePreview: String?,
)

/** Returns marking metadata for a saved row, or null when neither the entry nor any alternative is saved. */
internal fun savedRowMarking(
    entryId: String,
    alternativeIds: List<String>,
    savedIds: Set<String>,
    savedInfo: (String) -> SavedInfo?,
): SavedRowMarking? {
    val infoId = if (entryId in savedIds) {
        entryId
    } else {
        alternativeIds.firstOrNull { it in savedIds } ?: return null
    }
    val info = savedInfo(infoId) ?: return SavedRowMarking(folderLabel = null, notePreview = null)
    val folderLabel = info.folderName?.takeIf { it.isNotBlank() }?.let { folderLabel(it, info.folderIcon) }
    val notePreview = info.note
        .lineSequence()
        .firstOrNull { it.isNotBlank() }
        ?.trim()
    return SavedRowMarking(
        folderLabel = folderLabel,
        notePreview = notePreview,
    )
}
