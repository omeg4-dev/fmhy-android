package io.github.omeg4dev.fmhy.data.search.embed

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.LongBuffer
import kotlin.math.sqrt

/**
 * bge-small-en-v1.5 (int8 ONNX) through ONNX Runtime: CLS pooling of `last_hidden_state`, then L2 norm.
 * The same class runs on the JVM (snapshot builder, tests) and on Android; only the ORT artifact differs.
 */
class OnnxEmbedder(model: ByteArray, vocabLines: List<String>, threads: Int = 2) : TextEmbedder {
    override val dim = 384

    private val tokenizer = WordPieceTokenizer(vocabLines)
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession = OrtSession.SessionOptions().use { opts ->
        opts.setIntraOpNumThreads(threads)
        opts.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        env.createSession(model, opts)
    }

    override fun embed(texts: List<String>): List<FloatArray> {
        if (texts.isEmpty()) return emptyList()
        val encoded = texts.map(tokenizer::encode)
        val width = encoded.maxOf { it.size }
        val ids = LongArray(texts.size * width)
        val mask = LongArray(texts.size * width)
        encoded.forEachIndexed { row, tokens ->
            for (j in tokens.indices) {
                ids[row * width + j] = tokens[j].toLong()
                mask[row * width + j] = 1L
            }
        }
        val shape = longArrayOf(texts.size.toLong(), width.toLong())
        val types = LongArray(ids.size)
        return OnnxTensor.createTensor(env, LongBuffer.wrap(ids), shape).use { idsT ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(mask), shape).use { maskT ->
                OnnxTensor.createTensor(env, LongBuffer.wrap(types), shape).use { typesT ->
                    session.run(mapOf("input_ids" to idsT, "attention_mask" to maskT, "token_type_ids" to typesT)).use { out ->
                        val hidden = (out[0] as OnnxTensor).floatBuffer
                        List(texts.size) { row ->
                            val v = FloatArray(dim)
                            hidden.position(row * width * dim)
                            hidden.get(v)
                            normalize(v)
                        }
                    }
                }
            }
        }
    }

    override fun close() = session.close()

    private fun normalize(v: FloatArray): FloatArray {
        var sum = 0.0
        for (x in v) sum += x * x
        val inv = if (sum > 0) (1.0 / sqrt(sum)).toFloat() else 0f
        for (i in v.indices) v[i] *= inv
        return v
    }
}
