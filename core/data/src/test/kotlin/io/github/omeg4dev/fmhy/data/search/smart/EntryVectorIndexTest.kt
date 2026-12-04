package io.github.omeg4dev.fmhy.data.search.smart

import androidx.sqlite.execSQL
import io.github.omeg4dev.fmhy.data.DatasetStoreTest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EntryVectorIndexTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun incrementalUpdateDropsDeletedAndReloadsFromDisk() = runTest {
        val model = checkNotNull(javaClass.getResourceAsStream("/smartsearch/mini.bin")).use {
            StaticModelFile.read(it)
        }
        val embedder = StaticEmbedder(model)
        val dbFile = tempFolder.newFile("vectors_test.db")
        val store = DatasetStoreTest.createSampleDb(dbFile)

        store.withConnection { conn ->
            conn.execSQL("INSERT INTO sections (id, title, description, file, ord) VALUES ('video', 'Video', '', 'video.md', 1);")
            conn.execSQL(
                "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                    "VALUES (1, 'e1', 'video', NULL, 1, 'Watch Anime', 'https://a.example', NULL, 'Free stream', '', 'Video > Anime', 0, 0, 0, '[]', '[]', 1000, 1000, NULL);"
            )
            conn.execSQL(
                "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                    "VALUES (2, 'e2', 'video', NULL, 2, 'PDF Drive', 'https://b.example', NULL, 'Free ebook search engine', '', 'Reading > Books', 0, 0, 0, '[]', '[]', 1000, 1000, NULL);"
            )
            conn.execSQL(
                "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                    "VALUES (3, 'e3', 'video', NULL, 3, 'Temp Mail', 'https://c.example', NULL, 'Disposable e-mail', '', 'Privacy > Mail', 0, 0, 0, '[]', '[]', 1000, 1000, NULL);"
            )
        }

        val vecFile = tempFolder.newFile("vectors.bin").apply { delete() }
        val index = EntryVectorIndex(vecFile, embedder)

        val initialProgress = mutableListOf<Pair<Int, Int>>()
        val initialCount = index.update(store) { done, total -> initialProgress.add(done to total) }
        assertEquals(3, initialCount)
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), initialProgress)
        assertEquals(intArrayOf(1, 2, 3).toList(), index.snapshot().nums.toList())

        // Re-run with no changes -> 0 embedded
        val noOpProgress = mutableListOf<Pair<Int, Int>>()
        assertEquals(0, index.update(store) { done, total -> noOpProgress.add(done to total) })
        assertEquals(emptyList<Pair<Int, Int>>(), noOpProgress)

        // Change description of entry 2 -> only 1 row re-embedded
        store.withConnection { conn ->
            conn.execSQL("UPDATE entries SET description = 'Educational ebook search' WHERE num = 2;")
        }
        val editProgress = mutableListOf<Pair<Int, Int>>()
        val editCount = index.update(store) { done, total -> editProgress.add(done to total) }
        assertEquals(1, editCount)
        assertEquals(listOf(1 to 1), editProgress)

        // Delete entry 1 -> row dropped
        store.withConnection { conn ->
            conn.execSQL("DELETE FROM entries WHERE num = 1;")
        }
        val deleteProgress = mutableListOf<Pair<Int, Int>>()
        assertEquals(0, index.update(store) { done, total -> deleteProgress.add(done to total) })
        assertEquals(emptyList<Pair<Int, Int>>(), deleteProgress)
        assertEquals(listOf(2, 3), index.snapshot().nums.toList())

        // Reload from disk into a fresh index and verify identical snapshot
        val reloaded = EntryVectorIndex(vecFile, embedder)
        val inMem = index.snapshot()
        val fromDisk = reloaded.snapshot()
        assertEquals(inMem.datasetVersion, fromDisk.datasetVersion)
        assertArrayEquals(inMem.nums, fromDisk.nums)
        assertArrayEquals(inMem.hashes, fromDisk.hashes)
        assertArrayEquals(inMem.scales, fromDisk.scales, 0f)
        assertArrayEquals(inMem.vecs, fromDisk.vecs)
    }
}
