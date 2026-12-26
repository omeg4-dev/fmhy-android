package io.github.omeg4dev.fmhy.data.parse

import kotlinx.serialization.Serializable

@Serializable
data class SectionInfo(
    val id: String,
    val title: String,
    val description: String,
    val file: String,
    val ord: Int
)

@Serializable
data class HeadingRow(
    val id: String,
    val sectionId: String,
    val parentId: String?,
    val level: Int,
    val title: String,
    val anchor: String,
    val ord: Int
)

/** [desc]: see [io.github.omeg4dev.fmhy.data.model.Link.desc]. Both classes must serialize to the same JSON. */
@Serializable
data class LinkRow(
    val label: String,
    val url: String,
    val desc: Int? = null,
)

@Serializable
data class EntryRow(
    val id: String,
    val sectionId: String,
    val headingId: String?,
    val ord: Int,
    val name: String,
    val url: String,
    val originalUrl: String?,
    val description: String,
    val tags: String,
    val headingPath: String,
    val tier: Int,
    val kind: Int = 0,
    val line: Int = 0,
    val isInlineMore: Boolean,
    val isBase64: Boolean,
    val mirrors: List<LinkRow>,
    val extraLinks: List<LinkRow>
)

@Serializable
data class NoteRow(
    val id: String,
    val sectionId: String,
    val headingId: String?,
    val ord: Int,
    val textMd: String
)

@Serializable
data class CriticalNoteRow(
    val id: String,
    val title: String,
    val textMd: String,
    val hash: String,
)

@Serializable
data class NoteLinkRow(
    val entryId: String,
    val noteId: String,
    val sectionId: String,
    val line: Int,
    val ord: Int,
)

data class ParsedSection(
    val section: SectionInfo,
    val headings: List<HeadingRow>,
    val entries: List<EntryRow>,
    val notes: List<NoteRow>,
    val unparsedLines: Int,
    val noteLinks: List<NoteLinkRow> = emptyList(),
)
