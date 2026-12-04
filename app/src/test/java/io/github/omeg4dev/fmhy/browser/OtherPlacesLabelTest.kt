package io.github.omeg4dev.fmhy.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class OtherPlacesLabelTest {
    @Test
    fun singular() = assertEquals("Also in 1 more place", otherPlacesLabel(1))

    @Test
    fun plural() = assertEquals("Also in 7 more places", otherPlacesLabel(7))
}
