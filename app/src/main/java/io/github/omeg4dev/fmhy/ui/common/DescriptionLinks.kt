package io.github.omeg4dev.fmhy.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import io.github.omeg4dev.fmhy.data.model.Link

/** The extra links shown on their own (chips, icons); the others are already in the description text ([Link.desc]). */
fun List<Link>.withoutDescriptionLinks(): List<Link> = filter { it.desc == null }

/** Where the links inside a description sit in [text]. A label that is not there (or overlaps the last one) is left out. */
fun descriptionLinkRanges(text: String, links: List<Link>): List<Pair<IntRange, Link>> = links
    .mapNotNull { link ->
        val occurrence = link.desc ?: return@mapNotNull null
        if (link.label.isEmpty()) return@mapNotNull null
        var start = -1
        repeat(occurrence + 1) {
            start = text.indexOf(link.label, start + 1)
            if (start == -1) return@mapNotNull null
        }
        (start until start + link.label.length) to link
    }
    .sortedBy { it.first.first }
    .fold(mutableListOf()) { kept, next ->
        if (kept.isEmpty() || next.first.first > kept.last().first.last) kept.add(next)
        kept
    }

/**
 * Names for the long-press sheet, one per link of [links]. A number inside the description takes the name of the link
 * before it: "Extensions", "Extensions 2", "Extensions 3". With no name before it, it is "Link 2".
 */
fun extraLinkNames(links: List<Link>): List<String> {
    var base = "Link"
    return links.map { link ->
        when {
            link.desc == null -> link.label
            link.label.all { it.isDigit() } -> "$base ${link.label}"
            else -> link.label.also { base = it }
        }
    }
}

/**
 * [description] with its links tappable and platform names as icons. [inlineContent] receives the icons it adds;
 * the plain "platform:NAME" icons are the caller's.
 */
internal fun descriptionWithLinks(
    description: AnnotatedString,
    links: List<Link>,
    linkColor: Color,
    inlineContent: MutableMap<String, InlineTextContent>,
    onOpenUrl: (String) -> Unit,
): AnnotatedString {
    // Before the inline code styling, which moves the text.
    val linked = buildAnnotatedString {
        append(description)
        for ((range, link) in descriptionLinkRanges(description.text, links)) {
            addLink(
                LinkAnnotation.Clickable(
                    tag = link.url,
                    styles = TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)),
                    linkInteractionListener = { onOpenUrl(link.url) },
                ),
                range.first,
                range.last + 1,
            )
        }
    }.withInlineCode(linkColor)

    return buildAnnotatedString {
        var cursor = 0
        for ((range, platform, word) in findPlatformSpans(linked.text)) {
            if (range.first > cursor) append(linked.subSequence(cursor, range.first))
            val url = linked.getLinkAnnotations(range.first, range.last + 1)
                .firstNotNullOfOrNull { (it.item as? LinkAnnotation.Clickable)?.tag }
            if (url == null) {
                appendInlineContent("platform:${platform.name}", alternateText = inlineAltText(word, "Platform"))
            } else {
                val key = "platformlink:${range.first}"
                inlineContent[key] = platformLinkIcon(platform, linkColor) { onOpenUrl(url) }
                appendInlineContent(key, alternateText = inlineAltText(word, "Link"))
            }
            cursor = range.last + 1
        }
        if (cursor < linked.length) append(linked.subSequence(cursor, linked.length))
    }
}

/** A linked platform name ("Android, 2"): the icon opens the link. */
private fun platformLinkIcon(platform: Platform, tint: Color, onClick: () -> Unit) = InlineTextContent(
    Placeholder(1.15.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(platform.icon),
            contentDescription = platform.word,
            tint = tint,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
