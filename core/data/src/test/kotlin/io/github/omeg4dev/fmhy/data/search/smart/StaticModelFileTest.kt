package io.github.omeg4dev.fmhy.data.search.smart

import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StaticModelFileTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun readsValidMiniFixture() {
        val stream = checkNotNull(javaClass.getResourceAsStream("/smartsearch/mini.bin"))
        val model = stream.use { StaticModelFile.read(it) }
        assertEquals("potion-base-8M@bf8b0566-int8", model.modelId)
        assertEquals(256, model.dim)
        assertTrue(model.vocab.isNotEmpty())
        assertEquals(model.vocab.size, model.scales.size)
        assertEquals(model.vocab.size * model.dim, model.weights.size)
    }

    @Test(expected = IOException::class)
    fun rejectsBadMagic() {
        val bytes = validModelBytes()
        bytes[0] = 'X'.code.toByte()
        val file = tempFolder.newFile("bad_magic.bin").apply { writeBytes(bytes) }
        StaticModelFile.read(file)
    }

    @Test(expected = IOException::class)
    fun rejectsUnsupportedVersion() {
        val bytes = validModelBytes()
        ByteBuffer.wrap(bytes, 4, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(2)
        val file = tempFolder.newFile("bad_version.bin").apply { writeBytes(bytes) }
        StaticModelFile.read(file)
    }

    @Test
    fun rejectsTruncatedFilesAtAnyOffset() {
        val full = validModelBytes()
        for (cut in listOf(0, 3, 10, 18, full.size - 1)) {
            val truncated = full.copyOf(cut)
            var threw = false
            try {
                StaticModelFile.read(ByteArrayInputStream(truncated))
            } catch (_: IOException) {
                threw = true
            }
            assertTrue("Expected IOException for truncated length $cut", threw)
        }
    }

    private fun validModelBytes(): ByteArray {
        val modelId = "test-model".toByteArray(Charsets.UTF_8)
        val tok = "[UNK]".toByteArray(Charsets.UTF_8)
        val dim = 4
        val buf = ByteBuffer.allocate(4 + 12 + 2 + modelId.size + 2 + tok.size + 4 + dim)
            .order(ByteOrder.LITTLE_ENDIAN)
        buf.put("FMSS".toByteArray(Charsets.US_ASCII))
        buf.putInt(1)
        buf.putInt(1)
        buf.putInt(dim)
        buf.putShort(modelId.size.toShort())
        buf.put(modelId)
        buf.putShort(tok.size.toShort())
        buf.put(tok)
        buf.putFloat(0.1f)
        repeat(dim) { buf.put(1) }
        return buf.array()
    }
}
