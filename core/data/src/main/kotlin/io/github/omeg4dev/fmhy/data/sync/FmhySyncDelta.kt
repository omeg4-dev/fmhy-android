package io.github.omeg4dev.fmhy.data.sync

import androidx.sqlite.SQLiteConnection
import io.github.omeg4dev.fmhy.data.DatasetStore
import io.github.omeg4dev.fmhy.data.model.ChangeKind
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.model.Section
import io.github.omeg4dev.fmhy.data.parse.EntryRow
import io.github.omeg4dev.fmhy.data.parse.HeadingRow
import io.github.omeg4dev.fmhy.data.parse.NoteLinkRow
import io.github.omeg4dev.fmhy.data.parse.NoteRow
import io.github.omeg4dev.fmhy.data.parse.ParsedSection
import io.github.omeg4dev.fmhy.data.tracker.ChangeClassifier
import kotlinx.serialization.encodeToString

/**
 * What one page changes. Nothing else of the parsed page is kept: after a few weeks every page differs from the bundled
 * copy, and the old and new rows of all pages together did not fit into the memory of small phones.
 */
internal class EntryDiff(
    val sectionId: String,
    val headings: List<HeadingRow>,
    val notes: List<NoteRow>,
    val noteLinks: List<NoteLinkRow>,
    val vanished: List<Entry>,
    val inserted: List<EntryRow>,
    val updated: List<Pair<Entry, EntryRow>>,
    /** Only their place in the section changed: one new entry at the top moves every row below it. */
    val moved: List<PlaceUpdate>,
    /** Only their line changed, or description links were read for the first time: saved, but not a change to show anyone. */
    val silentlyUpdated: List<PlaceUpdate>,
)

/** [extraLinksJson] is null when the stored links stay. */
internal class PlaceUpdate(val id: String, val ord: Int, val line: Int, val extraLinksJson: String?)

/** [parserUpgraded]: the stored rows come from an older parser, so links inside descriptions are not news. */
internal suspend fun FmhySync.diffSection(parsed: ParsedSection, parserUpgraded: Boolean = false): EntryDiff {
    val secId = parsed.section.id
    val existingEntries = store.entriesForSection(secId).associateBy { it.id }
    val newEntries = parsed.entries
    val newIds = newEntries.mapTo(HashSet()) { it.id }

    val updated = mutableListOf<Pair<Entry, EntryRow>>()
    val moved = mutableListOf<PlaceUpdate>()
    val silent = mutableListOf<PlaceUpdate>()

    for (newRow in newEntries) {
        val old = existingEntries[newRow.id] ?: continue
        val newMirrorsJson = json.encodeToString(newRow.mirrors)
        val oldMirrorsJson = json.encodeToString(old.mirrors)
        val newExtraJson = json.encodeToString(newRow.extraLinks)
        val oldExtraJson = json.encodeToString(old.extraLinks)
        val extraChanged = oldExtraJson != newExtraJson
        val extraEdited = extraChanged && (
            !parserUpgraded ||
                oldExtraJson != json.encodeToString(newRow.extraLinks.filter { it.desc == null })
            )
        val oldTagsStr = old.tags.joinToString("|")

        val contentChanged = old.headingId != newRow.headingId ||
            old.name != newRow.name ||
            old.url != newRow.url ||
            old.originalUrl != newRow.originalUrl ||
            old.description != newRow.description ||
            oldTagsStr != newRow.tags ||
            old.headingPath != newRow.headingPath ||
            old.tier.value != newRow.tier ||
            old.kind.value != newRow.kind ||
            old.isInlineMore != newRow.isInlineMore ||
            old.isBase64 != newRow.isBase64 ||
            oldMirrorsJson != newMirrorsJson ||
            extraEdited

        if (contentChanged) {
            updated.add(old to newRow)
        } else if (old.ord != newRow.ord || old.line != newRow.line || extraChanged) {
            val place = PlaceUpdate(newRow.id, newRow.ord, newRow.line, newExtraJson.takeIf { extraChanged })
            if (old.ord != newRow.ord) moved.add(place) else silent.add(place)
        }
    }

    return EntryDiff(
        sectionId = secId,
        headings = parsed.headings,
        notes = parsed.notes,
        noteLinks = parsed.noteLinks,
        vanished = existingEntries.values.filter { it.id !in newIds },
        inserted = newEntries.filter { it.id !in existingEntries },
        updated = updated,
        moved = moved,
        silentlyUpdated = silent,
    )
}

internal fun applyAbsentSections(conn: SQLiteConnection, absentSections: List<Section>) {
    // A. Absent sections: delete their rows
    for (absent in absentSections) {
        conn.prepare("DELETE FROM entries WHERE section_id = ?").use { stmt ->
            stmt.bindText(1, absent.id)
            stmt.step()
        }
        conn.prepare("DELETE FROM headings WHERE section_id = ?").use { stmt ->
            stmt.bindText(1, absent.id)
            stmt.step()
        }
        conn.prepare("DELETE FROM notes WHERE section_id = ?").use { stmt ->
            stmt.bindText(1, absent.id)
            stmt.step()
        }
        conn.prepare("DELETE FROM note_links WHERE section_id = ?").use { stmt ->
            stmt.bindText(1, absent.id)
            stmt.step()
        }
        conn.prepare("DELETE FROM sections WHERE id = ?").use { stmt ->
            stmt.bindText(1, absent.id)
            stmt.step()
        }
    }
}

internal fun FmhySync.applySectionDiffs(
    conn: SQLiteConnection,
    sectionDiffs: List<EntryDiff>,
    startNum: Long,
    now: Long,
): Long {
    var nextNum = startNum
    // B. Per changed section
    for (diff in sectionDiffs) {
        val secId = diff.sectionId

        // Replace headings
        conn.prepare("DELETE FROM headings WHERE section_id = ?").use { stmt ->
            stmt.bindText(1, secId)
            stmt.step()
        }
        val sqlHeading = "INSERT INTO headings (id, section_id, parent_id, level, title, anchor, ord) VALUES (?, ?, ?, ?, ?, ?, ?)"
        conn.prepare(sqlHeading).use { stmt ->
            for (h in diff.headings) {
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

        // Replace notes
        conn.prepare("DELETE FROM notes WHERE section_id = ?").use { stmt ->
            stmt.bindText(1, secId)
            stmt.step()
        }
        val sqlNote = "INSERT INTO notes (id, section_id, heading_id, ord, text_md) VALUES (?, ?, ?, ?, ?)"
        conn.prepare(sqlNote).use { stmt ->
            for (n in diff.notes) {
                stmt.bindText(1, n.id)
                stmt.bindText(2, n.sectionId)
                if (n.headingId != null) stmt.bindText(3, n.headingId) else stmt.bindNull(3)
                stmt.bindLong(4, n.ord.toLong())
                stmt.bindText(5, n.textMd)
                stmt.step()
                stmt.reset()
            }
        }

        // Replace note_links
        conn.prepare("DELETE FROM note_links WHERE section_id = ?").use { stmt ->
            stmt.bindText(1, secId)
            stmt.step()
        }
        val sqlNoteLinks = "INSERT INTO note_links (entry_id, note_id, section_id, line, ord) VALUES (?, ?, ?, ?, ?)"
        conn.prepare(sqlNoteLinks).use { stmt ->
            for (nl in diff.noteLinks) {
                stmt.bindText(1, nl.entryId)
                stmt.bindText(2, nl.noteId)
                stmt.bindText(3, nl.sectionId)
                stmt.bindLong(4, nl.line.toLong())
                stmt.bindLong(5, nl.ord.toLong())
                stmt.step()
                stmt.reset()
            }
        }

        // Vanished entries: delete from entries table
        conn.prepare("DELETE FROM entries WHERE id = ?").use { delStmt ->
            for (v in diff.vanished) {
                delStmt.bindText(1, v.id)
                delStmt.step()
                delStmt.reset()
            }
        }

        // Inserted entries: insert into entries table
        val sqlInsertEntry = """
            INSERT INTO entries (
                num, id, section_id, heading_id, ord, name, url, original_url,
                description, tags, heading_path, tier, kind, line, is_inline_more, is_base64,
                mirrors, extra_links, first_seen, last_changed, starred_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        conn.prepare(sqlInsertEntry).use { insStmt ->
            for (ins in diff.inserted) {
                val num = ++nextNum
                val starredAt = if (ins.tier >= 1) now else null

                insStmt.bindLong(1, num)
                insStmt.bindText(2, ins.id)
                insStmt.bindText(3, ins.sectionId)
                if (ins.headingId != null) insStmt.bindText(4, ins.headingId) else insStmt.bindNull(4)
                insStmt.bindLong(5, ins.ord.toLong())
                insStmt.bindText(6, ins.name)
                insStmt.bindText(7, ins.url)
                if (ins.originalUrl != null) insStmt.bindText(8, ins.originalUrl) else insStmt.bindNull(8)
                insStmt.bindText(9, ins.description)
                insStmt.bindText(10, ins.tags)
                insStmt.bindText(11, ins.headingPath)
                insStmt.bindLong(12, ins.tier.toLong())
                insStmt.bindLong(13, ins.kind.toLong())
                insStmt.bindLong(14, ins.line.toLong())
                insStmt.bindLong(15, if (ins.isInlineMore) 1L else 0L)
                insStmt.bindLong(16, if (ins.isBase64) 1L else 0L)
                insStmt.bindText(17, json.encodeToString(ins.mirrors))
                insStmt.bindText(18, json.encodeToString(ins.extraLinks))
                insStmt.bindLong(19, now)
                insStmt.bindLong(20, now)
                if (starredAt != null) insStmt.bindLong(21, starredAt) else insStmt.bindNull(21)
                insStmt.step()
                insStmt.reset()
            }
        }

        // Updated entries: update fields in entries table
        val sqlUpdateEntry = """
            UPDATE entries SET
                section_id = ?, heading_id = ?, ord = ?, name = ?, url = ?,
                original_url = ?, description = ?, tags = ?, heading_path = ?,
                tier = ?, kind = ?, line = ?, is_inline_more = ?, is_base64 = ?, mirrors = ?,
                extra_links = ?, last_changed = ?, starred_at = ?
            WHERE id = ?
        """.trimIndent()
        conn.prepare(sqlUpdateEntry).use { upStmt ->
            for ((old, row) in diff.updated) {
                val starredAt = if (old.tier.value == 0 && row.tier >= 1) {
                    now
                } else if (row.tier == 0) {
                    null
                } else {
                    old.starredAt ?: now
                }

                upStmt.bindText(1, row.sectionId)
                if (row.headingId != null) upStmt.bindText(2, row.headingId) else upStmt.bindNull(2)
                upStmt.bindLong(3, row.ord.toLong())
                upStmt.bindText(4, row.name)
                upStmt.bindText(5, row.url)
                if (row.originalUrl != null) upStmt.bindText(6, row.originalUrl) else upStmt.bindNull(6)
                upStmt.bindText(7, row.description)
                upStmt.bindText(8, row.tags)
                upStmt.bindText(9, row.headingPath)
                upStmt.bindLong(10, row.tier.toLong())
                upStmt.bindLong(11, row.kind.toLong())
                upStmt.bindLong(12, row.line.toLong())
                upStmt.bindLong(13, if (row.isInlineMore) 1L else 0L)
                upStmt.bindLong(14, if (row.isBase64) 1L else 0L)
                upStmt.bindText(15, json.encodeToString(row.mirrors))
                upStmt.bindText(16, json.encodeToString(row.extraLinks))
                upStmt.bindLong(17, now)
                if (starredAt != null) upStmt.bindLong(18, starredAt) else upStmt.bindNull(18)
                upStmt.bindText(19, row.id)
                upStmt.step()
                upStmt.reset()
            }
        }

        // Moved entries: same fields as above, but only the place can differ
        val sqlMove = """
            UPDATE entries SET
                ord = ?, line = ?, extra_links = COALESCE(?, extra_links), last_changed = ?,
                starred_at = CASE WHEN tier >= 1 THEN COALESCE(starred_at, ?) END
            WHERE id = ?
        """.trimIndent()
        conn.prepare(sqlMove).use { stmt ->
            for (place in diff.moved) {
                stmt.bindLong(1, place.ord.toLong())
                stmt.bindLong(2, place.line.toLong())
                if (place.extraLinksJson != null) stmt.bindText(3, place.extraLinksJson) else stmt.bindNull(3)
                stmt.bindLong(4, now)
                stmt.bindLong(5, now)
                stmt.bindText(6, place.id)
                stmt.step()
                stmt.reset()
            }
        }

        // Silently updated entries: no change recorded, last_changed stays
        conn.prepare("UPDATE entries SET line = ?, extra_links = COALESCE(?, extra_links) WHERE id = ?").use { stmt ->
            for (place in diff.silentlyUpdated) {
                stmt.bindLong(1, place.line.toLong())
                if (place.extraLinksJson != null) stmt.bindText(2, place.extraLinksJson) else stmt.bindNull(2)
                stmt.bindText(3, place.id)
                stmt.step()
                stmt.reset()
            }
        }
    }
    return nextNum
}

        internal data class SyncChange(
            val kind: String,
            val entryId: String,
            val sectionId: String,
            val name: String,
            val url: String,
            val detail: String,
        )

internal fun classifyChanges(
    absentSections: List<Section>,
    absentSectionEntries: Map<Section, List<Entry>>,
    sectionDiffs: List<EntryDiff>,
    parserUpgraded: Boolean = false,
): List<SyncChange> {
    val allRemoved = mutableListOf<Entry>()
    for (absent in absentSections) {
        allRemoved.addAll(absentSectionEntries[absent] ?: emptyList())
    }
    for (diff in sectionDiffs) {
        allRemoved.addAll(diff.vanished)
    }

    val allInserted = mutableListOf<EntryRow>()
    for (diff in sectionDiffs) {
        allInserted.addAll(diff.inserted)
    }

    val processedRemoved = mutableSetOf<String>()
    val processedInserted = mutableSetOf<String>()
    val changesToRecord = mutableListOf<SyncChange>()

    // 1. Moves: removed from section A and added in section B with same normalised URL -> one moved row (detail = A)
    for (rem in allRemoved) {
        if (rem.id in processedRemoved) continue
        val normRemUrl = DatasetStore.normalizeEntryUrl(rem.url)
        val ins = allInserted.firstOrNull {
            it.id !in processedInserted &&
            it.sectionId != rem.sectionId &&
            DatasetStore.normalizeEntryUrl(it.url) == normRemUrl
        }
        if (ins != null) {
            processedRemoved.add(rem.id)
            processedInserted.add(ins.id)
            changesToRecord.add(
                SyncChange(
                    kind = ChangeKind.MOVED.value,
                    entryId = ins.id,
                    sectionId = ins.sectionId,
                    name = ins.name,
                    url = ins.url,
                    detail = rem.sectionId,
                )
            )
        }
    }

    // 2. Renamed/url-changed entries:
    // pair a removed and an added entry in the same section and heading with:
    // same lower-cased name -> url_changed
    for (rem in allRemoved) {
        if (rem.id in processedRemoved) continue
        val normRemUrl = DatasetStore.normalizeEntryUrl(rem.url)
        val ins = allInserted.firstOrNull {
            it.id !in processedInserted &&
            it.sectionId == rem.sectionId &&
            it.headingId == rem.headingId &&
            it.name.trim().lowercase() == rem.name.trim().lowercase() &&
            DatasetStore.normalizeEntryUrl(it.url) != normRemUrl
        }
        if (ins != null) {
            processedRemoved.add(rem.id)
            processedInserted.add(ins.id)
            changesToRecord.add(
                SyncChange(
                    kind = ChangeKind.URL_CHANGED.value,
                    entryId = ins.id,
                    sectionId = ins.sectionId,
                    name = ins.name,
                    url = ins.url,
                    detail = rem.url,
                )
            )
        }
    }

    // same normalised URL and different name -> renamed
    for (rem in allRemoved) {
        if (rem.id in processedRemoved) continue
        val normRemUrl = DatasetStore.normalizeEntryUrl(rem.url)
        val ins = allInserted.firstOrNull {
            it.id !in processedInserted &&
            it.sectionId == rem.sectionId &&
            it.headingId == rem.headingId &&
            DatasetStore.normalizeEntryUrl(it.url) == normRemUrl &&
            it.name.trim() != rem.name.trim()
        }
        if (ins != null) {
            processedRemoved.add(rem.id)
            processedInserted.add(ins.id)
            changesToRecord.add(
                SyncChange(
                    kind = ChangeKind.RENAMED.value,
                    entryId = ins.id,
                    sectionId = ins.sectionId,
                    name = ins.name,
                    url = ins.url,
                    detail = rem.name,
                )
            )
        }
    }

    // 3. Unpaired removed stay removed
    for (rem in allRemoved) {
        if (rem.id !in processedRemoved) {
            changesToRecord.add(
                SyncChange(
                    kind = ChangeKind.REMOVED.value,
                    entryId = rem.id,
                    sectionId = rem.sectionId,
                    name = rem.name,
                    url = rem.url,
                    detail = "",
                )
            )
        }
    }

    // 4. Unpaired inserted stay added
    for (ins in allInserted) {
        if (ins.id !in processedInserted) {
            changesToRecord.add(
                SyncChange(
                    kind = ChangeKind.ADDED.value,
                    entryId = ins.id,
                    sectionId = ins.sectionId,
                    name = ins.name,
                    url = ins.url,
                    detail = "",
                )
            )
        }
    }

    // 5. Updated entries present in both (diff.updated)
    for (diff in sectionDiffs) {
        for ((old, row) in diff.updated) {
            val oldLine = ChangeClassifier.buildComparableLine(
                old.name,
                old.url,
                old.description,
                old.tier.value,
                old.extraLinks.map { it.label to it.url }
            )
            val newLine = ChangeClassifier.buildComparableLine(
                row.name,
                row.url,
                row.description,
                row.tier,
                row.extraLinks.filter { !parserUpgraded || it.desc == null }.map { it.label to it.url }
            )
            val lineDiff = ChangeClassifier.classify(oldLine, newLine)
            for (k in lineDiff.kinds) {
                val detail = when (k) {
                    ChangeKind.RENAMED -> lineDiff.oldName ?: old.name
                    ChangeKind.URL_CHANGED -> lineDiff.oldUrl ?: old.url
                    ChangeKind.EDITED -> ChangeClassifier.editedDetail(oldLine, newLine)
                    else -> ""
                }
                changesToRecord.add(
                    SyncChange(
                        kind = k.value,
                        entryId = row.id,
                        sectionId = row.sectionId,
                        name = row.name,
                        url = row.url,
                        detail = detail,
                    )
                )
            }
        }
    }
    return changesToRecord
}

internal fun insertChanges(conn: SQLiteConnection, changesToRecord: List<SyncChange>, now: Long, commitSha: String) {
    val sqlInsertChange = "INSERT OR IGNORE INTO changes (ts, kind, entry_id, section_id, name, url, detail, commit_sha) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
    conn.prepare(sqlInsertChange).use { chStmt ->
        for (ch in changesToRecord) {
            chStmt.bindLong(1, now)
            chStmt.bindText(2, ch.kind)
            chStmt.bindText(3, ch.entryId)
            chStmt.bindText(4, ch.sectionId)
            chStmt.bindText(5, ch.name)
            chStmt.bindText(6, ch.url)
            chStmt.bindText(7, ch.detail)
            chStmt.bindText(8, commitSha)
            chStmt.step()
            chStmt.reset()
        }
    }
}
