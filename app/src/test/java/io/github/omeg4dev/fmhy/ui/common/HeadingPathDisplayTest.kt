package io.github.omeg4dev.fmhy.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class HeadingPathDisplayTest {
    @Test fun dropsSectionTitleRepeatedAsFirstHeading() {
        assertEquals(
            "Internet Tools › Password Managers",
            displayHeadingPath("Internet Tools › Internet Tools › Password Managers"),
        )
        assertEquals(
            listOf("Internet Tools", "Password Managers"),
            headingPathSegments("Internet Tools › Internet Tools › Password Managers"),
        )
    }

    @Test fun keepsNormalPath() {
        assertEquals("Gaming / Emulation › Download Games", displayHeadingPath("Gaming / Emulation › Download Games"))
    }

    @Test fun keepsSingleSegment() {
        assertEquals("Internet Tools", displayHeadingPath("Internet Tools"))
    }

    @Test fun duplicateIsCaseInsensitive() {
        assertEquals("Text Tools › Notes", displayHeadingPath("Text Tools › text tools › Notes"))
    }

    @Test fun acceptsAngleSeparator() {
        assertEquals(listOf("Privacy", "Adblocking"), headingPathSegments("Privacy > Privacy > Adblocking"))
    }

    @Test fun blankIsEmpty() {
        assertEquals("", displayHeadingPath(""))
        assertEquals(emptyList<String>(), headingPathSegments("  "))
    }

    @Test fun keepsSameTitleWhenNotAdjacent() {
        assertEquals("A › B › A", displayHeadingPath("A › B › A"))
    }
}
