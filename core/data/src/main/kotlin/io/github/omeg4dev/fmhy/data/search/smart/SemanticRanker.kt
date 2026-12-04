package io.github.omeg4dev.fmhy.data.search.smart

/**
 * Meaning-based ranker over [EntryVectorIndex] using brute-force int8 dot products.
 *
 * Keeps candidates with `score >= FLOOR` (0.50) and `score >= best - MARGIN` (0.15), best first.
 */
open class SemanticRanker(
    private val embedder: StaticEmbedder,
    private val index: EntryVectorIndex,
) {
    open fun rank(query: String, limit: Int = 200): List<Pair<Int, Float>> {
        if (limit <= 0) return emptyList()
        val snap = index.snapshot()
        val n = snap.nums
        if (n.isEmpty()) return emptyList()
        val q = embedder.embed(query)
        var nonZero = false
        for (x in q) {
            if (x != 0f) {
                nonZero = true
                break
            }
        }
        if (!nonZero) return emptyList()

        val dim = q.size
        val s = snap.scales
        val v = snap.vecs
        val scored = ArrayList<Pair<Int, Float>>()
        for (i in n.indices) {
            var dot = 0f
            val off = i * dim
            for (j in 0 until dim) {
                dot += q[j] * v[off + j]
            }
            val score = dot * s[i]
            if (score >= FLOOR) {
                scored.add(n[i] to score)
            }
        }
        if (scored.isEmpty()) return emptyList()
        scored.sortByDescending { it.second }
        val cutoff = scored[0].second - MARGIN
        return scored.asSequence().takeWhile { it.second >= cutoff }.take(limit).toList()
    }

    companion object {
        const val FLOOR = 0.50f
        const val MARGIN = 0.15f
    }
}
