package io.github.omeg4dev.fmhy.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchSnowTest {
    @Test
    fun armedOnceIsConsumedOnce() {
        LaunchSnow.consume()
        assertFalse(LaunchSnow.consume())
        LaunchSnow.arm()
        assertTrue(LaunchSnow.consume())
        assertFalse(LaunchSnow.consume())
    }

    @Test
    fun armingTwiceStillPlaysOnce() {
        LaunchSnow.arm()
        LaunchSnow.arm()
        assertTrue(LaunchSnow.consume())
        assertFalse(LaunchSnow.consume())
    }
}
