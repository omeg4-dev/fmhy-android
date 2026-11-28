package io.github.omeg4dev.fmhy.data.snapshot

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.omeg4dev.fmhy.data.DATASET_SCHEMA
import io.github.omeg4dev.fmhy.data.DatasetStore
import io.github.omeg4dev.fmhy.data.parse.Base64Map
import io.github.omeg4dev.fmhy.data.parse.CriticalNoteRow
import io.github.omeg4dev.fmhy.data.parse.CriticalNotes
import io.github.omeg4dev.fmhy.data.parse.FmhyParser
import io.github.omeg4dev.fmhy.data.parse.Sections
import io.github.omeg4dev.fmhy.data.parse.SiteLists
import io.github.omeg4dev.fmhy.data.parse.UnsafeList
import io.github.omeg4dev.fmhy.data.search.embed.EntryVectors
import io.github.omeg4dev.fmhy.data.search.embed.OnnxEmbedder
import io.github.omeg4dev.fmhy.data.search.embed.TextEmbedder
import io.github.omeg4dev.fmhy.data.sync.FileState
import io.github.omeg4dev.fmhy.data.sync.SyncState
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SnapshotBuilder {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    @JvmStatic
    fun main(args: Array<String>) {
        var docsDir: File? = null
        var rentryFile: File? = null
        var unsafeFile: File? = null
        var reasonsFile: File? = null
        var sitelistFile: File? = null
        var sitelistPlusFile: File? = null
        var fmhySitesFile: File? = null
        var outDir: File? = null
        var historyFile: File? = null
        var embedModel: File? = null
        var embedVocab: File? = null

        var i = 0
        while (i < args.size) {
            when (args[i]) {
                "--docs" -> docsDir = File(args[++i])
                "--rentry" -> rentryFile = File(args[++i])
                "--unsafe" -> unsafeFile = File(args[++i])
                "--reasons" -> reasonsFile = File(args[++i])
                "--sitelist" -> sitelistFile = File(args[++i])
                "--sitelist-plus" -> sitelistPlusFile = File(args[++i])
                "--fmhy-sites" -> fmhySitesFile = File(args[++i])
                "--out" -> outDir = File(args[++i])
                "--history" -> historyFile = File(args[++i])
                "--embed-model" -> embedModel = File(args[++i])
                "--embed-vocab" -> embedVocab = File(args[++i])
                else -> error("Unknown argument: ${args[i]}")
            }
            i++
        }

        checkNotNull(docsDir) { "Missing --docs argument" }
        checkNotNull(rentryFile) { "Missing --rentry argument" }
        checkNotNull(unsafeFile) { "Missing --unsafe argument" }
        checkNotNull(reasonsFile) { "Missing --reasons argument" }
        checkNotNull(outDir) { "Missing --out argument" }
        check((embedModel == null) == (embedVocab == null)) { "--embed-model and --embed-vocab go together" }

        val startNano = System.nanoTime()
        build(
            docsDir = docsDir,
            rentryFile = rentryFile,
            unsafeFile = unsafeFile,
            reasonsFile = reasonsFile,
            outDir = outDir,
            sitelistFile = sitelistFile,
            sitelistPlusFile = sitelistPlusFile,
            fmhySitesFile = fmhySitesFile,
            historyFile = historyFile,
            embedder = embedModel?.let { model ->
                check(model.exists()) { "embedding model not found at: ${model.absolutePath}" }
                OnnxEmbedder(model.readBytes(), checkNotNull(embedVocab).readLines(), threads = Runtime.getRuntime().availableProcessors())
            },
        )
        val elapsedSec = (System.nanoTime() - startNano) / 1_000_000_000.0
        println("Completed in %.2f s".format(elapsedSec))
    }

    fun build(
        docsDir: File,
        rentryFile: File,
        unsafeFile: File,
        reasonsFile: File,
        outDir: File,
        sitelistFile: File? = null,
        sitelistPlusFile: File? = null,
        fmhySitesFile: File? = null,
        /** Pipeline `history.sqlite` (table `change_log`); its recent rows seed What's New. */
        historyFile: File? = null,
        /** Fills `entry_vectors` for semantic search; null leaves the table empty. */
        embedder: TextEmbedder? = null,
        nowSec: Long = System.currentTimeMillis() / 1000L,
    ) {
        val transformerDir = File(docsDir, ".vitepress/transformer")
        val constantsFile = File(transformerDir, "headers.json").takeIf { it.exists() }
            ?: File(transformerDir, "constants.ts")
        check(constantsFile.exists()) { "headers.json / constants.ts not found in: ${transformerDir.absolutePath}" }
        check(rentryFile.exists()) { "rentry file not found at: ${rentryFile.absolutePath}" }
        check(unsafeFile.exists()) { "unsafe domains file not found at: ${unsafeFile.absolutePath}" }
        check(reasonsFile.exists()) { "unsafe reasons file not found at: ${reasonsFile.absolutePath}" }

        val constantsText = constantsFile.readText(Charsets.UTF_8)
        val sections = Sections.parse(constantsText).filter { File(docsDir, it.file).exists() }

        val rentryHtml = rentryFile.readText(Charsets.UTF_8)
        val b64Map = Base64Map(rentryHtml)

        val unsafeDomainsText = unsafeFile.readText(Charsets.UTF_8)
        val unsafeReasonsText = reasonsFile.readText(Charsets.UTF_8)
        val unsafeList = UnsafeList.parse(unsafeDomainsText, unsafeReasonsText)

        val parsedSections = sections.map { sec ->
            val mdFile = File(docsDir, sec.file)
            val markdown = mdFile.readText(Charsets.UTF_8)
            FmhyParser.parseSection(sec, markdown, b64Map)
        }

        val allNoteLinks = parsedSections.flatMap { it.noteLinks }
        val referencedNoteIds = allNoteLinks.map { it.noteId }.distinct()
        val notesDir = File(docsDir, ".vitepress/notes")
        val criticalNotes = mutableListOf<CriticalNoteRow>()
        for (noteId in referencedNoteIds) {
            val noteFile = File(notesDir, "$noteId.md")
            if (noteFile.exists()) {
                val raw = String(noteFile.readBytes(), Charsets.UTF_8)
                val parsed = CriticalNotes.parseNote(noteId, raw)
                if (parsed != null) {
                    criticalNotes.add(parsed)
                }
            }
        }

        outDir.mkdirs()
        val tempDb = File(outDir, "temp-snapshot.db")
        if (tempDb.exists()) tempDb.delete()

        val conn = BundledSQLiteDriver().open(tempDb.absolutePath)
        var totalEntries = 0
        try {
            DatasetStore.executeSqlScript(conn, DatasetStore.loadSchemaSql())
            conn.execSQL("PRAGMA journal_mode = OFF;")
            conn.execSQL("PRAGMA synchronous = OFF;")
            conn.execSQL("PRAGMA foreign_keys = OFF;")
            conn.execSQL("BEGIN TRANSACTION;")

            val now = nowSec

            // 1. Insert sections
            val sqlSection = "INSERT INTO sections (id, title, description, file, ord) VALUES (?, ?, ?, ?, ?)"
            conn.prepare(sqlSection).use { stmt ->
                for (s in sections) {
                    stmt.bindText(1, s.id)
                    stmt.bindText(2, s.title)
                    stmt.bindText(3, s.description)
                    stmt.bindText(4, s.file)
                    stmt.bindLong(5, s.ord.toLong())
                    stmt.step()
                    stmt.reset()
                }
            }

            // 2. Insert headings
            val sqlHeading = "INSERT INTO headings (id, section_id, parent_id, level, title, anchor, ord) VALUES (?, ?, ?, ?, ?, ?, ?)"
            conn.prepare(sqlHeading).use { stmt ->
                for (p in parsedSections) {
                    for (h in p.headings) {
                        stmt.bindText(1, h.id)
                        stmt.bindText(2, h.sectionId)
                        if (h.parentId != null) stmt.bindText(3, h.parentId) else stmt.bindNull(3)
                        stmt.bindLong(4, h.level.toLong())
                        stmt.bindText(5, h.title)
                        stmt.bindText(6, h.anchor)
                        stmt.bindLong(7, h.ord.toLong())
                        stmt.step()
                        stmt.reset()
                    }
                }
            }

            // 3. Insert notes
            val sqlNote = "INSERT INTO notes (id, section_id, heading_id, ord, text_md) VALUES (?, ?, ?, ?, ?)"
            conn.prepare(sqlNote).use { stmt ->
                for (p in parsedSections) {
                    for (n in p.notes) {
                        stmt.bindText(1, n.id)
                        stmt.bindText(2, n.sectionId)
                        if (n.headingId != null) stmt.bindText(3, n.headingId) else stmt.bindNull(3)
                        stmt.bindLong(4, n.ord.toLong())
                        stmt.bindText(5, n.textMd)
                        stmt.step()
                        stmt.reset()
                    }
                }
            }

            // 3b. Insert critical_notes
            val sqlCritical = "INSERT INTO critical_notes (id, title, text_md, hash) VALUES (?, ?, ?, ?)"
            conn.prepare(sqlCritical).use { stmt ->
                for (cn in criticalNotes) {
                    stmt.bindText(1, cn.id)
                    stmt.bindText(2, cn.title)
                    stmt.bindText(3, cn.textMd)
                    stmt.bindText(4, cn.hash)
                    stmt.step()
                    stmt.reset()
                }
            }

            // 3c. Insert note_links
            val sqlNoteLinks = "INSERT INTO note_links (entry_id, note_id, section_id, line, ord) VALUES (?, ?, ?, ?, ?)"
            conn.prepare(sqlNoteLinks).use { stmt ->
                for (nl in allNoteLinks) {
                    stmt.bindText(1, nl.entryId)
                    stmt.bindText(2, nl.noteId)
                    stmt.bindText(3, nl.sectionId)
                    stmt.bindLong(4, nl.line.toLong())
                    stmt.bindLong(5, nl.ord.toLong())
                    stmt.step()
                    stmt.reset()
                }
            }

            // 4. Insert entries (nums 1..N in section/doc order)
            var currentNum = 1L
            val sqlEntry = """
                INSERT INTO entries (
                    num, id, section_id, heading_id, ord, name, url, original_url,
                    description, tags, heading_path, tier, kind, line, is_inline_more, is_base64,
                    mirrors, extra_links, first_seen, last_changed, starred_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
            conn.prepare(sqlEntry).use { stmt ->
                for (p in parsedSections) {
                    for (e in p.entries) {
                        val num = currentNum++
                        totalEntries++
                        val starredAt = if (e.tier >= 1) now else null

                        stmt.bindLong(1, num)
                        stmt.bindText(2, e.id)
                        stmt.bindText(3, e.sectionId)
                        if (e.headingId != null) stmt.bindText(4, e.headingId) else stmt.bindNull(4)
                        stmt.bindLong(5, e.ord.toLong())
                        stmt.bindText(6, e.name)
                        stmt.bindText(7, e.url)
                        if (e.originalUrl != null) stmt.bindText(8, e.originalUrl) else stmt.bindNull(8)
                        stmt.bindText(9, e.description)
                        stmt.bindText(10, e.tags)
                        stmt.bindText(11, e.headingPath)
                        stmt.bindLong(12, e.tier.toLong())
                        stmt.bindLong(13, e.kind.toLong())
                        stmt.bindLong(14, e.line.toLong())
                        stmt.bindLong(15, if (e.isInlineMore) 1L else 0L)
                        stmt.bindLong(16, if (e.isBase64) 1L else 0L)
                        stmt.bindText(17, json.encodeToString(e.mirrors))
                        stmt.bindText(18, json.encodeToString(e.extraLinks))
                        stmt.bindLong(19, now)
                        stmt.bindLong(20, now)
                        if (starredAt != null) stmt.bindLong(21, starredAt) else stmt.bindNull(21)
                        stmt.step()
                        stmt.reset()
                    }
                }
            }

            // 5. Insert unsafe domains
            val sqlUnsafe = "INSERT INTO unsafe_domains (domain, reason) VALUES (?, ?)"
            conn.prepare(sqlUnsafe).use { stmt ->
                for ((domain, reason) in unsafeList) {
                    stmt.bindText(1, domain)
                    stmt.bindText(2, reason)
                    stmt.step()
                    stmt.reset()
                }
            }

            // 5b. Insert site_lists if provided
            if (sitelistFile != null || sitelistPlusFile != null || fmhySitesFile != null) {
                val reasonsMap = try {
                    json.decodeFromString<Map<String, String>>(unsafeReasonsText)
                } catch (_: Exception) {
                    emptyMap()
                }

                val sqlSiteLists = "INSERT OR REPLACE INTO site_lists (key, list, reason) VALUES (?, ?, ?)"
                conn.prepare(sqlSiteLists).use { stmt ->
                    val unsafeKeys = mutableSetOf<String>()
                    if (sitelistFile != null && sitelistFile.exists()) {
                        for (line in sitelistFile.readLines(Charsets.UTF_8)) {
                            val k = normalizeListKey(line) ?: continue
                            unsafeKeys.add(k)
                            val host = k.substringBefore('/')
                            val r = reasonsMap[k] ?: reasonsMap[host] ?: reasonsMap["www.$host"] ?: ""
                            stmt.bindText(1, k)
                            stmt.bindText(2, "unsafe")
                            stmt.bindText(3, r)
                            stmt.step()
                            stmt.reset()
                        }
                    }
                    for ((k, r) in reasonsMap) {
                        val norm = normalizeListKey(k) ?: continue
                        if (k.contains('/')) {
                            stmt.bindText(1, norm)
                            stmt.bindText(2, "unsafe")
                            stmt.bindText(3, r)
                            stmt.step()
                            stmt.reset()
                        }
                    }

                    if (sitelistPlusFile != null && sitelistPlusFile.exists()) {
                        for (line in sitelistPlusFile.readLines(Charsets.UTF_8)) {
                            val k = normalizeListKey(line) ?: continue
                            val host = k.substringBefore('/')
                            val r = reasonsMap[k] ?: reasonsMap[host] ?: reasonsMap["www.$host"] ?: ""
                            stmt.bindText(1, k)
                            stmt.bindText(2, "potentially_unsafe")
                            stmt.bindText(3, r)
                            stmt.step()
                            stmt.reset()
                        }
                    }

                    if (fmhySitesFile != null && fmhySitesFile.exists()) {
                        for (line in fmhySitesFile.readLines(Charsets.UTF_8)) {
                            val k = normalizeListKey(line) ?: continue
                            stmt.bindText(1, k)
                            stmt.bindText(2, "fmhy")
                            stmt.bindText(3, "")
                            stmt.step()
                            stmt.reset()
                        }
                    }
                }
            }

            // 5b. What's New history from the pipeline (the app has no git history of its own)
            if (historyFile != null) {
                val n = importHistory(conn, historyFile, since = now - HISTORY_DAYS * 86_400L)
                println("SnapshotBuilder: $n history rows")
            }

            if (embedder != null) {
                val start = System.nanoTime()
                val n = EntryVectors.indexAll(conn, embedder) { println("SnapshotBuilder: $it") }
                println("SnapshotBuilder: $n entry vectors in %.1f s".format(Locale.ROOT, (System.nanoTime() - start) / 1e9))
            }

            // 6. Insert meta
            val sqlMeta = "INSERT INTO meta (key, value) VALUES (?, ?)"
            conn.prepare(sqlMeta).use { stmt ->
                val metaRows = listOf(
                    "schema" to DATASET_SCHEMA.toString(),
                    "version" to "1",
                    "created" to now.toString(),
                    "last_sync" to now.toString(),
                    "source" to "bundled"
                )
                for ((k, v) in metaRows) {
                    stmt.bindText(1, k)
                    stmt.bindText(2, v)
                    stmt.step()
                    stmt.reset()
                }
            }

            conn.execSQL("COMMIT;")

            // FTS optimize + VACUUM
            conn.execSQL("INSERT INTO fts_words(fts_words) VALUES('optimize');")
            conn.execSQL("INSERT INTO fts_tri(fts_tri) VALUES('optimize');")
            conn.execSQL("VACUUM;")
        } finally {
            conn.close()
        }

        val rawSize = tempDb.length()

        // Write snapshot.gzbin (gzip level 9)
        val gzbinFile = File(outDir, "snapshot.gzbin")
        if (gzbinFile.exists()) gzbinFile.delete()

        gzbinFile.outputStream().buffered().use { fos ->
            val gzos = GzipLevel9OutputStream(fos)
            gzos.buffered().use { gzOut ->
                tempDb.inputStream().buffered().use { dbIn ->
                    dbIn.copyTo(gzOut)
                }
            }
        }
        val gzSize = gzbinFile.length()

        // Build snapshot-state.json
        val fileStates = mutableMapOf<String, FileState>()
        fileStates["docs/.vitepress/transformer/${constantsFile.name}"] = FileState(etag = null, sha256 = sha256(constantsFile))
        fileStates["rentry"] = FileState(etag = null, sha256 = sha256(rentryFile))
        fileStates["filterlist-domains.txt"] = FileState(etag = null, sha256 = sha256(unsafeFile))
        fileStates["filterlists-reasons.json"] = FileState(etag = null, sha256 = sha256(reasonsFile))
        if (sitelistFile != null && sitelistFile.exists()) {
            fileStates["sitelist.txt"] = FileState(etag = null, sha256 = sha256(sitelistFile))
        }
        if (sitelistPlusFile != null && sitelistPlusFile.exists()) {
            fileStates["sitelist-plus.txt"] = FileState(etag = null, sha256 = sha256(sitelistPlusFile))
        }
        if (fmhySitesFile != null && fmhySitesFile.exists()) {
            fileStates["fmhy-filterlist.txt"] = FileState(etag = null, sha256 = sha256(fmhySitesFile))
        }

        for (s in sections) {
            val f = File(docsDir, s.file)
            fileStates["docs/${s.file}"] = FileState(etag = null, sha256 = sha256(f))
        }

        val criticalNoteIds = criticalNotes.map { it.id }.toSet()
        for (noteId in referencedNoteIds) {
            val noteFile = File(notesDir, "$noteId.md")
            if (noteFile.exists()) {
                fileStates["docs/.vitepress/notes/$noteId.md"] = FileState(
                    etag = null,
                    sha256 = sha256(noteFile),
                    checkedAt = nowSec,
                    critical = criticalNoteIds.contains(noteId),
                )
            }
        }

        val now = nowSec
        val syncState = SyncState(
            // Never checked: the first launch must sync, however recently the APK was built.
            lastCheck = 0L,
            lastSuccess = now,
            source = "bundled",
            files = fileStates,
            version = 1L
        )

        val stateFile = File(outDir, "snapshot-state.json")
        stateFile.writeText(json.encodeToString(syncState))

        tempDb.delete()

        println("SnapshotBuilder: $totalEntries entries, ${sections.size} sections, ${criticalNotes.size} critical notes, ${allNoteLinks.size} note links, raw size: $rawSize bytes, gz size: $gzSize bytes")
    }

    /** How far back the bundled What's New history reaches (the screen shows at most 30 days). */
    const val HISTORY_DAYS = 120L

    /** A single commit touching more rows than this is a restructure of the upstream wiki (a file split,
     * a section rewrite), not people adding links: one 13k-row "added" commit would bury everything else. */
    const val HISTORY_MAX_ROWS_PER_COMMIT = 400

    internal fun importHistory(conn: androidx.sqlite.SQLiteConnection, historyFile: File, since: Long): Int {
        check(historyFile.exists()) { "history file not found at: ${historyFile.absolutePath}" }
        val src = BundledSQLiteDriver().open(historyFile.absolutePath)
        var inserted = 0
        try {
            val sql = """
                SELECT ts, kind, entry_id, section_id, name, url, detail, commit_sha
                FROM change_log
                WHERE ts >= ? AND url != '' AND commit_sha NOT IN (
                    SELECT commit_sha FROM change_log WHERE ts >= ? GROUP BY commit_sha HAVING COUNT(*) > ?
                )
                ORDER BY id ASC
            """.trimIndent()
            conn.prepare(
                "INSERT OR IGNORE INTO changes (ts, kind, entry_id, section_id, name, url, detail, commit_sha) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            ).use { ins ->
                src.prepare(sql).use { sel ->
                    sel.bindLong(1, since)
                    sel.bindLong(2, since)
                    sel.bindLong(3, HISTORY_MAX_ROWS_PER_COMMIT.toLong())
                    while (sel.step()) {
                        ins.bindLong(1, sel.getLong(0))
                        for (c in 1..7) ins.bindText(c + 1, sel.getText(c))
                        ins.step()
                        ins.reset()
                        inserted++
                    }
                }
            }
        } finally {
            src.close()
        }
        return inserted
    }

    private class GzipLevel9OutputStream(out: OutputStream) : GZIPOutputStream(out) {
        init {
            def.setLevel(Deflater.BEST_COMPRESSION)
        }
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            var n: Int
            while (input.read(buf).also { n = it } != -1) {
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun normalizeListKey(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("!")) return null
        var clean = trimmed
        if (clean.contains("://")) {
            clean = clean.substringAfter("://")
        }
        clean = clean.substringBefore("#").substringBefore("?").trimEnd('/')
        if (clean.isEmpty()) return null

        val slashIdx = clean.indexOf('/')
        val hostPart = if (slashIdx != -1) clean.substring(0, slashIdx) else clean
        val pathPart = if (slashIdx != -1) clean.substring(slashIdx) else ""

        val normalizedHost = hostPart.lowercase().removePrefix("www.")
        if (normalizedHost.isEmpty()) return null
        val normalizedPath = pathPart.lowercase().trimEnd('/')
        return if (normalizedPath.isEmpty()) normalizedHost else "$normalizedHost$normalizedPath"
    }
}
