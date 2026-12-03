package com.yusufmawj.backgroundmedia.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    @Test fun defaultStateIsIdleAndSafe() {
        val s = PlaybackState()
        assertEquals(PlaybackStatus.IDLE, s.status)
        assertFalse(s.isPlaying)
        assertFalse(s.controls.canSeek)
        assertTrue(s.backgroundPlaybackEnabled)
    }

    @Test fun mediaItemIdDefaultsToUrl() {
        assertEquals("https://x.com/a.mp3", MediaItemModel("https://x.com/a.mp3").id)
    }
}
