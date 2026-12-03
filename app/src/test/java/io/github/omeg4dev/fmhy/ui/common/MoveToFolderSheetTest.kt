package io.github.omeg4dev.fmhy.ui.common

import io.github.omeg4dev.fmhy.data.user.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveToFolderSheetTest {

    private val folderA = Folder(id = 1L, name = "Tools", ord = 0, createdAt = 100L)
    private val folderB = Folder(id = 2L, name = "Media", ord = 1, createdAt = 200L)

    @Test
    fun title_singularAndPlural() {
        assertEquals("Move to\u2026", moveSheetTitle(1))
        assertEquals("Move 3 sites to\u2026", moveSheetTitle(3))
    }

    @Test
    fun rowsOrder_newFolderThenNoFolderThenInputFolders() {
        val rows = moveSheetRows(
            folders = listOf(folderB, folderA),
            counts = emptyMap(),
            currentFolderIds = emptyList(),
        )
        assertEquals(4, rows.size)
        assertEquals(MoveSheetRow.NewFolder, rows[0])
        val noFolder = rows[1] as MoveSheetRow.Target
        assertEquals(null, noFolder.folderId)
        assertEquals("No folder", noFolder.label)
        assertEquals(folderB.id, (rows[2] as MoveSheetRow.Target).folderId)
        assertEquals(folderB.name, (rows[2] as MoveSheetRow.Target).label)
        assertEquals(folderA.id, (rows[3] as MoveSheetRow.Target).folderId)
        assertEquals(folderA.name, (rows[3] as MoveSheetRow.Target).label)
    }

    @Test
    fun countsMapped_missingKeyZero_nullKeyForNoFolder() {
        val rows = moveSheetRows(
            folders = listOf(folderA, folderB),
            counts = mapOf(null to 4, 1L to 7),
            currentFolderIds = emptyList(),
        )
        val targets = rows.filterIsInstance<MoveSheetRow.Target>()
        assertEquals(4, targets[0].count)
        assertEquals(7, targets[1].count)
        assertEquals(0, targets[2].count)
    }

    @Test
    fun singleSharedFolderId_marksOnlyThatFolderCurrent() {
        val rows = moveSheetRows(
            folders = listOf(folderA, folderB),
            counts = emptyMap(),
            currentFolderIds = listOf(2L, 2L),
        )
        val targets = rows.filterIsInstance<MoveSheetRow.Target>()
        assertFalse(targets[0].isCurrent)
        assertFalse(targets[1].isCurrent)
        assertTrue(targets[2].isCurrent)
    }

    @Test
    fun allMovedSitesUnfiled_marksOnlyNoFolderCurrent() {
        val rows = moveSheetRows(
            folders = listOf(folderA, folderB),
            counts = emptyMap(),
            currentFolderIds = listOf(null, null),
        )
        val targets = rows.filterIsInstance<MoveSheetRow.Target>()
        assertTrue(targets[0].isCurrent)
        assertFalse(targets[1].isCurrent)
        assertFalse(targets[2].isCurrent)
    }

    @Test
    fun mixedOrEmptyCurrentIds_marksNoRowCurrent() {
        val mixedFolders = moveSheetRows(
            folders = listOf(folderA, folderB),
            counts = emptyMap(),
            currentFolderIds = listOf(1L, 2L),
        ).filterIsInstance<MoveSheetRow.Target>()
        assertTrue(mixedFolders.none { it.isCurrent })

        val mixedWithUnfiled = moveSheetRows(
            folders = listOf(folderA, folderB),
            counts = emptyMap(),
            currentFolderIds = listOf(1L, null),
        ).filterIsInstance<MoveSheetRow.Target>()
        assertTrue(mixedWithUnfiled.none { it.isCurrent })

        val emptyIds = moveSheetRows(
            folders = listOf(folderA, folderB),
            counts = emptyMap(),
            currentFolderIds = emptyList(),
        ).filterIsInstance<MoveSheetRow.Target>()
        assertTrue(emptyIds.none { it.isCurrent })
    }

    @Test
    fun folderSiteCounts_groupsIdsIncludingNull() {
        assertEquals(
            mapOf(1L to 2, null to 1, 2L to 1),
            folderSiteCounts(listOf(1L, 1L, null, 2L)),
        )
    }

    @Test
    fun moveSheetRows_carriesIconAndNullForNoFolder() {
        val iconFolder = Folder(id = 3L, name = "Movies", ord = 2, createdAt = 300L, icon = "🎬")
        val rows = moveSheetRows(
            folders = listOf(iconFolder, folderA),
            counts = emptyMap(),
            currentFolderIds = emptyList(),
        ).filterIsInstance<MoveSheetRow.Target>()

        assertEquals(null, rows[0].icon)
        assertEquals("🎬", rows[1].icon)
        assertEquals(null, rows[2].icon)
        assertEquals("🎬 Movies", folderLabel("Movies", "🎬"))
        assertEquals("Movies", folderLabel("Movies", null))
    }
}
