package io.github.omeg4dev.fmhy.ui.home.blocks

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omeg4dev.fmhy.theme.Typography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsBlockStyleTest {

    @Test
    fun descriptionLineHeightIsTighterThanDefaultBodyMedium() {
        assertTrue(SectionDescriptionLineHeight > Typography.bodyMedium.fontSize)
        assertTrue(SectionDescriptionLineHeight < Typography.bodyMedium.lineHeight)
        assertEquals(17.sp, SectionDescriptionLineHeight)
    }

    @Test
    fun sectionRowVerticalGapsArePositive() {
        assertEquals(2.dp, SectionDescriptionTopGap)
        assertEquals(4.dp, SectionCountTopGap)
    }
}
