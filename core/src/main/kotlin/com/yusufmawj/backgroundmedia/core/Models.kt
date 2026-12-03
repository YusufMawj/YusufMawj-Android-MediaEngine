package com.yusufmawj.backgroundmedia.core

/** An item the host app asks the engine to play. Only [url] is required. */
data class MediaItemModel(
    val url: String,
    val id: String = url,
    val title: String? = null,
    val artist: String? = null,
    val artworkUrl: String? = null,
    /** Optional hint such as "audio/mpeg". Adapters fill this in when they know it. */
    val mimeType: String? = null,
)

enum class PlaybackStatus { IDLE, BUFFERING, PLAYING, PAUSED, ENDED, ERROR }

/** Why playback last paused. Useful to tell a user pause from a system pause. */
enum class PauseReason { NONE, USER, AUDIO_FOCUS_LOSS, AUDIO_BECOMING_NOISY, BACKGROUND_DISABLED }

/** Which controls the current source supports. The notification only shows these. */
data class Controls(
    val canSeek: Boolean = false,
    val canNext: Boolean = false,
    val canPrevious: Boolean = false,
)

data class PlaybackState(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val item: MediaItemModel? = null,
    val sourceName: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = -1L,
    val bufferedPositionMs: Long = 0L,
    val isLive: Boolean = false,
    val controls: Controls = Controls(),
    val pauseReason: PauseReason = PauseReason.NONE,
    val backgroundPlaybackEnabled: Boolean = true,
    /** True while the engine is retrying after a network problem. */
    val reconnecting: Boolean = false,
    val error: MediaError? = null,
) {
    val isPlaying: Boolean get() = status == PlaybackStatus.PLAYING
}
