package io.github.omeg4dev.fmhy.data.search.smart

import androidx.sqlite.execSQL
import io.github.omeg4dev.fmhy.data.DatasetStore
import io.github.omeg4dev.fmhy.data.DatasetStoreTest
import io.github.omeg4dev.fmhy.data.search.MatchMode
import io.github.omeg4dev.fmhy.data.search.SearchEngine
import io.github.omeg4dev.fmhy.data.search.SearchResults
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SmartSearchEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun fakeModel(vocab: List<String>, vectors: Array<FloatArray>): StaticModel {
        val dim = vectors[0].size
        val scales = FloatArray(vocab.size)
        val weights = ByteArray(vocab.size * dim)
        for (i in vocab.indices) {
            val (q, scale) = EntryVectorIndex.quantize(vectors[i])
            scales[i] = scale
            q.copyInto(weights, i * dim)
        }
        return StaticModel("fake@1", vocab, dim, scales, weights)
    }

    private fun fakeRanker(results: List<Pair<Int, Float>>): SemanticRanker {
        val model = fakeModel(listOf("[UNK]", "q"), arrayOf(floatArrayOf(1f, 0f, 0f, 0f), floatArrayOf(1f, 0f, 0f, 0f)))
        val embedder = StaticEmbedder(model)
        val index = EntryVectorIndex(tempFolder.newFile("unused_${System.nanoTime()}.bin").apply { delete() }, embedder)
        return object : SemanticRanker(embedder, index) {
            override fun rank(query: String, limit: Int): List<Pair<Int, Float>> = results.take(limit)
        }
    }

    private suspend fun buildStore(name: String): DatasetStore {
        val store = DatasetStoreTest.createSampleDb(tempFolder.newFile(name))
        store.withConnection { conn ->
            conn.execSQL("INSERT INTO sections (id, title, description, file, ord) VALUES ('video', 'Movies / TV', '', 'video.md', 1);")
            conn.execSQL("INSERT INTO sections (id, title, description, file, ord) VALUES ('reading', 'Reading', '', 'reading.md', 2);")

            // num 1: keyword + semantic match
            conn.execSQL(
                "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                    "VALUES (1, 'e_kw', 'video', NULL, 1, 'Anime Hub', 'https://animehub.example', NULL, 'Watch shows', '', 'Video', 2, 0, 0, '[]', '[]', 1000, 1000, 1000);"
            )
            // num 2: semantic-only match in reading, starred, github.com
            conn.execSQL(
                "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                    "VALUES (2, 'e_sem_reading', 'reading', NULL, 1, 'MangaDex', 'https://github.com/mangadex', NULL, 'Japanese comics', '', 'Reading', 1, 0, 0, '[]', '[]', 1000, 1000, 1000);"
            )
            // num 3: semantic-only match in video, unstarred, exclude candidate
            conn.execSQL(
                "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                    "VALUES (3, 'e_sem_video', 'video', NULL, 2, 'Crunchy Alt', 'https://crunchy.example', NULL, 'Ads supported stream', '', 'Video', 0, 0, 0, '[]', '[]', 1000, 1000, NULL);"
            )
            // num 4: b64 entry
            conn.execSQL(
                "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                    "VALUES (4, 'e_b64', 'video', NULL, 3, 'Hidden Stream', 'https://hidden.example', 'https://rentry.co/FMHYB64#x', 'Secret', '', 'Video', 0, 0, 1, '[]', '[]', 1000, 1000, NULL);"
            )
        }
        return store
    }

    private fun SearchResults.hits() = groups.flatMap { it.hits }

    @Test
    fun semanticOnlyHitIsMarkedRelatedAndPlainText() = runTest {
        val store = buildStore("smart_related.db")
        val ranker = fakeRanker(listOf(2 to 0.90f, 1 to 0.85f))
        val engine = SearchEngine(store, smart = {
            kotlinx.coroutines.yield()
            ranker
        })

        val results = engine.search("anime", mode = MatchMode.SMART)
        val hits = results.hits()
        assertEquals(listOf("e_kw", "e_sem_reading"), hits.map { it.entry.id })

        val kwHit = hits.first { it.entry.id == "e_kw" }
        assertFalse(kwHit.related)
        assertTrue(kwHit.nameHl.contains('\u0002'))

        val semHit = hits.first { it.entry.id == "e_sem_reading" }
        assertTrue(semHit.related)
        assertEquals("MangaDex", semHit.nameHl)
        assertEquals("Japanese comics", semHit.descriptionHl)
        assertFalse(semHit.nameHl.contains('\u0002'))
        assertFalse(semHit.descriptionHl.contains('\u0002'))
    }

    @Test
    fun filtersApplyToSemanticCandidates() = runTest {
        val store = buildStore("smart_filters.db")
        val ranker = fakeRanker(listOf(2 to 0.95f, 3 to 0.92f, 4 to 0.90f))
        val engine = SearchEngine(store, smart = { ranker })

        // in:reading
        val inReading = engine.search("anime in:reading", mode = MatchMode.SMART).hits().map { it.entry.id }
        assertEquals(listOf("e_sem_reading"), inReading)

        // is:starred (drops num 3 and 4)
        val starred = engine.search("anime is:starred", mode = MatchMode.SMART).hits().map { it.entry.id }
        assertEquals(listOf("e_kw", "e_sem_reading"), starred)

        // is:top (only num 1)
        val top = engine.search("anime is:top", mode = MatchMode.SMART).hits().map { it.entry.id }
        assertEquals(listOf("e_kw"), top)

        // is:b64 (only num 4)
        val b64 = engine.search("anime is:b64", mode = MatchMode.SMART).hits().map { it.entry.id }
        assertEquals(listOf("e_b64"), b64)

        // site:github.com (only num 2)
        val site = engine.search("anime site:github.com", mode = MatchMode.SMART).hits().map { it.entry.id }
        assertEquals(listOf("e_sem_reading"), site)

        // -ads (drops num 3)
        val excluded = engine.search("anime -ads", mode = MatchMode.SMART).hits().map { it.entry.id }
        assertFalse("e_sem_video" in excluded)
        assertTrue("e_sem_reading" in excluded)
    }

    @Test
    fun nullRankerMatchesFuzzyIdentically() = runTest {
        val store = buildStore("smart_null.db")
        val smartNull = SearchEngine(store, smart = { null })
        val fuzzyOnly = SearchEngine(store)

        val smartHits = smartNull.search("anime", mode = MatchMode.SMART).hits()
        val fuzzyHits = fuzzyOnly.search("anime", mode = MatchMode.FUZZY).hits()
        assertEquals(fuzzyHits, smartHits)
    }

    @Test
    fun rankerAppliesFloorAndMarginCutoffs() = runTest {
        val model = fakeModel(
            vocab = listOf("[UNK]", "query", "best", "near", "far", "low"),
            vectors = arrayOf(
                floatArrayOf(0f, 0f, 0f, 0f),
                floatArrayOf(1f, 0f, 0f, 0f), // query = (1, 0, 0, 0)
                floatArrayOf(0.90f, 0.4358899f, 0f, 0f), // cos ~ 0.90
                floatArrayOf(0.80f, 0.6f, 0f, 0f),       // cos ~ 0.80 (>= 0.90 - 0.15 = 0.75)
                floatArrayOf(0.60f, 0.8f, 0f, 0f),       // cos ~ 0.60 (>= FLOOR 0.50, but < 0.75 margin)
                floatArrayOf(0.40f, 0.9165151f, 0f, 0f), // cos ~ 0.40 (< FLOOR 0.50)
            ),
        )
        val store = DatasetStoreTest.createSampleDb(tempFolder.newFile("ranker_cutoff.db"))
        store.withConnection { conn ->
            conn.execSQL("INSERT INTO sections (id, title, description, file, ord) VALUES ('s', 'S', '', 's.md', 1);")
            listOf(1 to "best", 2 to "near", 3 to "far", 4 to "low").forEach { (num, word) ->
                conn.execSQL(
                    "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                        "VALUES ($num, 'e$num', 's', NULL, $num, '$word', 'https://$num.example', NULL, '', '', 'S', 0, 0, 0, '[]', '[]', 1000, 1000, NULL);"
                )
            }
        }
        val embedder = StaticEmbedder(model)
        val index = EntryVectorIndex(tempFolder.newFile("ranker_vecs.bin").apply { delete() }, embedder)
        index.update(store)
        val ranker = SemanticRanker(embedder, index)

        val ranked = ranker.rank("query")
        assertEquals(listOf(1, 2), ranked.map { it.first })
        assertTrue(ranked[0].second > 0.85f)
        assertTrue(ranked[1].second >= SemanticRanker.FLOOR)
    }
}
