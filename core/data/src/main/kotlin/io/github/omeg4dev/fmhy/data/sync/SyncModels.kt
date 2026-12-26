package io.github.omeg4dev.fmhy.data.sync

import kotlinx.serialization.Serializable

@Serializable
data class FileState(
    val etag: String? = null,
    val sha256: String,
    val checkedAt: Long = 0L,
    val critical: Boolean? = null,
)

@Serializable
data class SyncState(
    val lastCheck: Long = 0L,
    val lastSuccess: Long = 0L,
    val source: String = "primary",
    val files: Map<String, FileState> = emptyMap(),
    val version: Long = 0L,
    /** [io.github.omeg4dev.fmhy.data.parse.FmhyParser.PARSER_VERSION] the stored pages were read with; 0 = before 1.5.4. */
    val parserVersion: Int = 0,
)
