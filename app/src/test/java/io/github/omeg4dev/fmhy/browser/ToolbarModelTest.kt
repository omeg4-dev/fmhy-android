package io.github.omeg4dev.fmhy.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolbarModelTest {

    @Test
    fun `blank tab suppresses stop and video but keeps download ring`() {
        assertNull(smartSlot(isBlank = true, isLoading = false, hasDownload = false, showVideo = false))
        assertNull(smartSlot(isBlank = true, isLoading = true, hasDownload = false, showVideo = true))
        assertEquals(
            SmartSlot.DOWNLOAD,
            smartSlot(isBlank = true, isLoading = true, hasDownload = true, showVideo = true),
        )
    }

    @Test
    fun `private blank tab suppresses stop and video and allows download ring`() {
        assertNull(smartSlot(isBlank = true, isLoading = true, hasDownload = false, showVideo = false))
        assertEquals(
            SmartSlot.DOWNLOAD,
            smartSlot(isBlank = true, isLoading = false, hasDownload = true, showVideo = false),
        )
    }

    @Test
    fun `loading state prefers stop and hides shield count`() {
        assertEquals(
            SmartSlot.STOP,
            smartSlot(isBlank = false, isLoading = true, hasDownload = true, showVideo = true),
        )
        assertNull(shieldBadgeCount(showBlockedCount = true, blocked = 12, isLoading = true))
    }

    @Test
    fun `download state beats video when not loading`() {
        assertEquals(
            SmartSlot.DOWNLOAD,
            smartSlot(isBlank = false, isLoading = false, hasDownload = true, showVideo = true),
        )
        assertEquals(
            SmartSlot.VIDEO,
            smartSlot(isBlank = false, isLoading = false, hasDownload = false, showVideo = true),
        )
        assertNull(smartSlot(isBlank = false, isLoading = false, hasDownload = false, showVideo = false))
    }

    @Test
    fun `secure listed state shows check dot and shield count`() {
        assertEquals(
            SiteStatusDot.CHECK,
            siteStatusDot(SiteBarKind.LISTED, insecureHttp = false, vtChecked = false),
        )
        assertEquals(12, shieldBadgeCount(showBlockedCount = true, blocked = 12, isLoading = false))
    }

    @Test
    fun `http state shows alert dot when no fmhy dot and beats vt check`() {
        assertEquals(
            SiteStatusDot.ALERT,
            siteStatusDot(null, insecureHttp = true, vtChecked = false),
        )
        assertEquals(
            SiteStatusDot.ALERT,
            siteStatusDot(SiteBarKind.NOT_ON_FMHY, insecureHttp = true, vtChecked = true),
        )
    }

    @Test
    fun `vpn secure unflagged state shows vt check only when checked`() {
        assertNull(siteStatusDot(null, insecureHttp = false, vtChecked = false))
        assertEquals(
            SiteStatusDot.VT_CHECK,
            siteStatusDot(null, insecureHttp = false, vtChecked = true),
        )
        assertEquals(
            SiteStatusDot.VT_CHECK,
            siteStatusDot(SiteBarKind.NOT_ON_FMHY, insecureHttp = false, vtChecked = true),
        )
        assertNull(siteStatusDot(SiteBarKind.NOT_ON_FMHY, insecureHttp = false, vtChecked = false))
    }

    @Test
    fun `every site bar kind maps to expected dot and wins over http and vt`() {
        val expected = mapOf(
            SiteBarKind.STARRED to SiteStatusDot.STAR,
            SiteBarKind.LISTED to SiteStatusDot.CHECK,
            SiteBarKind.DOMAIN_LISTED to SiteStatusDot.CHECK,
            SiteBarKind.FMHY_SITE to SiteStatusDot.CHECK,
            SiteBarKind.NOT_ON_FMHY to null,
            SiteBarKind.POTENTIALLY_UNSAFE to SiteStatusDot.ALERT,
            SiteBarKind.UNSAFE to SiteStatusDot.ALERT,
        )
        for (kind in SiteBarKind.entries) {
            assertEquals(expected[kind], siteStatusDot(kind, insecureHttp = false, vtChecked = false))
            if (kind != SiteBarKind.NOT_ON_FMHY) {
                assertEquals(expected[kind], siteStatusDot(kind, insecureHttp = true, vtChecked = true))
            }
        }
        // FMHY_SITE and UNSAFE never fall back to VT check.
        assertEquals(SiteStatusDot.CHECK, siteStatusDot(SiteBarKind.FMHY_SITE, insecureHttp = false, vtChecked = true))
        assertEquals(SiteStatusDot.ALERT, siteStatusDot(SiteBarKind.UNSAFE, insecureHttp = false, vtChecked = true))
    }

    @Test
    fun `shield badge count hides when disabled or zero`() {
        assertNull(shieldBadgeCount(showBlockedCount = false, blocked = 12, isLoading = false))
        assertNull(shieldBadgeCount(showBlockedCount = true, blocked = 0, isLoading = false))
        assertEquals(1, shieldBadgeCount(showBlockedCount = true, blocked = 1, isLoading = false))
    }

    @Test
    fun `tab count label caps at 99 plus`() {
        assertEquals("0", tabCountLabel(0))
        assertEquals("1", tabCountLabel(1))
        assertEquals("3", tabCountLabel(3))
        assertEquals("99", tabCountLabel(99))
        assertEquals("99+", tabCountLabel(100))
        assertEquals("99+", tabCountLabel(250))
    }
}
