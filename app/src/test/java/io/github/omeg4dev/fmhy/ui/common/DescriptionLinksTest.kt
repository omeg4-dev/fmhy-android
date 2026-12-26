package io.github.omeg4dev.fmhy.ui.common

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import io.github.omeg4dev.fmhy.data.model.Link
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DescriptionLinksTest {

    private val mihonText = "Manga Reader / Extensions, 2, 3, 4 / Endorsed Forks, 2, 3, 4"
    private val mihonLinks = listOf(
        Link("Extensions", "ext1", 0), Link("2", "ext2", 0), Link("3", "ext3", 0), Link("4", "ext4", 0),
        Link("Endorsed Forks", "fork1", 0), Link("2", "fork2", 1), Link("3", "fork3", 1), Link("4", "fork4", 1),
        Link("Avoid Fakes", "fakes"), Link("GitHub", "gh"),
    )

    private fun render(text: String, links: List<Link>, opened: MutableList<String> = mutableListOf()): Pair<AnnotatedString, Map<String, InlineTextContent>> {
        val inline = mutableMapOf<String, InlineTextContent>()
        return descriptionWithLinks(AnnotatedString(text), links, Color.Red, inline) { opened.add(it) } to inline
    }

    private fun AnnotatedString.linked(): List<Pair<String, String>> = getLinkAnnotations(0, length)
        .map { text.substring(it.start, it.end) to (it.item as LinkAnnotation.Clickable).tag }

    @Test
    fun mihonNumbersOpenTheirOwnLink() {
        val opened = mutableListOf<String>()
        val (shown, _) = render(mihonText, mihonLinks, opened)
        assertEquals("The text itself must not change", mihonText, shown.text)
        assertEquals(
            listOf(
                "Extensions" to "ext1", "2" to "ext2", "3" to "ext3", "4" to "ext4",
                "Endorsed Forks" to "fork1", "2" to "fork2", "3" to "fork3", "4" to "fork4",
            ),
            shown.linked(),
        )
        val sixth = shown.getLinkAnnotations(0, shown.length)[5].item as LinkAnnotation.Clickable
        sixth.linkInteractionListener!!.onClick(sixth)
        assertEquals(listOf("fork2"), opened)
    }

    @Test
    fun labelThatAlsoAppearsEarlierLinksTheRightPlace() {
        val text = "Nano Banana 2 / Mobile Site / Mobile, 2"
        val ranges = descriptionLinkRanges(text, listOf(Link("Mobile", "m", 1), Link("2", "n", 1)))
        assertEquals(listOf(30..35, 38..38), ranges.map { it.first })
    }

    @Test
    fun missingLabelsAndOwnLinksAreLeftOut() {
        assertTrue(descriptionLinkRanges("Use Translator", listOf(Link("Guide", "g", 0), Link("Translator", "t", 1), Link("Translator", "t"))).isEmpty())
    }

    @Test
    fun linksKeepTheirPlaceNextToInlineCode() {
        val (shown, _) = render("Download / PW: `online-fix.me` / Use Translator", listOf(Link("Translator", "t", 0)))
        assertEquals(listOf("Translator" to "t"), shown.linked())
    }

    @Test
    fun linkedPlatformNameKeepsItsIconAndOpensTheLink() {
        val (shown, inline) = render("File Sync / Android, 2 / Linux", listOf(Link("Android", "a", 0), Link("2", "b", 0)))
        assertEquals(setOf("platformlink:12"), inline.keys)
        assertEquals(listOf("2" to "b"), shown.linked())
    }

    @Test
    fun sheetNamesNumbersAfterTheLinkBeforeThem() {
        assertEquals(
            listOf(
                "Extensions", "Extensions 2", "Extensions 3", "Extensions 4",
                "Endorsed Forks", "Endorsed Forks 2", "Endorsed Forks 3", "Endorsed Forks 4",
                "Avoid Fakes", "GitHub",
            ),
            extraLinkNames(mihonLinks),
        )
        assertEquals(listOf("Discord", "Link 2"), extraLinkNames(listOf(Link("Discord", "d"), Link("2", "x", 0))))
    }

    @Test
    fun websiteStyleDoesNotRepeatDescriptionLinks() {
        val segments = websiteSegments("Mihon", mihonText, emptyList(), mihonLinks, isSocial = { it.label == "GitHub" })
        assertEquals(
            listOf(
                WebSegment.Name("Mihon"),
                WebSegment.Separator(" - "),
                WebSegment.Description(mihonText),
                WebSegment.Separator(" / "),
                WebSegment.Link("Avoid Fakes", "fakes"),
                WebSegment.Separator(" "),
                WebSegment.Social(9, "GitHub", "gh"),
            ),
            segments,
        )
    }
}
