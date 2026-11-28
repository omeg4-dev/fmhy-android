package io.github.omeg4dev.fmhy.data.search.embed

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Parity with the HuggingFace reference (`tokenizers` + onnxruntime in Python, CLS pooling, L2 norm),
 * recorded in resources/embed/golden.json. Needs `./gradlew :core:data:fetchEmbedModel`.
 */
class OnnxEmbedderTest {

    @Serializable
    private class Golden(val text: String, val ids: List<Int>, val vec: List<Float>)

    private val dir = File(System.getProperty("user.dir")).let { if (File(it, ".cache").exists()) it else it.parentFile.parentFile }
        .resolve(".cache/embed-assets/embed")
    private val golden: List<Golden> = Json.decodeFromString(checkNotNull(javaClass.getResource("/embed/golden.json")).readText())

    private fun vocab(): List<String> {
        val f = File(dir, "vocab.txt")
        assumeTrue("run :core:data:fetchEmbedModel first", f.exists())
        return f.readLines()
    }

    @Test
    fun tokenizerMatchesHuggingFace() {
        val tokenizer = WordPieceTokenizer(vocab())
        for (g in golden) assertArrayEquals(g.text, g.ids.toIntArray(), tokenizer.encode(g.text))
    }

    @Test
    fun embeddingsMatchReference() {
        val vocab = vocab()
        val model = File(dir, "model.onnx")
        assumeTrue(model.exists())
        OnnxEmbedder(model.readBytes(), vocab).use { embedder ->
            val vectors = golden.map { embedder.embed(listOf(it.text)).single() }
            golden.forEachIndexed { i, g ->
                val cos = g.vec.indices.sumOf { (g.vec[it] * vectors[i][it]).toDouble() }
                assertTrue("${g.text}: cosine $cos", cos > 0.995)
            }
        }
    }
}
