package io.github.omeg4dev.fmhy.browser

import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.safety.SafeGuard

/**
 * The lookalike flag is only a name match against FMHY's list, so the wording says just that and
 * names the listed site it resembles (download dialog, warning page, Link Checker).
 */
object LookalikeText {
    const val NO_HOST = "Name looks like a site FMHY lists"

    fun line(listedHost: String?): String =
        listedHost?.trim()?.takeIf { it.isNotEmpty() }?.let { "Name looks like a listed site: $it" } ?: NO_HOST

    /** Host of the first matched FMHY entry, or null when there is none. */
    fun hostOf(lookalikes: List<Entry>?): String? =
        lookalikes?.firstOrNull()?.let { SafeGuard.extractHostFromUrl(it.url) }?.takeIf { it.isNotBlank() }
}
