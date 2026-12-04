package io.github.omeg4dev.fmhy.data.search.smart

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Int8-quantised static embedding model loaded from an `FMSS` v1 file. */
class StaticModel(
    val modelId: String,
    val vocab: List<String>,
    val dim: Int,
    val scales: FloatArray,
    val weights: ByteArray,
) {
    init {
        require(dim > 0) { "dim must be positive: $dim" }
        require(scales.size == vocab.size) { "scales size ${scales.size} != vocab size ${vocab.size}" }
        require(weights.size == vocab.size * dim) { "weights size ${weights.size} != ${vocab.size * dim}" }
    }
}

/**
 * Reads `FMSS` v1 static embedding model files produced by `tools/smart-search-asset.py`.
 *
 * Little-endian layout:
 * - `"FMSS"` (4 bytes)
 * - `u32 version = 1 | u32 vocabCount | u32 dim | u16 modelIdLen | modelId UTF-8`
 * - `vocabCount` x `(u16 len | token UTF-8)`
 * - `vocabCount` x `f32` row scales
 * - `vocabCount * dim` `int8` rows (`row value = int8 * scale`)
 */
object StaticModelFile {
    private val MAGIC = byteArrayOf('F'.code.toByte(), 'M'.code.toByte(), 'S'.code.toByte(), 'S'.code.toByte())
    private const val VERSION = 1
    private const val MAX_VOCAB = 1_000_000
    private const val MAX_DIM = 4_096

    @Throws(IOException::class)
    fun read(file: File): StaticModel =
        BufferedInputStream(file.inputStream(), 64 * 1024).use { read(it) }

    @Throws(IOException::class)
    fun read(input: InputStream): StaticModel {
        val data = DataInputStream(input)
        val header = readExact(data, 18)
        for (i in MAGIC.indices) {
            if (header[i] != MAGIC[i]) {
                throw IOException("Invalid smart search model magic")
            }
        }
        val buf = ByteBuffer.wrap(header, 4, 14).order(ByteOrder.LITTLE_ENDIAN)
        val version = buf.int
        if (version != VERSION) {
            throw IOException("Unsupported smart search model version: $version")
        }
        val vocabCount = buf.int
        val dim = buf.int
        val modelIdLen = buf.short.toInt() and 0xFFFF
        if (vocabCount <= 0 || vocabCount > MAX_VOCAB) {
            throw IOException("Invalid vocab count: $vocabCount")
        }
        if (dim <= 0 || dim > MAX_DIM) {
            throw IOException("Invalid embedding dimension: $dim")
        }
        val totalWeightsLong = vocabCount.toLong() * dim.toLong()
        if (totalWeightsLong > Int.MAX_VALUE) {
            throw IOException("Model matrix too large: $vocabCount x $dim")
        }
        if (modelIdLen <= 0) {
            throw IOException("Empty model id")
        }
        val modelId = readExact(data, modelIdLen).toString(Charsets.UTF_8)

        val vocab = ArrayList<String>(vocabCount)
        val lenBuf = ByteArray(2)
        repeat(vocabCount) {
            readExactInto(data, lenBuf)
            val len = (lenBuf[0].toInt() and 0xFF) or ((lenBuf[1].toInt() and 0xFF) shl 8)
            val tokBytes = readExact(data, len)
            vocab.add(tokBytes.toString(Charsets.UTF_8))
        }

        val scaleBytes = readExact(data, vocabCount * 4)
        val scaleBuf = ByteBuffer.wrap(scaleBytes).order(ByteOrder.LITTLE_ENDIAN)
        val scales = FloatArray(vocabCount) { scaleBuf.float }

        val weights = readExact(data, totalWeightsLong.toInt())
        return StaticModel(
            modelId = modelId,
            vocab = vocab,
            dim = dim,
            scales = scales,
            weights = weights,
        )
    }

    private fun readExact(data: DataInputStream, len: Int): ByteArray {
        val bytes = ByteArray(len)
        readExactInto(data, bytes)
        return bytes
    }

    private fun readExactInto(data: DataInputStream, dst: ByteArray) {
        try {
            data.readFully(dst)
        } catch (e: EOFException) {
            throw IOException("Truncated smart search model file", e)
        }
    }
}
