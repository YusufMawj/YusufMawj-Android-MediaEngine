package com.yusufmawj.backgroundmedia.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusMappingTest {
    @Test fun idleEndedBuffering() {
        assertEquals(PlaybackStatus.IDLE, StatusMapping.status(StatusMapping.STATE_IDLE, true, false))
        assertEquals(PlaybackStatus.ENDED, StatusMapping.status(StatusMapping.STATE_ENDED, true, false))
        assertEquals(PlaybackStatus.BUFFERING, StatusMapping.status(StatusMapping.STATE_BUFFERING, true, false))
    }

    @Test fun readyDependsOnPlayWhenReady() {
        assertEquals(PlaybackStatus.PLAYING, StatusMapping.status(StatusMapping.STATE_READY, true, false))
        assertEquals(PlaybackStatus.PAUSED, StatusMapping.status(StatusMapping.STATE_READY, false, false))
    }

    @Test fun errorWins() {
        assertEquals(PlaybackStatus.ERROR, StatusMapping.status(StatusMapping.STATE_READY, true, true))
    }

    @Test fun pauseReasons() {
        assertEquals(PauseReason.NONE, StatusMapping.pauseReason(true, StatusMapping.REASON_USER_REQUEST))
        assertEquals(PauseReason.USER, StatusMapping.pauseReason(false, StatusMapping.REASON_USER_REQUEST))
        assertEquals(PauseReason.AUDIO_FOCUS_LOSS, StatusMapping.pauseReason(false, StatusMapping.REASON_AUDIO_FOCUS_LOSS))
        assertEquals(PauseReason.AUDIO_BECOMING_NOISY, StatusMapping.pauseReason(false, StatusMapping.REASON_AUDIO_BECOMING_NOISY))
    }
}
