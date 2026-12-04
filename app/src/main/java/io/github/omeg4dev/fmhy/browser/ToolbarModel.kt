package io.github.omeg4dev.fmhy.browser

/** Trailing action shown inside the address pill's smart slot, ordered by priority. */
enum class SmartSlot {
    STOP,
    DOWNLOAD,
    VIDEO,
}

/** Picks at most one trailing action for the address pill. */
fun smartSlot(
    isBlank: Boolean,
    isLoading: Boolean,
    hasDownload: Boolean,
    showVideo: Boolean,
): SmartSlot? = when {
    !isBlank && isLoading -> SmartSlot.STOP
    hasDownload -> SmartSlot.DOWNLOAD
    !isBlank && showVideo -> SmartSlot.VIDEO
    else -> null
}

/** Status dot overlaid on the bottom-end of the site badge. */
enum class SiteStatusDot {
    CHECK,
    STAR,
    ALERT,
    VT_CHECK,
}

/** Resolves the status dot for the unified site badge: FMHY status > insecure HTTP > VirusTotal check. */
fun siteStatusDot(
    kind: SiteBarKind?,
    insecureHttp: Boolean,
    vtChecked: Boolean,
): SiteStatusDot? {
    val fmhyDot = when (kind) {
        SiteBarKind.STARRED -> SiteStatusDot.STAR
        SiteBarKind.LISTED,
        SiteBarKind.DOMAIN_LISTED,
        SiteBarKind.FMHY_SITE,
        -> SiteStatusDot.CHECK
        SiteBarKind.POTENTIALLY_UNSAFE,
        SiteBarKind.UNSAFE,
        -> SiteStatusDot.ALERT
        SiteBarKind.NOT_ON_FMHY,
        null,
        -> null
    }
    if (fmhyDot != null) return fmhyDot
    if (insecureHttp) return SiteStatusDot.ALERT
    val vtAllowed = kind != SiteBarKind.FMHY_SITE && kind != SiteBarKind.UNSAFE
    return if (vtAllowed && vtChecked) SiteStatusDot.VT_CHECK else null
}

/** Returns the blocked count to display on the shield badge, or null when hidden. */
fun shieldBadgeCount(
    showBlockedCount: Boolean,
    blocked: Int,
    isLoading: Boolean,
): Int? = if (showBlockedCount && blocked > 0 && !isLoading) blocked else null

/** Formats the open-tab count inside the tabs switcher button. */
fun tabCountLabel(count: Int): String = if (count > 99) "99+" else count.toString()
