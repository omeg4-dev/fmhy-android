package io.github.omeg4dev.fmhy.browser

import io.github.omeg4dev.fmhy.browser.download.HopFlag
import io.github.omeg4dev.fmhy.browser.download.RedirectWarningText
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class LookalikeTextTest {

    private fun entry(url: String) = Entry(
        id = url, num = 1, sectionId = "sec", headingId = null, ord = 1,
        name = "Fluxer", url = url, originalUrl = null, description = "", tags = emptyList(),
        headingPath = "Social", tier = Tier.NORMAL, isInlineMore = false, isBase64 = false,
        mirrors = emptyList(), extraLinks = emptyList(), firstSeen = 0L, lastChanged = 0L, starredAt = null,
    )

    @Test
    fun lineNamesTheListedHost() {
        assertEquals("Name looks like a listed site: fluxer.app", LookalikeText.line("fluxer.app"))
    }

    @Test
    fun lineWithoutHostSaysSiteFmhyLists() {
        assertEquals("Name looks like a site FMHY lists", LookalikeText.line(null))
        assertEquals("Name looks like a site FMHY lists", LookalikeText.line("  "))
    }

    @Test
    fun hostOfTakesTheFirstEntryHostWithoutWww() {
        assertEquals("fluxer.app", LookalikeText.hostOf(listOf(entry("https://www.fluxer.app/"), entry("https://x.org"))))
        assertNull(LookalikeText.hostOf(emptyList()))
        assertNull(LookalikeText.hostOf(null))
    }

    @Test
    fun redirectSentenceNamesTheListedHost() {
        val flag = HopFlag("fluxer.com", "https://fluxer.com/a.exe", WarningReason.LOOKALIKE, listOf(entry("https://fluxer.app")))
        assertEquals(
            "The download was redirected from legit.com to fluxer.com. Name looks like a listed site: fluxer.app.",
            RedirectWarningText.sentence("legit.com", flag),
        )
    }

    @Test
    fun noFakeClaimInAnyLookalikeText() {
        val texts = listOf(LookalikeText.line(null), LookalikeText.line("fluxer.app"))
        texts.forEach { assertFalse(it, it.contains("fake", ignoreCase = true)) }
    }
}
