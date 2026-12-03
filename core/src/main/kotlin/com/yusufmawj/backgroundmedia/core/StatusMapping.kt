package com.yusufmawj.backgroundmedia.core

/**
 * Pure mapping from player primitives to engine types. The integer values are the
 * Media3 Player constants (STATE_IDLE=1, STATE_BUFFERING=2, STATE_READY=3, STATE_ENDED=4;
 * play-when-ready change reasons USER_REQUEST=1, AUDIO_FOCUS_LOSS=2, AUDIO_BECOMING_NOISY=3).
 * Keeping it free of Android lets it run in plain JVM tests.
 */
object StatusMapping {
    const val STATE_IDLE = 1
    const val STATE_BUFFERING = 2
    const val STATE_READY = 3
    const val STATE_ENDED = 4

    const val REASON_USER_REQUEST = 1
    const val REASON_AUDIO_FOCUS_LOSS = 2
    const val REASON_AUDIO_BECOMING_NOISY = 3

    fun status(exoState: Int, playWhenReady: Boolean, hasError: Boolean): PlaybackStatus = when {
        hasError -> PlaybackStatus.ERROR
        exoState == STATE_IDLE -> PlaybackStatus.IDLE
        exoState == STATE_ENDED -> PlaybackStatus.ENDED
        exoState == STATE_BUFFERING -> PlaybackStatus.BUFFERING
        playWhenReady -> PlaybackStatus.PLAYING
        else -> PlaybackStatus.PAUSED
    }

    fun pauseReason(playWhenReady: Boolean, changeReason: Int): PauseReason = when {
        playWhenReady -> PauseReason.NONE
        changeReason == REASON_AUDIO_FOCUS_LOSS -> PauseReason.AUDIO_FOCUS_LOSS
        changeReason == REASON_AUDIO_BECOMING_NOISY -> PauseReason.AUDIO_BECOMING_NOISY
        else -> PauseReason.USER
    }
}
