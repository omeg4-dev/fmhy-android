package io.github.omeg4dev.fmhy.ui.whatsnew

import io.github.omeg4dev.fmhy.data.model.ChangeKind
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.model.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewDigestTest {

    private fun makeEntry(
        id: String,
        sectionId: String = "video",
        headingId: String? = "h1",
    ): Entry = Entry(
        id = id,
        num = 1,
        sectionId = sectionId,
        headingId = headingId,
        ord = 0,
        name = "Site $id",
        url = "https://example.com/$id",
        originalUrl = null,
        description = "Desc $id",
        tags = emptyList(),
        headingPath = "Video › Streaming",
        tier = Tier.NORMAL,
        isInlineMore = false,
        isBase64 = false,
        mirrors = emptyList(),
        extraLinks = emptyList(),
        firstSeen = 1000L,
        lastChanged = 1000L,
        starredAt = null,
    )

    private fun makeCard(
        key: String,
        ts: Long,
        kind: ChangeKind,
        sectionId: String = "video",
        headingId: String? = "h1",
        withEntry: Boolean = headingId != null,
    ): ChangeCard = ChangeCard(
        key = key,
        ts = ts,
        primaryKind = kind,
        kinds = setOf(kind),
        name = "Name $key",
        url = "https://example.com/$key",
        sectionId = sectionId,
        entry = if (withEntry) makeEntry(key, sectionId, headingId) else null,
        oldName = null,
        oldUrl = null,
        oldSectionId = null,
        oldLine = null,
    )

    @Test
    fun previewsPerKindLimitsFiltersAndSortsNewestFirst() {
        val cards = listOf(
            makeCard("a1", ts = 100L, kind = ChangeKind.ADDED),
            makeCard("a2", ts = 300L, kind = ChangeKind.ADDED),
            makeCard("a3", ts = 200L, kind = ChangeKind.ADDED),
            makeCard("r1", ts = 150L, kind = ChangeKind.REMOVED),
            makeCard("e1", ts = 500L, kind = ChangeKind.EDITED),
        )
        val result = WhatsNewGrouping.previewsPerKind(
            cards = cards,
            kinds = setOf(ChangeKind.ADDED, ChangeKind.STARRED, ChangeKind.REMOVED),
            perKind = 2,
        )

        assertEquals(setOf(ChangeKind.ADDED, ChangeKind.REMOVED), result.keys)
        assertFalse(ChangeKind.STARRED in result)
        assertFalse(ChangeKind.EDITED in result)
        assertEquals(listOf("a2", "a3"), result[ChangeKind.ADDED]?.map { it.key })
        assertEquals(listOf("r1"), result[ChangeKind.REMOVED]?.map { it.key })
    }

    @Test
    fun foldEditsKeepsTwoAsSingleAndFoldsThreeAtFirstPosition() {
        val twoEdits = listOf(
            makeCard("e1", ts = 10L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h1"),
            makeCard("e2", ts = 9L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h1"),
        )
        val smallResult = WhatsNewGrouping.foldEdits(twoEdits, minRun = 3)
        assertEquals(2, smallResult.size)
        assertTrue(smallResult.all { it is FeedItem.Single })

        val e1 = makeCard("e1", ts = 20L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h1")
        val a1 = makeCard("a1", ts = 19L, kind = ChangeKind.ADDED, sectionId = "video", headingId = "h1")
        val e2 = makeCard("e2", ts = 18L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h1")
        val r1 = makeCard("r1", ts = 17L, kind = ChangeKind.REMOVED, sectionId = "audio", headingId = "h2")
        val e3 = makeCard("e3", ts = 16L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h1")

        val folded = WhatsNewGrouping.foldEdits(listOf(a1, e1, r1, e2, e3), minRun = 3)
        assertEquals(3, folded.size)
        assertEquals(FeedItem.Single(a1), folded[0])
        val fold = folded[1] as FeedItem.EditFold
        assertEquals("fold_video_h1_e1", fold.key)
        assertEquals("video", fold.sectionId)
        assertEquals("h1", fold.headingId)
        assertEquals(listOf(e1, e2, e3), fold.cards)
        assertEquals(FeedItem.Single(r1), folded[2])
    }

    @Test
    fun foldEditsDoesNotMergeDifferentHeadingsOrSections() {
        val h1a = makeCard("h1a", ts = 10L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h1")
        val h1b = makeCard("h1b", ts = 9L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h1")
        val h2a = makeCard("h2a", ts = 8L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h2")
        val h2b = makeCard("h2b", ts = 7L, kind = ChangeKind.EDITED, sectionId = "video", headingId = "h2")
        val otherSec = makeCard("s2", ts = 6L, kind = ChangeKind.EDITED, sectionId = "audio", headingId = "h1")

        val items = WhatsNewGrouping.foldEdits(listOf(h1a, h1b, h2a, h2b, otherSec), minRun = 3)
        assertEquals(5, items.size)
        assertTrue(items.all { it is FeedItem.Single })
    }

    @Test
    fun foldEditsHandlesMixedSectionsWithSeparateFoldsAndNullHeading() {
        val n1 = makeCard("n1", ts = 30L, kind = ChangeKind.EDITED, sectionId = "video", headingId = null, withEntry = false)
        val n2 = makeCard("n2", ts = 29L, kind = ChangeKind.EDITED, sectionId = "video", headingId = null, withEntry = false)
        val n3 = makeCard("n3", ts = 28L, kind = ChangeKind.EDITED, sectionId = "video", headingId = null, withEntry = false)
        val a1 = makeCard("a1", ts = 27L, kind = ChangeKind.EDITED, sectionId = "audio", headingId = "ha")
        val a2 = makeCard("a2", ts = 26L, kind = ChangeKind.EDITED, sectionId = "audio", headingId = "ha")
        val a3 = makeCard("a3", ts = 25L, kind = ChangeKind.EDITED, sectionId = "audio", headingId = "ha")

        val items = WhatsNewGrouping.foldEdits(listOf(n1, a1, n2, a2, n3, a3), minRun = 3)
        assertEquals(2, items.size)
        val firstFold = items[0] as FeedItem.EditFold
        val secondFold = items[1] as FeedItem.EditFold
        assertEquals("fold_video__n1", firstFold.key)
        assertEquals(listOf(n1, n2, n3), firstFold.cards)
        assertEquals("fold_audio_ha_a1", secondFold.key)
        assertEquals(listOf(a1, a2, a3), secondFold.cards)
    }

    @Test
    fun mixSegmentsUsesFixedOrderDropsZeroAndSumsToOne() {
        assertTrue(WhatsNewGrouping.mixSegments(emptyMap()).isEmpty())
        assertTrue(
            WhatsNewGrouping.mixSegments(
                mapOf(ChangeKind.ADDED to 0, ChangeKind.EDITED to -1)
            ).isEmpty()
        )

        val counts = mapOf(
            ChangeKind.EDITED to 5,
            ChangeKind.ADDED to 2,
            ChangeKind.REMOVED to 0,
            ChangeKind.STARRED to 1,
            ChangeKind.MOVED to 2,
        )
        val segments = WhatsNewGrouping.mixSegments(counts)
        assertEquals(
            listOf(ChangeKind.ADDED, ChangeKind.STARRED, ChangeKind.MOVED, ChangeKind.EDITED),
            segments.map { it.first },
        )
        assertEquals(1.0f, segments.sumOf { it.second.toDouble() }.toFloat(), 1e-4f)
        assertEquals(0.2f, segments[0].second, 1e-4f)
        assertEquals(0.1f, segments[1].second, 1e-4f)
        assertEquals(0.2f, segments[2].second, 1e-4f)
        assertEquals(0.5f, segments[3].second, 1e-4f)
    }

    @Test
    fun spotlightPreviewTextJoinsAtMostTwoNames() {
        assertEquals("", WhatsNewGrouping.spotlightPreviewText(emptyList()))
        assertEquals("Name a1", WhatsNewGrouping.spotlightPreviewText(listOf(makeCard("a1", 10L, ChangeKind.ADDED))))
        val two = listOf(
            makeCard("a1", 20L, ChangeKind.ADDED),
            makeCard("a2", 15L, ChangeKind.ADDED),
            makeCard("a3", 10L, ChangeKind.ADDED),
        )
        assertEquals("Name a1, Name a2", WhatsNewGrouping.spotlightPreviewText(two))
    }
}
