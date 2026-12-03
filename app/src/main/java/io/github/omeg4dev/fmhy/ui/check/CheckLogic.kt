package io.github.omeg4dev.fmhy.ui.check

/**
 * Drops recent checks that are only a typing stage of a newer check ("exa" -> "example.com"),
 * which older versions saved on every pause. Also removes case-insensitive duplicates.
 * Order is kept; the newest entry wins.
 */
fun pruneRecentChecks(items: List<RecentCheck>): List<RecentCheck> {
    fun key(r: RecentCheck) = r.url.trim().lowercase()
    val kept = ArrayList<RecentCheck>(items.size)
    for (item in items) {
        val k = key(item)
        val shadowed = items.any { other ->
            other !== item && other.ts >= item.ts && key(other).let { o ->
                (o.length > k.length && o.startsWith(k)) || (o == k && (other.ts > item.ts || items.indexOf(other) < items.indexOf(item)))
            }
        }
        if (!shadowed) kept += item
    }
    return kept
}

/** Breadcrumb parts "Section > heading > ..." without repeating a title ("Dev Tools > Dev Tools > Git"). */
fun matchBreadcrumb(sectionTitle: String?, headingPath: String): List<String> {
    // The dataset joins headings with "›" (schema/dataset.sql); older paths and tests use ">".
    val parts = headingPath.split('>', '\u203A').map { it.trim() }.filter { it.isNotEmpty() }
    val section = sectionTitle?.trim().orEmpty()
    val all = if (section.isEmpty()) parts else listOf(section) + parts
    return all.fold(mutableListOf()) { acc, part ->
        if (acc.lastOrNull()?.equals(part, ignoreCase = true) != true) acc += part
        acc
    }
}
