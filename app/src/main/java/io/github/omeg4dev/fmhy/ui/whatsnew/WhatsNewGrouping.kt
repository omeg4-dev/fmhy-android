package io.github.omeg4dev.fmhy.ui.whatsnew

import io.github.omeg4dev.fmhy.data.DatasetStore
import io.github.omeg4dev.fmhy.data.model.ChangeItem
import io.github.omeg4dev.fmhy.data.model.ChangeKind
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.user.Follow
import io.github.omeg4dev.fmhy.ui.common.DateFormatters
import io.github.omeg4dev.fmhy.ui.common.FollowTree
import java.net.URI
import java.time.Instant
import java.time.ZoneId

data class ChangeCard(
    val key: String,
    val ts: Long,
    val primaryKind: ChangeKind,
    val kinds: Set<ChangeKind>,
    val name: String,
    val url: String,
    val sectionId: String,
    val entry: Entry?,
    val oldName: String?,
    val oldUrl: String?,
    val oldSectionId: String?,
    val oldLine: String?,
)

data class DayGroup(
    val dayHeader: String,
    val cards: List<ChangeCard>,
)

enum class WhatsNewPeriod(val days: Int, val label: String) {
    SINCE_LAST_VISIT(0, "Since last visit"),
    DAY(1, "Last 24 hours"),
    WEEK(7, "Last 7 days"),
    MONTH(30, "Last 30 days"),
}

fun sinceLastVisitLabel(cutoffSec: Long, nowSec: Long): String {
    if (cutoffSec <= 0L) return "Since last visit"
    val diff = (nowSec - cutoffSec).coerceAtLeast(0L)
    val rel = when {
        diff < 60 -> "just now"
        diff < 3600 -> {
            val m = diff / 60
            if (m == 1L) "1 minute ago" else "$m minutes ago"
        }
        diff < 86400 -> {
            val h = diff / 3600
            if (h == 1L) "1 hour ago" else "$h hours ago"
        }
        diff < 86400 * 2 -> "yesterday"
        diff < 86400 * 7 -> "${diff / 86400} days ago"
        else -> {
            val w = diff / (86400 * 7)
            if (w == 1L) "1 week ago" else "$w weeks ago"
        }
    }
    return "Since last visit · $rel"
}

/**
 * "history starts 1 Nov" when the recorded history does not reach back across the chosen period
 * (a day of slack), so equal counts for week and month are explained. Null otherwise.
 */
fun historyNote(
    period: WhatsNewPeriod,
    historyStartTs: Long?,
    nowSec: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String? {
    if (historyStartTs == null || period.days == 0) return null
    val periodStart = nowSec - period.days * 86_400L
    if (historyStartTs <= periodStart + 86_400L) return null
    val date = Instant.ofEpochSecond(historyStartTs).atZone(zoneId).toLocalDate()
    return "history starts ${date.dayOfMonth} ${date.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US)}"
}

sealed interface WhatsNewScope {
    data object All : WhatsNewScope
    data object Following : WhatsNewScope
    data object Saved : WhatsNewScope
    data class Sections(val sections: Set<String>) : WhatsNewScope
}

sealed interface FeedItem {
    val key: String

    data class Single(val card: ChangeCard) : FeedItem {
        override val key: String get() = card.key
    }

    data class EditFold(
        override val key: String,
        val sectionId: String,
        val headingId: String?,
        val cards: List<ChangeCard>,
    ) : FeedItem
}

object WhatsNewGrouping {

    /** Small text edits outnumber everything else, so the feed starts without them (one tap in the type menu). */
    val DEFAULT_TYPES: Set<ChangeKind> = ChangeKind.entries.toSet() - ChangeKind.EDITED

    /** Priority order: REMOVED > ADDED > MOVED > RENAMED > URL_CHANGED > STARRED > UNSTARRED > EDITED */
    val PRIMARY_KIND_PRIORITY: List<ChangeKind> = listOf(
        ChangeKind.REMOVED,
        ChangeKind.ADDED,
        ChangeKind.MOVED,
        ChangeKind.RENAMED,
        ChangeKind.URL_CHANGED,
        ChangeKind.STARRED,
        ChangeKind.UNSTARRED,
        ChangeKind.EDITED,
    )

    fun cardKey(item: ChangeItem, zoneId: ZoneId = ZoneId.systemDefault()): String {
        // The address identifies a site across producers and sections (entry ids differ per section),
        // so a remove in one section and an add in another land in the same card.
        val baseKey = DatasetStore.normalizeEntryUrl(item.url).ifEmpty { item.entryId.ifBlank { item.name } }
        val localDay = Instant.ofEpochSecond(item.ts).atZone(zoneId).toLocalDate().toEpochDay()
        return "$baseKey:$localDay"
    }

    /**
     * Collapses ChangeItems into ChangeCards:
     * - Grouped by key (entryId or normalised url) + local day
     * - Latest timestamp and latest properties
     * - Primary kind priority: REMOVED > ADDED > MOVED > RENAMED > URL_CHANGED > STARRED > UNSTARRED > EDITED
     * - If ADDED + REMOVED on same day with same URL: treat as EDITED (re-added), keep both kinds in kinds
     */
    fun collapseChanges(
        changes: List<ChangeItem>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<ChangeCard> {
        if (changes.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<String, MutableList<ChangeItem>>()
        for (item in changes) {
            val key = cardKey(item, zoneId)
            grouped.getOrPut(key) { mutableListOf() }.add(item)
        }

        val cards = mutableListOf<ChangeCard>()
        for ((key, items) in grouped) {
            val sortedItems = items.sortedBy { it.ts }
            val latest = sortedItems.last()
            val rawKinds = items.map { it.kind }.toSet()
            val entry = items.mapNotNull { it.entry }.lastOrNull()
            val name = entry?.name ?: latest.name
            val url = latest.url
            val sectionId = latest.sectionId

            val oldName = items.firstOrNull { it.kind == ChangeKind.RENAMED }?.detail?.takeIf { it.isNotBlank() }
            val oldUrl = items.firstOrNull { it.kind == ChangeKind.URL_CHANGED }?.detail?.takeIf { it.isNotBlank() }
            var oldSectionId = items.firstOrNull { it.kind == ChangeKind.MOVED }?.detail?.takeIf { it.isNotBlank() }
            val oldLine = items.firstOrNull { it.kind == ChangeKind.EDITED }?.detail?.takeIf { it.isNotBlank() }

            val hasAdded = ChangeKind.ADDED in rawKinds
            val hasRemoved = ChangeKind.REMOVED in rawKinds
            val addedItem = items.firstOrNull { it.kind == ChangeKind.ADDED }
            val removedItem = items.firstOrNull { it.kind == ChangeKind.REMOVED }

            val isReAdded = hasAdded && hasRemoved && addedItem != null && removedItem != null &&
                (addedItem.url == removedItem.url ||
                    (addedItem.url.isNotEmpty() && DatasetStore.normalizeEntryUrl(addedItem.url) == DatasetStore.normalizeEntryUrl(removedItem.url)))

            val (primaryKind, kinds) = if (isReAdded) {
                val rest = rawKinds - ChangeKind.ADDED - ChangeKind.REMOVED
                if (addedItem!!.sectionId != removedItem!!.sectionId) {
                    // Removed from one section and added to another: a move.
                    oldSectionId = oldSectionId ?: removedItem.sectionId
                    ChangeKind.MOVED to (rest + ChangeKind.MOVED)
                } else {
                    ChangeKind.EDITED to (rest + ChangeKind.EDITED)
                }
            } else {
                val primary = PRIMARY_KIND_PRIORITY.firstOrNull { it in rawKinds } ?: latest.kind
                primary to rawKinds
            }

            cards.add(
                ChangeCard(
                    key = key,
                    ts = latest.ts,
                    primaryKind = primaryKind,
                    kinds = kinds,
                    name = name,
                    url = url,
                    sectionId = sectionId,
                    entry = entry,
                    oldName = oldName,
                    oldUrl = oldUrl,
                    oldSectionId = oldSectionId,
                    oldLine = oldLine,
                )
            )
        }

        return cards.sortedByDescending { it.ts }
    }

    /**
     * Filters cards by scope: All, Following, Saved, Sections(set)
     */
    fun filterByScope(
        cards: List<ChangeCard>,
        scope: WhatsNewScope,
        follows: List<Follow> = emptyList(),
        savedIds: Set<String> = emptySet(),
        savedUrls: Set<String> = emptySet(),
        hierarchy: Map<String, Set<String>> = emptyMap(),
    ): List<ChangeCard> {
        return when (scope) {
            is WhatsNewScope.All -> cards
            is WhatsNewScope.Following -> {
                if (follows.isEmpty()) return emptyList()
                val expandedFollows = if (hierarchy.isEmpty()) {
                    follows
                } else {
                    follows.flatMap { f ->
                        if (f.headingId.isNotEmpty()) {
                            (hierarchy[f.headingId] ?: setOf(f.headingId)).map { hId ->
                                f.copy(headingId = hId)
                            }
                        } else {
                            listOf(f)
                        }
                    }
                }
                val tree = FollowTree(expandedFollows)

                cards.filter { card ->
                    val hId = card.entry?.headingId
                    if (hId.isNullOrEmpty()) {
                        tree.isSectionFollowed(card.sectionId)
                    } else {
                        tree.isSubsectionFollowed(card.sectionId, hId)
                    }
                }
            }
            is WhatsNewScope.Saved -> {
                cards.filter { card ->
                    card.entry?.id in savedIds ||
                        card.key.substringBefore(':') in savedIds ||
                        DatasetStore.normalizeEntryUrl(card.url) in savedUrls
                }
            }
            is WhatsNewScope.Sections -> {
                if (scope.sections.isEmpty()) cards else cards.filter { it.sectionId in scope.sections }
            }
        }
    }

    /**
     * Filters cards by type (empty = all)
     */
    fun filterByTypes(
        cards: List<ChangeCard>,
        types: Set<ChangeKind>,
    ): List<ChangeCard> {
        if (types.isEmpty()) return cards
        return cards.filter { card -> card.kinds.any { it in types } }
    }

    /**
     * Free-text filter for the What's new search: every whitespace-separated word must occur
     * (case-insensitive) in the name, old name, host of the url / old url, or the section title.
     */
    fun filterByText(
        cards: List<ChangeCard>,
        query: String,
        sectionTitles: Map<String, String> = emptyMap(),
    ): List<ChangeCard> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return cards
        return cards.filter { card ->
            val hay = buildString {
                append(card.name).append(' ')
                card.oldName?.let { append(it).append(' ') }
                append(extractHost(card.url)).append(' ')
                card.oldUrl?.let { append(extractHost(it)).append(' ') }
                append(sectionTitles[card.sectionId] ?: card.sectionId)
            }.lowercase()
            words.all { it in hay }
        }
    }

    /**
     * Counts per kind computed after scope filter, before type filter.
     */
    fun countsPerKind(cards: List<ChangeCard>): Map<ChangeKind, Int> {
        return ChangeKind.entries.associateWith { kind ->
            cards.count { kind in it.kinds }
        }
    }

    private val MIX_ORDER: List<ChangeKind> = listOf(
        ChangeKind.ADDED,
        ChangeKind.REMOVED,
        ChangeKind.STARRED,
        ChangeKind.UNSTARRED,
        ChangeKind.URL_CHANGED,
        ChangeKind.RENAMED,
        ChangeKind.MOVED,
        ChangeKind.EDITED,
    )

    /**
     * Up to [perKind] newest cards per primary kind, keeping only [kinds].
     */
    fun previewsPerKind(
        cards: List<ChangeCard>,
        kinds: Set<ChangeKind>,
        perKind: Int = 2,
    ): Map<ChangeKind, List<ChangeCard>> {
        if (perKind <= 0 || kinds.isEmpty()) return emptyMap()
        return cards
            .asSequence()
            .filter { it.primaryKind in kinds }
            .groupBy { it.primaryKind }
            .mapValues { (_, group) -> group.sortedByDescending { it.ts }.take(perKind) }
            .filterValues { it.isNotEmpty() }
    }

    /** Short comma-separated preview names for compact spotlight tiles on the hub. */
    fun spotlightPreviewText(cards: List<ChangeCard>): String =
        cards.take(2).joinToString(", ") { it.name }

    /**
     * Folds runs of >= [minRun] EDITED cards sharing `(sectionId, entry?.headingId)` into a single [FeedItem.EditFold]
     * at the position of the group's first card.
     */
    fun foldEdits(cards: List<ChangeCard>, minRun: Int = 3): List<FeedItem> {
        if (cards.isEmpty()) return emptyList()
        val editGroups = cards
            .filter { it.primaryKind == ChangeKind.EDITED }
            .groupBy { it.sectionId to it.entry?.headingId }
        val emitted = HashSet<Pair<String, String?>>()
        val result = ArrayList<FeedItem>(cards.size)
        for (card in cards) {
            if (card.primaryKind != ChangeKind.EDITED) {
                result.add(FeedItem.Single(card))
                continue
            }
            val groupKey = card.sectionId to card.entry?.headingId
            val group = editGroups[groupKey].orEmpty()
            if (group.size < minRun) {
                result.add(FeedItem.Single(card))
            } else if (emitted.add(groupKey)) {
                val (sectionId, headingId) = groupKey
                result.add(
                    FeedItem.EditFold(
                        key = "fold_${sectionId}_${headingId ?: ""}_${group.first().key}",
                        sectionId = sectionId,
                        headingId = headingId,
                        cards = group,
                    )
                )
            }
        }
        return result
    }

    /**
     * Proportions of each kind in fixed display order, omitting zero/negative counts.
     */
    fun mixSegments(counts: Map<ChangeKind, Int>): List<Pair<ChangeKind, Float>> {
        val active = MIX_ORDER.mapNotNull { kind ->
            val count = counts[kind] ?: 0
            if (count > 0) kind to count else null
        }
        val total = active.sumOf { it.second }
        if (total == 0) return emptyList()
        val totalFloat = total.toFloat()
        return active.map { (kind, count) -> kind to (count / totalFloat) }
    }

    /**
     * Group cards by day (sticky headers "Today · 12 changes", "Yesterday · 1 change", "Mon 18 Oct · 5 changes")
     */
    fun groupByDay(
        cards: List<ChangeCard>,
        nowSec: Long = System.currentTimeMillis() / 1000,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<DayGroup> {
        if (cards.isEmpty()) return emptyList()

        val groups = LinkedHashMap<String, MutableList<ChangeCard>>()
        for (card in cards) {
            val dateLabel = DateFormatters.formatDayHeader(card.ts, nowSec, zoneId)
            groups.getOrPut(dateLabel) { mutableListOf() }.add(card)
        }

        return groups.map { (dateLabel, dayCards) ->
            val count = dayCards.size
            val header = if (count == 1) "$dateLabel · 1 change" else "$dateLabel · $count changes"
            DayGroup(
                dayHeader = header,
                cards = dayCards.sortedByDescending { it.ts },
            )
        }
    }

    fun extractHost(url: String): String {
        return try {
            val cleanUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
                "https://$url"
            } else {
                url
            }
            val uri = URI(cleanUrl)
            uri.host?.removePrefix("www.").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun extractPath(url: String): String {
        return try {
            val cleanUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
                "https://$url"
            } else {
                url
            }
            val uri = URI(cleanUrl)
            val p = uri.path.orEmpty()
            val q = if (uri.query != null) "?${uri.query}" else ""
            (p + q).ifEmpty { "/" }
        } catch (_: Exception) {
            url
        }
    }

    fun formatUrlChange(oldUrl: String?, newUrl: String): String {
        if (oldUrl.isNullOrBlank()) {
            return extractHost(newUrl).ifEmpty { newUrl }
        }
        val oldHost = extractHost(oldUrl)
        val newHost = extractHost(newUrl)
        return if (oldHost.isNotEmpty() && newHost.isNotEmpty() && oldHost != newHost) {
            "$oldHost → $newHost"
        } else {
            val oldPath = extractPath(oldUrl)
            val newPath = extractPath(newUrl)
            "$oldPath → $newPath"
        }
    }
}
