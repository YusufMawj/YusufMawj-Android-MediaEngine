package com.yusufmawj.backgroundmedia.player

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.StatusMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MappingTest {
    @Test fun statusConstantsMatchMedia3() {
        assertEquals(Player.STATE_IDLE, StatusMapping.STATE_IDLE)
        assertEquals(Player.STATE_BUFFERING, StatusMapping.STATE_BUFFERING)
        assertEquals(Player.STATE_READY, StatusMapping.STATE_READY)
        assertEquals(Player.STATE_ENDED, StatusMapping.STATE_ENDED)
        assertEquals(Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST, StatusMapping.REASON_USER_REQUEST)
        assertEquals(Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS, StatusMapping.REASON_AUDIO_FOCUS_LOSS)
        assertEquals(Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY, StatusMapping.REASON_AUDIO_BECOMING_NOISY)
    }

    @Test fun networkErrorsAreRetryable() {
        val e = ErrorMapper.fromPlayback(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        assertEquals(ErrorCode.NETWORK, e.code)
        assertTrue(e.retryable)
        assertTrue(ErrorMapper.fromPlayback(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT).retryable)
    }

    @Test fun badHttpStatusMeansTryFreshLink() {
        val e = ErrorMapper.fromPlayback(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        assertEquals(ErrorCode.STREAM_EXPIRED, e.code)
        assertTrue(e.retryable)
    }

    @Test fun formatErrorsAreNotRetryableAndReadable() {
        val e = ErrorMapper.fromPlayback(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED)
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, e.code)
        assertFalse(e.retryable)
        assertTrue(e.message.isNotBlank())
    }

    @Test fun unknownErrorFallsBack() {
        assertEquals(ErrorCode.PLAYBACK_FAILED, ErrorMapper.fromPlayback(PlaybackException.ERROR_CODE_UNSPECIFIED).code)
    }
}
