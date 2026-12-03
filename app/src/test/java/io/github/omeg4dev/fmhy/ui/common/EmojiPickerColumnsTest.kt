package io.github.omeg4dev.fmhy.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiPickerColumnsTest {

    @Test
    fun cellNeverWiderThanEmojiBitmap() {
        // Phone measured 2026-12-03: 1080 px wide, 420 dpi, font scale 0.85 -> ~89 px bitmaps.
        val width = 1038
        for (bitmap in listOf(60, 89, 105, 130, 200)) {
            val columns = emojiPickerColumns(width, bitmap)
            assertTrue("bitmap $bitmap: cell ${width / columns} px", width.toDouble() / columns <= bitmap.toDouble())
            assertTrue("bitmap $bitmap: one column fewer would upscale", width.toDouble() / (columns - 1) > bitmap.toDouble() || columns == 1)
        }
    }

    @Test
    fun phoneCaseGivesTwelveColumns() {
        assertEquals(12, emojiPickerColumns(availableWidthPx = 1038, emojiBitmapPx = 89))
    }

    @Test
    fun degenerateInputsGiveAtLeastOneColumn() {
        assertEquals(1, emojiPickerColumns(availableWidthPx = 0, emojiBitmapPx = 89))
        assertEquals(1, emojiPickerColumns(availableWidthPx = 500, emojiBitmapPx = 0))
    }
}
