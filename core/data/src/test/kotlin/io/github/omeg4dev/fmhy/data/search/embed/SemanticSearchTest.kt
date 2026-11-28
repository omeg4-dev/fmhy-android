package io.github.omeg4dev.fmhy.data.search.embed

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import io.github.omeg4dev.fmhy.data.DatasetStore
import io.github.omeg4dev.fmhy.data.DatasetStoreTest
import io.github.omeg4dev.fmhy.data.search.MatchMode
import io.github.omeg4dev.fmhy.data.search.SearchEngine
import io.github.omeg4dev.fmhy.data.search.SearchResults
import kotlin.math.sqrt
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SemanticSearchTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Maps words onto shared "meaning" axes, so films and movies land on the same vector. */
    private class ConceptEmbedder : TextEmbedder {
        val concepts = mapOf("movies" to 0, "films" to 0, "cinema" to 0, "stream" to 0, "books" to 1, "ebooks" to 1, "textbooks" to 1)
        var calls = 0
        override val dim = 4
        override fun embed(texts: List<String>): List<FloatArray> = texts.map { text ->
            calls++
            val v = FloatArray(dim)
            for (w in text.lowercase().split(Regex("[^a-z]+"))) concepts[w]?.let { v[it] += 1f }
            val n = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
            if (n > 0) v.map { it / n }.toFloatArray() else v
        }
        override fun embedQuery(query: String) = embed(listOf(query)).single()
        override fun close() = Unit
    }

    private fun insert(conn: SQLiteConnection, num: Int, section: String, name: String, desc: String, tier: Int = 0) {
        conn.execSQL(
            "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                "VALUES ($num, 'e$num', '$section', NULL, $num, '$name', 'https://e$num.example', NULL, '$desc', '', 'Section › Sub', $tier, 0, 0, '[]', '[]', 1000, 1000, NULL);",
        )
    }

    private suspend fun store(): DatasetStore {
        val store = DatasetStoreTest.createSampleDb(tempFolder.newFile("db.sqlite"))
        store.withConnection { conn ->
            conn.execSQL("INSERT INTO sections (id, title, description, file, ord) VALUES ('video', 'Video', '', 'video.md', 1);")
            conn.execSQL("INSERT INTO sections (id, title, description, file, ord) VALUES ('reading', 'Reading', '', 'reading.md', 2);")
            insert(conn, 1, "video", "Cineby", "Watch movies online", tier = 1)
            insert(conn, 2, "video", "Flixer", "Stream cinema")
            insert(conn, 3, "reading", "Anna Archive", "Ebooks and papers")
            insert(conn, 4, "video", "Films Hub", "Database of films")
        }
        return store
    }

    private fun SearchResults.names() = groups.flatMap { it.hits }.map { it.entry.name }
    private fun SearchResults.related() = groups.flatMap { it.hits }.filter { it.related }.map { it.entry.name }

    @Test
    fun refreshEmbedsOnlyMissingOrChangedEntries() = runTest {
        val store = store()
        val embedder = ConceptEmbedder()
        val semantic = SemanticSearch(store, { embedder })
        assertEquals(4, semantic.refresh())
        assertEquals(0, semantic.refresh())

        store.withConnection { it.execSQL("UPDATE entries SET description = 'Textbooks' WHERE num = 2") }
        assertEquals(1, semantic.refresh())
        assertEquals(listOf(2, 3), semantic.rank("books").map { it.first }.sorted())

        store.withConnection { it.execSQL("DELETE FROM entries WHERE num = 3") }
        assertEquals(0, semantic.refresh())
        assertEquals(listOf(2), semantic.rank("books").map { it.first })
    }

    @Test
    fun rankCatchesUpAfterSyncBumpsVersion() = runTest {
        val store = store()
        val semantic = SemanticSearch(store, { ConceptEmbedder() }).also { it.refresh() }
        assertEquals(listOf(3), semantic.rank("books").map { it.first })
        store.withConnection {
            it.execSQL("UPDATE entries SET description = 'Textbooks' WHERE num = 2")
            it.execSQL("INSERT OR REPLACE INTO meta (key, value) VALUES ('version', '99')")
        }
        assertEquals(listOf(2, 3), semantic.rank("books").map { it.first }.sorted())
    }

    @Test
    fun semanticMatchesJoinKeywordHitsAsRelated() = runTest {
        val store = store()
        val semantic = SemanticSearch(store, { ConceptEmbedder() }).also { it.refresh() }
        val results = SearchEngine(store, semantic).search("films")
        assertEquals("Films Hub", results.names().first())
        assertEquals(setOf("Cineby", "Flixer"), results.related().toSet())
        assertFalse(results.groups.flatMap { it.hits }.single { it.entry.name == "Films Hub" }.related)
    }

    @Test
    fun operatorsFilterSemanticCandidates() = runTest {
        val store = store()
        val semantic = SemanticSearch(store, { ConceptEmbedder() }).also { it.refresh() }
        val engine = SearchEngine(store, semantic)
        assertEquals(listOf("Cineby"), engine.search("films is:starred").names())
        assertEquals(listOf("Films Hub", "Cineby"), engine.search("films -stream").names())
        assertTrue(engine.search("films in:reading").names().isEmpty())
    }

    @Test
    fun exactModeAndSwitchStayKeywordOnly() = runTest {
        val store = store()
        val semantic = SemanticSearch(store, { ConceptEmbedder() }).also { it.refresh() }
        val engine = SearchEngine(store, semantic)
        assertEquals(listOf("Films Hub"), engine.search("films", mode = MatchMode.EXACT).names())
        assertEquals(listOf("Films Hub"), engine.search("films", useSemantic = false).names())
    }

    @Test
    fun quantizedDotMatchesFloatDot() {
        val v = floatArrayOf(0.6f, -0.8f, 0f, 0.001f)
        val (bytes, scale) = EntryVectors.quantize(v)
        val dot = v.indices.sumOf { (v[it] * bytes[it] * scale).toDouble() }
        assertEquals(1.0, dot, 0.01)
    }
}
