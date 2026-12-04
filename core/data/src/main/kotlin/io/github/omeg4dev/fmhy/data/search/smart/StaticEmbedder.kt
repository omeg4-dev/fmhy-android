package io.github.omeg4dev.fmhy.data.search.smart

import kotlin.math.sqrt

/**
 * Computes L2-normalised sentence embeddings from a [StaticModel] by mean-pooling dequantised token
 * rows (`int8 * scale`). Empty inputs produce a zero vector.
 */
class StaticEmbedder(val model: StaticModel) {
    private val tokenizer = WordPieceTokenizer(model.vocab)

    fun tokenizeIds(text: String): IntArray = tokenizer.encode(text)

    fun embed(text: String): FloatArray {
        val ids = tokenizer.encode(text)
        val dim = model.dim
        val out = FloatArray(dim)
        if (ids.isEmpty()) return out
        val scales = model.scales
        val weights = model.weights
        for (id in ids) {
            val scale = scales[id]
            val off = id * dim
            for (j in 0 until dim) {
                out[j] += weights[off + j] * scale
            }
        }
        val invCount = 1f / ids.size
        var normSq = 0f
        for (j in 0 until dim) {
            val v = out[j] * invCount
            out[j] = v
            normSq += v * v
        }
        val norm = sqrt(normSq)
        if (norm > 0f) {
            val invNorm = 1f / norm
            for (j in 0 until dim) {
                out[j] *= invNorm
            }
        }
        return out
    }

    companion object {
        /** Formats an entry the same way FMHYX / PR #3 embeds it: `"name. description. heading, subheading"`. */
        fun entryText(name: String, description: String, headingPath: String): String {
            val crumbs = headingPath.split('›').drop(1).map { it.trim() }.filter { it.isNotEmpty() }
            return "$name. $description. ${crumbs.joinToString(", ")}"
        }
    }
}
