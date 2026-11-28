package io.github.omeg4dev.fmhy.data.search.embed

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt

/** Reads and writes `entry_vectors`: one int8 sentence vector per entry, keyed by a hash of the embedded text. */
object EntryVectors {
    /** Part of every text hash, so changing the model re-embeds everything. */
    const val MODEL_ID = "bge-small-en-v1.5-int8"

    class Pending(val num: Int, val text: String, val hash: Long)

    /** "name. description. heading, subheading", the same text FMHYX embeds. */
    fun text(name: String, description: String, headingPath: String): String {
        val crumbs = headingPath.split('›').drop(1).map { it.trim() }.filter { it.isNotEmpty() }
        return "$name. $description. ${crumbs.joinToString(", ")}"
    }

    fun hash(text: String): Long {
        val digest = MessageDigest.getInstance("SHA-1").digest("$MODEL_ID\u0000$text".toByteArray())
        return ByteBuffer.wrap(digest, 0, 8).long
    }

    /** Entries whose vector is missing or was computed from different text. */
    fun pending(conn: SQLiteConnection): List<Pending> {
        val out = ArrayList<Pending>()
        conn.prepare(
            "SELECT e.num, e.name, e.description, e.heading_path, v.text_hash FROM entries e LEFT JOIN entry_vectors v ON v.num = e.num",
        ).use { stmt ->
            while (stmt.step()) {
                val text = text(stmt.getText(1), stmt.getText(2), stmt.getText(3))
                val hash = hash(text)
                if (stmt.isNull(4) || stmt.getLong(4) != hash) out.add(Pending(stmt.getLong(0).toInt(), text, hash))
            }
        }
        return out
    }

    /** Drops vectors of entries that no longer exist; returns how many. */
    fun prune(conn: SQLiteConnection): Int {
        conn.execSQL("DELETE FROM entry_vectors WHERE num NOT IN (SELECT num FROM entries)")
        return conn.prepare("SELECT changes()").use { it.step(); it.getLong(0).toInt() }
    }

    /**
     * One text per inference call: the int8 model quantizes activations per tensor, so padding rows in a
     * batch would shift the result. Single calls keep snapshot, sync and query vectors identical.
     */
    fun embed(rows: List<Pending>, embedder: TextEmbedder, onProgress: (done: Int) -> Unit = {}): List<FloatArray> =
        rows.mapIndexed { i, row -> embedder.embed(listOf(row.text)).single().also { onProgress(i + 1) } }

    fun write(conn: SQLiteConnection, rows: List<Pending>, vectors: List<FloatArray>) {
        conn.prepare("INSERT OR REPLACE INTO entry_vectors (num, text_hash, scale, vec) VALUES (?, ?, ?, ?)").use { stmt ->
            rows.forEachIndexed { i, row ->
                val (bytes, scale) = quantize(vectors[i])
                stmt.bindLong(1, row.num.toLong())
                stmt.bindLong(2, row.hash)
                stmt.bindDouble(3, scale.toDouble())
                stmt.bindBlob(4, bytes)
                stmt.step()
                stmt.reset()
            }
        }
    }

    /** Embeds every pending entry in one go; used by the snapshot builder. */
    fun indexAll(conn: SQLiteConnection, embedder: TextEmbedder, log: (String) -> Unit = {}): Int {
        prune(conn)
        val rows = pending(conn)
        val vectors = embed(rows, embedder) { done -> if (done % 2000 == 0) log("embedded $done / ${rows.size}") }
        write(conn, rows, vectors)
        return rows.size
    }

    /** Symmetric per-vector int8: value ≈ byte * scale. */
    fun quantize(v: FloatArray): Pair<ByteArray, Float> {
        var max = 0f
        for (x in v) max = maxOf(max, abs(x))
        val scale = if (max > 0f) max / 127f else 1f
        return ByteArray(v.size) { (v[it] / scale).roundToInt().coerceIn(-127, 127).toByte() } to scale
    }
}
