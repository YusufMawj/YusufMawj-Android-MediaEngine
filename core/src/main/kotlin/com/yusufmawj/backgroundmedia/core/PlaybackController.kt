package com.yusufmawj.backgroundmedia.core

import kotlinx.coroutines.flow.StateFlow

/** The playback operations the engine offers. Implemented by the player module. */
interface PlaybackController {
    val state: StateFlow<PlaybackState>
    fun play(item: MediaItemModel)
    fun playQueue(items: List<MediaItemModel>, startIndex: Int = 0)
    fun pause()
    fun resume()
    fun stop()
    fun seekTo(positionMs: Long)
    fun next()
    fun previous()
}
