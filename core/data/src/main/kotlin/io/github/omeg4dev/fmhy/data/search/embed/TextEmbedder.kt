package io.github.omeg4dev.fmhy.data.search.embed

/** Turns text into L2-normalised sentence vectors of [dim] floats. */
interface TextEmbedder : AutoCloseable {
    val dim: Int

    fun embed(texts: List<String>): List<FloatArray>

    /** bge models score short queries against passages best with this instruction prefix. */
    fun embedQuery(query: String): FloatArray = embed(listOf(QUERY_PREFIX + query)).single()

    companion object {
        const val QUERY_PREFIX = "Represent this sentence for searching relevant passages: "
    }
}
