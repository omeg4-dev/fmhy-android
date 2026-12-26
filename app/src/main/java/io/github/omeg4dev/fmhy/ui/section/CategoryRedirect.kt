package io.github.omeg4dev.fmhy.ui.section

import androidx.navigation3.runtime.NavKey
import io.github.omeg4dev.fmhy.CategoryNavKey
import io.github.omeg4dev.fmhy.SectionNavKey
import io.github.omeg4dev.fmhy.data.SectionLayout
import io.github.omeg4dev.fmhy.data.link.CrossLinks
import io.github.omeg4dev.fmhy.data.link.LinkTarget
import io.github.omeg4dev.fmhy.ui.common.sectionDisplayTitle

/** Where a category that is only a link to another FMHY page leads. */
data class CategoryRedirect(
    val url: String,
    val target: LinkTarget?,        // null: not a page the dataset contains
    val sectionTitle: String?,      // name the app shows for the target section
    val headingTitle: String?,      // plain title of the target heading, null for a whole section
    val categoryHeadingId: String?, // category page to open, null for a whole section
)

fun categoryRedirect(category: Category, crossLinks: CrossLinks?): CategoryRedirect? {
    if (category.entryCount != 0) return null
    val url = CrossLinks.splitLinkTitle(category.heading.title).second ?: return null
    val target = crossLinks?.resolve(url) ?: return CategoryRedirect(
        url = url,
        target = null,
        sectionTitle = null,
        headingTitle = null,
        categoryHeadingId = null,
    )
    return CategoryRedirect(
        url = url,
        target = target,
        sectionTitle = sectionDisplayTitle(
            target.sectionId,
            crossLinks.sectionTitle(target.sectionId) ?: target.sectionId,
        ),
        headingTitle = crossLinks.headingTitle(target),
        categoryHeadingId = crossLinks.owningCategory(target)?.id,
    )
}

val CategoryRedirect.longLabel: String
    get() = when {
        target == null || sectionTitle == null -> "Redirect"
        headingTitle != null -> "Opens $sectionTitle \u203A $headingTitle"
        else -> "Opens $sectionTitle"
    }

val CategoryRedirect.shortLabel: String
    get() = if (target == null || sectionTitle == null) "Redirect" else "\u2192 $sectionTitle"

fun CategoryRedirect.navKey(layout: SectionLayout): NavKey? {
    val resolved = target ?: return null
    if (categoryHeadingId == null) return SectionNavKey(resolved.sectionId)
    return when (layout) {
        // In Categories mode a SectionNavKey with an anchor also pushes the target section list onto the back stack.
        SectionLayout.CATEGORIES -> CategoryNavKey(
            sectionId = resolved.sectionId,
            categoryHeadingId = categoryHeadingId,
            focusHeadingId = resolved.headingId,
        )
        SectionLayout.CONTINUOUS -> SectionNavKey(
            sectionId = resolved.sectionId,
            anchor = resolved.headingId,
        )
    }
}
