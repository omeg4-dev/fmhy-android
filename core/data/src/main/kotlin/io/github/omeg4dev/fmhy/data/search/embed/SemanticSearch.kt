package io.github.omeg4dev.fmhy.data.search.embed

import io.github.omeg4dev.fmhy.data.DatasetStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Meaning-based ranking over `entry_vectors`. Vectors ship in the snapshot; [refresh] embeds only the
 * entries a sync added or changed. Ranking is a brute-force dot product over all vectors held in memory.
 */
class SemanticSearch(
    private val store: DatasetStore,
    embedderFactory: () -> TextEmbedder,
    private val log: (String) -> Unit = {},
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val embedder by lazy(embedderFactory)
    private val refreshLock = Mutex()
    private val loadLock = Mutex()

    @Volatile private var generation = 0L
    private var loadedKey: Pair<Long, Long>? = null
    private var nums = IntArray(0)
    private var scales = FloatArray(0)

    @Volatile private var refreshedVersion = Long.MIN_VALUE
    private var vecs = ByteArray(0)

    /** Embeds entries without an up-to-date vector and drops orphaned ones; returns how many were embedded. */
    suspend fun refresh(): Int = refreshLock.withLock {
        refreshedVersion = store.version()
        val pruned = store.withTransaction { EntryVectors.prune(it) }
        val rows = store.withConnection { EntryVectors.pending(it) }
        if (rows.isNotEmpty()) {
            val start = System.nanoTime()
            val vectors = withContext(dispatcher) { EntryVectors.embed(rows, embedder) }
            store.withTransaction { EntryVectors.write(it, rows, vectors) }
            log("embedded ${rows.size} entries in ${(System.nanoTime() - start) / 1_000_000} ms")
        }
        if (rows.isNotEmpty() || pruned > 0) generation++
        rows.size
    }

    /** Entry nums by cosine similarity to [query], best first, at most [limit], none below [floor]. */
    suspend fun rank(query: String, limit: Int = 200, floor: Float = FLOOR): List<Pair<Int, Float>> {
        // An older-schema dataset (bundled snapshot missing or failed to install) has no entry_vectors.
        if (!store.isSchemaCurrent()) return emptyList()
        // A sync bumps the dataset version; catch up on the entries it touched before ranking.
        if (store.version() != refreshedVersion) refresh()
        val (n, s, v) = loaded()
        if (n.isEmpty()) return emptyList()
        return withContext(dispatcher) {
            val start = System.nanoTime()
            val q = embedder.embedQuery(query)
            val embedded = System.nanoTime()
            val dim = q.size
            val scored = ArrayList<Pair<Int, Float>>()
            for (i in n.indices) {
                var dot = 0f
                val off = i * dim
                for (j in 0 until dim) dot += q[j] * v[off + j]
                val score = dot * s[i]
                if (score >= floor) scored.add(n[i] to score)
            }
            scored.sortByDescending { it.second }
            val cutoff = (scored.firstOrNull()?.second ?: 0f) - MARGIN
            scored.asSequence().takeWhile { it.second >= cutoff }.take(limit).toList().also {
                val end = System.nanoTime()
                log("rank: embed ${(embedded - start) / 1_000_000} ms, scan ${(end - embedded) / 1_000_000} ms, ${it.size} hits")
            }
        }
    }

    /** Loads the model and vectors ahead of the first query, then catches up on synced changes. */
    suspend fun warmUp() {
        if (!store.isSchemaCurrent()) return
        withContext(dispatcher) { embedder }
        refresh()
        loaded()
    }

    private suspend fun loaded(): Triple<IntArray, FloatArray, ByteArray> = loadLock.withLock {
        val key = store.version() to generation
        if (key != loadedKey) {
            store.withConnection { conn ->
                val count = conn.prepare("SELECT count(*) FROM entry_vectors").use { it.step(); it.getLong(0).toInt() }
                val n = IntArray(count)
                val s = FloatArray(count)
                var v = ByteArray(0)
                conn.prepare("SELECT num, scale, vec FROM entry_vectors ORDER BY num").use { stmt ->
                    var i = 0
                    while (stmt.step() && i < count) {
                        val blob = stmt.getBlob(2)
                        if (i == 0) v = ByteArray(count * blob.size)
                        n[i] = stmt.getLong(0).toInt()
                        s[i] = stmt.getDouble(1).toFloat()
                        blob.copyInto(v, i * blob.size)
                        i++
                    }
                }
                nums = n
                scales = s
                vecs = v
            }
            loadedKey = key
        }
        Triple(nums, scales, vecs)
    }

    companion object {
        /** bge-small scores the median entry around 0.5 for any query; below this a match is noise. */
        const val FLOOR = 0.6f

        /** Matches this far below the best one are a different topic, even when above [FLOOR]. */
        const val MARGIN = 0.15f
    }
}
