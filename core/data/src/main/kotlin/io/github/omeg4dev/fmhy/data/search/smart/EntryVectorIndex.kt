package io.github.omeg4dev.fmhy.data.search.smart

import io.github.omeg4dev.fmhy.data.DatasetStore
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * In-memory and file-backed (`vectors.bin`, magic `FMSV`) per-entry int8 vector index.
 *
 * [update] reads all entries from [DatasetStore], re-embeds only rows whose content hash changed or
 * that are newly added, drops deleted entries, and persists the updated index atomically.
 */
class EntryVectorIndex(
    private val file: File,
    private val embedder: StaticEmbedder,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    class Snapshot(
        val datasetVersion: Long,
        val nums: IntArray,
        val hashes: LongArray,
        val scales: FloatArray,
        val vecs: ByteArray,
    )

    private data class RawEntry(
        val num: Int,
        val name: String,
        val description: String,
        val headingPath: String,
    )

    private val mutex = Mutex()

    @Volatile
    private var cached: Snapshot? = null

    val modelId: String get() = embedder.model.modelId
    val dim: Int get() = embedder.model.dim

    /** Loads from [file] if not already in memory, returning an empty snapshot if missing or invalid. */
    fun snapshot(): Snapshot {
        cached?.let { return it }
        val loaded = readFromDisk()
        cached = loaded
        return loaded
    }

    /** Returns true if [file] exists with a matching header and the given [datasetVersion]. */
    fun isDiskUpToDate(datasetVersion: Long): Boolean {
        val snap = snapshot()
        return file.exists() && snap.datasetVersion == datasetVersion && snap.nums.isNotEmpty()
    }

    /**
     * Reconciles the index against [store] and persists changes atomically.
     * Returns the number of entries re-embedded.
     */
    suspend fun update(
        store: DatasetStore,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = mutex.withLock {
        val current = cached ?: withContext(dispatcher) { readFromDisk() }.also { cached = it }
        val datasetVersion = store.version()
        val rows = store.withConnection { conn ->
            val list = ArrayList<RawEntry>(24_000)
            conn.prepare("SELECT num, name, description, heading_path FROM entries ORDER BY num").use { stmt ->
                while (stmt.step()) {
                    list.add(
                        RawEntry(
                            num = stmt.getLong(0).toInt(),
                            name = stmt.getText(1),
                            description = stmt.getText(2),
                            headingPath = stmt.getText(3),
                        )
                    )
                }
            }
            list
        }

        val result = withContext(dispatcher) {
            reconcile(current, datasetVersion, rows, onProgress)
        }
        if (result.dirty) {
            withContext(dispatcher) { writeToDisk(result.snapshot) }
        }
        cached = result.snapshot
        result.embeddedCount
    }

    private class ReconcileResult(
        val snapshot: Snapshot,
        val embeddedCount: Int,
        val dirty: Boolean,
    )

    private suspend fun reconcile(
        current: Snapshot,
        datasetVersion: Long,
        rows: List<RawEntry>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): ReconcileResult {
        val oldIndex = HashMap<Int, Int>(current.nums.size * 2)
        for (i in current.nums.indices) {
            oldIndex[current.nums[i]] = i
        }

        val count = rows.size
        val nums = IntArray(count)
        val hashes = LongArray(count)
        val scales = FloatArray(count)
        val vecs = ByteArray(count * dim)

        val digest = MessageDigest.getInstance("SHA-1")
        val prefixBytes = "$modelId\u0000".toByteArray(Charsets.UTF_8)
        val pendingIndices = ArrayList<Int>()
        val pendingTexts = ArrayList<String>()

        for (i in 0 until count) {
            val row = rows[i]
            val text = StaticEmbedder.entryText(row.name, row.description, row.headingPath)
            val hash = hashWith(digest, prefixBytes, text)
            nums[i] = row.num
            hashes[i] = hash

            val oldPos = oldIndex[row.num]
            if (oldPos != null && current.hashes[oldPos] == hash) {
                scales[i] = current.scales[oldPos]
                System.arraycopy(current.vecs, oldPos * dim, vecs, i * dim, dim)
            } else {
                pendingIndices.add(i)
                pendingTexts.add(text)
            }
        }

        val totalPending = pendingIndices.size
        for (p in 0 until totalPending) {
            currentCoroutineContext().ensureActive()
            val idx = pendingIndices[p]
            val vec = embedder.embed(pendingTexts[p])
            scales[idx] = quantizeInto(vec, vecs, idx * dim)
            onProgress(p + 1, totalPending)
        }

        val droppedOrReordered = count != current.nums.size
        val dirty = totalPending > 0 || droppedOrReordered || current.datasetVersion != datasetVersion || !file.exists()
        val next = Snapshot(
            datasetVersion = datasetVersion,
            nums = nums,
            hashes = hashes,
            scales = scales,
            vecs = vecs,
        )
        return ReconcileResult(next, totalPending, dirty)
    }

    private fun readFromDisk(): Snapshot {
        if (!file.exists()) return emptySnapshot()
        return try {
            DataInputStream(BufferedInputStream(file.inputStream(), 64 * 1024)).use { data ->
                val fixed = readExact(data, 10)
                for (i in MAGIC.indices) {
                    if (fixed[i] != MAGIC[i]) return emptySnapshot()
                }
                val hBuf = ByteBuffer.wrap(fixed, 4, 6).order(ByteOrder.LITTLE_ENDIAN)
                val version = hBuf.int
                if (version != VERSION) return emptySnapshot()
                val idLen = hBuf.short.toInt() and 0xFFFF
                if (idLen <= 0 || idLen > 1024) return emptySnapshot()
                val fileModelId = readExact(data, idLen).toString(Charsets.UTF_8)
                if (fileModelId != modelId) return emptySnapshot()

                val metaBytes = readExact(data, 16)
                val mBuf = ByteBuffer.wrap(metaBytes).order(ByteOrder.LITTLE_ENDIAN)
                val fileDim = mBuf.int
                val datasetVersion = mBuf.long
                val count = mBuf.int
                if (fileDim != dim || count < 0 || count.toLong() * dim > Int.MAX_VALUE) {
                    return emptySnapshot()
                }
                if (count == 0) {
                    return Snapshot(datasetVersion, IntArray(0), LongArray(0), FloatArray(0), ByteArray(0))
                }

                val numsBytes = readExact(data, count * 4)
                val numBuf = ByteBuffer.wrap(numsBytes).order(ByteOrder.LITTLE_ENDIAN)
                val nums = IntArray(count) { numBuf.int }

                val hashBytes = readExact(data, count * 8)
                val hashBuf = ByteBuffer.wrap(hashBytes).order(ByteOrder.LITTLE_ENDIAN)
                val hashes = LongArray(count) { hashBuf.long }

                val scaleBytes = readExact(data, count * 4)
                val scaleBuf = ByteBuffer.wrap(scaleBytes).order(ByteOrder.LITTLE_ENDIAN)
                val scales = FloatArray(count) { scaleBuf.float }

                val vecs = readExact(data, count * dim)
                Snapshot(datasetVersion, nums, hashes, scales, vecs)
            }
        } catch (_: IOException) {
            emptySnapshot()
        }
    }

    private fun writeToDisk(snapshot: Snapshot) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${file.name}.tmp")
        tmp.delete()
        try {
            val midBytes = modelId.toByteArray(Charsets.UTF_8)
            val count = snapshot.nums.size
            val headerBuf = ByteBuffer.allocate(10 + midBytes.size + 16).order(ByteOrder.LITTLE_ENDIAN)
            headerBuf.put(MAGIC)
            headerBuf.putInt(VERSION)
            headerBuf.putShort(midBytes.size.toShort())
            headerBuf.put(midBytes)
            headerBuf.putInt(dim)
            headerBuf.putLong(snapshot.datasetVersion)
            headerBuf.putInt(count)

            BufferedOutputStream(tmp.outputStream(), 64 * 1024).use { out ->
                out.write(headerBuf.array())
                if (count > 0) {
                    val numsBuf = ByteBuffer.allocate(count * 4).order(ByteOrder.LITTLE_ENDIAN)
                    for (n in snapshot.nums) numsBuf.putInt(n)
                    out.write(numsBuf.array())

                    val hashBuf = ByteBuffer.allocate(count * 8).order(ByteOrder.LITTLE_ENDIAN)
                    for (h in snapshot.hashes) hashBuf.putLong(h)
                    out.write(hashBuf.array())

                    val scaleBuf = ByteBuffer.allocate(count * 4).order(ByteOrder.LITTLE_ENDIAN)
                    for (s in snapshot.scales) scaleBuf.putFloat(s)
                    out.write(scaleBuf.array())

                    out.write(snapshot.vecs)
                }
                out.flush()
            }

            try {
                Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (tmp.exists()) {
                tmp.delete()
            }
        }
    }

    private fun emptySnapshot() = Snapshot(Long.MIN_VALUE, IntArray(0), LongArray(0), FloatArray(0), ByteArray(0))

    companion object {
        private val MAGIC = byteArrayOf('F'.code.toByte(), 'M'.code.toByte(), 'S'.code.toByte(), 'V'.code.toByte())
        private const val VERSION = 1

        fun hash(modelId: String, text: String): Long {
            val digest = MessageDigest.getInstance("SHA-1")
            return hashWith(digest, "$modelId\u0000".toByteArray(Charsets.UTF_8), text)
        }

        private fun hashWith(digest: MessageDigest, prefixBytes: ByteArray, text: String): Long {
            digest.reset()
            digest.update(prefixBytes)
            digest.update(text.toByteArray(Charsets.UTF_8))
            val out = digest.digest()
            return ByteBuffer.wrap(out, 0, 8).long
        }

        /** Symmetric per-vector int8 quantisation: `value ~= byte * scale`. */
        fun quantize(v: FloatArray): Pair<ByteArray, Float> {
            val dst = ByteArray(v.size)
            val scale = quantizeInto(v, dst, 0)
            return dst to scale
        }

        private fun quantizeInto(v: FloatArray, dst: ByteArray, offset: Int): Float {
            var max = 0f
            for (x in v) max = maxOf(max, abs(x))
            val scale = if (max > 0f) max / 127f else 1f
            val invScale = 1f / scale
            for (j in v.indices) {
                dst[offset + j] = (v[j] * invScale).roundToInt().coerceIn(-127, 127).toByte()
            }
            return scale
        }

        private fun readExact(data: DataInputStream, len: Int): ByteArray {
            val bytes = ByteArray(len)
            try {
                data.readFully(bytes)
            } catch (e: EOFException) {
                throw IOException("Truncated entry vector index", e)
            }
            return bytes
        }
    }
}
