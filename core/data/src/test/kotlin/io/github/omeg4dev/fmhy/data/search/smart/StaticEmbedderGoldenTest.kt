package io.github.omeg4dev.fmhy.data.search.smart

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticEmbedderGoldenTest {

    @Serializable
    private data class GoldenFile(
        val model_id: String,
        val dim: Int,
        val cases: List<GoldenCase>,
    )

    @Serializable
    private data class GoldenCase(
        val text: String,
        val tokens: List<String>,
        val mini_ids: List<Int>,
        val vector: List<Float>,
    )

    @Test
    fun matchesGoldenTokensIdsAndVectors() {
        val model = checkNotNull(javaClass.getResourceAsStream("/smartsearch/mini.bin")).use {
            StaticModelFile.read(it)
        }
        val goldenJson = checkNotNull(javaClass.getResourceAsStream("/smartsearch/mini-golden.json"))
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val golden = Json { ignoreUnknownKeys = true }.decodeFromString<GoldenFile>(goldenJson)

        assertEquals(golden.model_id, model.modelId)
        assertEquals(golden.dim, model.dim)

        val embedder = StaticEmbedder(model)
        assertEquals(4, golden.cases.size)

        for (case in golden.cases) {
            val ids = embedder.tokenizeIds(case.text)
            assertEquals("mini_ids mismatch for '${case.text}'", case.mini_ids, ids.toList())

            val tokenStrings = ids.map { model.vocab[it] }
            assertEquals("tokens mismatch for '${case.text}'", case.tokens, tokenStrings)

            val actualVec = embedder.embed(case.text)
            assertEquals(golden.dim, actualVec.size)
            for (i in actualVec.indices) {
                assertEquals(
                    "vector[$i] mismatch for '${case.text}'",
                    case.vector[i],
                    actualVec[i],
                    1e-5f,
                )
            }
        }

        val emptyVec = embedder.embed("   ")
        assertTrue(emptyVec.all { it == 0f })
    }
}
