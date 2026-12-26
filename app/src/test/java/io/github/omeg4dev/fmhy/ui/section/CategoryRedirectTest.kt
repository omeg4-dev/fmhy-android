package io.github.omeg4dev.fmhy.ui.section

import io.github.omeg4dev.fmhy.CategoryNavKey
import io.github.omeg4dev.fmhy.SectionNavKey
import io.github.omeg4dev.fmhy.data.SectionLayout
import io.github.omeg4dev.fmhy.data.link.CrossLinks
import io.github.omeg4dev.fmhy.data.model.Heading
import io.github.omeg4dev.fmhy.ui.common.SectionNamePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryRedirectTest {

    private fun category(title: String, entryCount: Int = 0): Category = Category(
        heading = Heading(
            id = "ai/redirect",
            sectionId = "ai",
            parentId = null,
            level = 1,
            title = title,
            anchor = "redirect",
            ord = 0,
        ),
        items = emptyList(),
        entryCount = entryCount,
        subHeadings = emptyList(),
    )

    private val aiTools = Heading(
        id = "developer-tools/ai-tools",
        sectionId = "developer-tools",
        parentId = null,
        level = 1,
        title = "AI Tools",
        anchor = "ai-tools",
        ord = 0,
    )
    private val hardwareTools = Heading(
        id = "system-tools/hardware-tools",
        sectionId = "system-tools",
        parentId = null,
        level = 1,
        title = "Hardware Tools",
        anchor = "hardware-tools",
        ord = 0,
    )
    private val systemAudio = Heading(
        id = "system-tools/system-audio",
        sectionId = "system-tools",
        parentId = hardwareTools.id,
        level = 2,
        title = "System Audio",
        anchor = "system-audio",
        ord = 1,
    )
    private val gamingHeading = Heading(
        id = "gaming-tools/overlays",
        sectionId = "gaming-tools",
        parentId = null,
        level = 1,
        title = "Overlays",
        anchor = "overlays",
        ord = 0,
    )

    private val crossLinks = CrossLinks(
        headings = listOf(aiTools, hardwareTools, systemAudio, gamingHeading),
        sectionTitles = mapOf(
            "developer-tools" to "Dev Tools",
            "system-tools" to "System Tools",
            "gaming-tools" to "Game Tools",
        ),
    )

    @Test
    fun targetWithCategoryFormatsLabelsAndNavKeys() {
        val cat = category("[AI Coding Tools](https://www.reddit.com/r/FREEMEDIAHECKYEAH/wiki/dev-tools#wiki_.25BA_ai_tools)")
        val redirect = categoryRedirect(cat, crossLinks)
        assertNotNull(redirect)
        redirect!!

        assertEquals("Opens Developer Tools \u203A AI Tools", redirect.longLabel)
        assertEquals("\u2192 Developer Tools", redirect.shortLabel)
        assertEquals(
            CategoryNavKey(
                sectionId = "developer-tools",
                categoryHeadingId = "developer-tools/ai-tools",
                focusHeadingId = "developer-tools/ai-tools",
            ),
            redirect.navKey(SectionLayout.CATEGORIES),
        )
        assertEquals(
            SectionNavKey(
                sectionId = "developer-tools",
                anchor = "developer-tools/ai-tools",
            ),
            redirect.navKey(SectionLayout.CONTINUOUS),
        )

        val prev = SectionNamePrefs.websiteNames
        try {
            SectionNamePrefs.websiteNames = false
            val wikiRedirect = categoryRedirect(cat, crossLinks)!!
            assertEquals("Opens Dev Tools \u203A AI Tools", wikiRedirect.longLabel)
            assertEquals("\u2192 Dev Tools", wikiRedirect.shortLabel)
        } finally {
            SectionNamePrefs.websiteNames = prev
        }
    }

    @Test
    fun level2TargetNamesSubHeadingAndOpensOwningCategory() {
        val cat = category("[System Audio](https://www.reddit.com/r/FREEMEDIAHECKYEAH/wiki/system-tools#wiki_.25B7_system_audio)")
        val redirect = categoryRedirect(cat, crossLinks)
        assertNotNull(redirect)
        redirect!!

        assertEquals("Opens System Tools \u203A System Audio", redirect.longLabel)
        assertEquals("\u2192 System Tools", redirect.shortLabel)
        assertEquals(
            CategoryNavKey(
                sectionId = "system-tools",
                categoryHeadingId = hardwareTools.id,
                focusHeadingId = systemAudio.id,
            ),
            redirect.navKey(SectionLayout.CATEGORIES),
        )
        assertEquals(
            SectionNavKey(
                sectionId = "system-tools",
                anchor = systemAudio.id,
            ),
            redirect.navKey(SectionLayout.CONTINUOUS),
        )
    }

    @Test
    fun wholeSectionTargetAndUnresolvedAnchorUseSectionNavKeyWithoutAnchor() {
        val wholeCat = category("[Gaming Tools](https://www.reddit.com/r/FREEMEDIAHECKYEAH/wiki/game-tools)")
        val wholeRedirect = categoryRedirect(wholeCat, crossLinks)!!

        assertEquals("Opens Gaming Tools", wholeRedirect.longLabel)
        assertEquals("\u2192 Gaming Tools", wholeRedirect.shortLabel)
        assertEquals(SectionNavKey("gaming-tools"), wholeRedirect.navKey(SectionLayout.CATEGORIES))
        assertEquals(SectionNavKey("gaming-tools"), wholeRedirect.navKey(SectionLayout.CONTINUOUS))

        val missingAnchorCat = category("[Gaming Tools](https://fmhy.net/gaming-tools#missing)")
        val missingAnchorRedirect = categoryRedirect(missingAnchorCat, crossLinks)!!

        assertEquals("Opens Gaming Tools", missingAnchorRedirect.longLabel)
        assertEquals("\u2192 Gaming Tools", missingAnchorRedirect.shortLabel)
        assertEquals(SectionNavKey("gaming-tools"), missingAnchorRedirect.navKey(SectionLayout.CATEGORIES))
        assertEquals(SectionNavKey("gaming-tools"), missingAnchorRedirect.navKey(SectionLayout.CONTINUOUS))
    }

    @Test
    fun unknownTargetAndNullCrossLinksFallbackToRedirectAndNullNavKey() {
        val unknownCat = category("[External](https://example.com/tools)")
        val unknownRedirect = categoryRedirect(unknownCat, crossLinks)!!

        assertEquals("Redirect", unknownRedirect.longLabel)
        assertEquals("Redirect", unknownRedirect.shortLabel)
        assertNull(unknownRedirect.navKey(SectionLayout.CATEGORIES))
        assertNull(unknownRedirect.navKey(SectionLayout.CONTINUOUS))

        val linkCat = category("[AI Coding Tools](https://www.reddit.com/r/FREEMEDIAHECKYEAH/wiki/dev-tools#wiki_.25BA_ai_tools)")
        val pendingRedirect = categoryRedirect(linkCat, null)!!

        assertEquals("Redirect", pendingRedirect.longLabel)
        assertEquals("Redirect", pendingRedirect.shortLabel)
        assertNull(pendingRedirect.navKey(SectionLayout.CATEGORIES))
        assertNull(pendingRedirect.navKey(SectionLayout.CONTINUOUS))
    }

    @Test
    fun normalCategoryAndLinkedTitleWithEntriesReturnNull() {
        assertNull(categoryRedirect(category("Streaming Sites", entryCount = 0), crossLinks))
        assertNull(categoryRedirect(category("Streaming Sites", entryCount = 5), crossLinks))
        assertNull(
            categoryRedirect(
                category(
                    "[AI Coding Tools](https://www.reddit.com/r/FREEMEDIAHECKYEAH/wiki/dev-tools#wiki_.25BA_ai_tools)",
                    entryCount = 3,
                ),
                crossLinks,
            )
        )
    }
}
