package io.github.omeg4dev.fmhy.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedRowMarkingTest {

    @Test
    fun notSaved_returnsNull() {
        val result = savedRowMarking(
            entryId = "e1",
            alternativeIds = listOf("a1", "a2"),
            savedIds = setOf("other"),
            savedInfo = { SavedInfo(folderName = "Tools", note = "note") },
        )
        assertNull(result)
    }

    @Test
    fun primarySaved_extractsFolderAndFirstTrimmedNoteLine() {
        val result = savedRowMarking(
            entryId = "e1",
            alternativeIds = listOf("a1"),
            savedIds = setOf("e1"),
            savedInfo = { id ->
                if (id == "e1") SavedInfo(folderName = "Tools", note = "  first line\nsecond") else null
            },
        )
        assertEquals(SavedRowMarking(folderLabel = "Tools", notePreview = "first line"), result)
    }

    @Test
    fun onlySecondAlternativeSaved_usesThatAlternativeInfo() {
        val result = savedRowMarking(
            entryId = "e1",
            alternativeIds = listOf("a1", "a2"),
            savedIds = setOf("a2"),
            savedInfo = { id ->
                when (id) {
                    "a1" -> SavedInfo(folderName = "Wrong", note = "wrong")
                    "a2" -> SavedInfo(folderName = "AltFolder", note = "alt note")
                    else -> null
                }
            },
        )
        assertEquals(SavedRowMarking(folderLabel = "AltFolder", notePreview = "alt note"), result)
    }

    @Test
    fun primaryAndAlternativeSaved_primaryInfoWins() {
        val result = savedRowMarking(
            entryId = "e1",
            alternativeIds = listOf("a1"),
            savedIds = setOf("e1", "a1"),
            savedInfo = { id ->
                when (id) {
                    "e1" -> SavedInfo(folderName = "Primary", note = "primary note")
                    "a1" -> SavedInfo(folderName = "Alt", note = "alt note")
                    else -> null
                }
            },
        )
        assertEquals(SavedRowMarking(folderLabel = "Primary", notePreview = "primary note"), result)
    }

    @Test
    fun savedWithNullInfo_returnsEmptyMarking() {
        val result = savedRowMarking(
            entryId = "e1",
            alternativeIds = emptyList(),
            savedIds = setOf("e1"),
            savedInfo = { null },
        )
        assertEquals(SavedRowMarking(folderLabel = null, notePreview = null), result)
    }

    @Test
    fun blankFolderAndWhitespaceNote_bothNull() {
        val result = savedRowMarking(
            entryId = "e1",
            alternativeIds = emptyList(),
            savedIds = setOf("e1"),
            savedInfo = { SavedInfo(folderName = "   ", note = " \n\t \n ") },
        )
        assertEquals(SavedRowMarking(folderLabel = null, notePreview = null), result)
    }

    @Test
    fun folderIconIncludedInFolderLabel() {
        val result = savedRowMarking(
            entryId = "e1",
            alternativeIds = emptyList(),
            savedIds = setOf("e1"),
            savedInfo = { SavedInfo(folderName = "Movies", folderIcon = "🎬") },
        )
        assertEquals(SavedRowMarking(folderLabel = "🎬 Movies", notePreview = null), result)
    }
}
