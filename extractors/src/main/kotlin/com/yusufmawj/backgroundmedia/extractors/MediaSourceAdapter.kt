package com.yusufmawj.backgroundmedia.extractors

/** What a source can do. The player only exposes controls the source supports. */
data class SourceCapabilities(
    val sourceName: String,
    val canSeek: Boolean,
    val isLive: Boolean,
    /** True if the engine may keep playing this source with the screen off. */
    val backgroundPlaybackSupported: Boolean,
    /** True if [MediaSourceAdapter.resolvePlaybackSource] must run before every network open. */
    val needsResolution: Boolean,
    val notes: String = "",
)

data class SourceMetadata(
    val title: String?,
    val artist: String? = null,
    val artworkUrl: String? = null,
    val durationMs: Long? = null,
)

/** A URL the player can open now. [expiresAtMs] is null for stable links. */
data class PlaybackSource(
    val url: String,
    val mimeType: String? = null,
    val expiresAtMs: Long? = null,
)

data class StreamInfo(
    val url: String,
    val mimeType: String?,
    val isAudioOnly: Boolean,
    val label: String,
)

data class StreamInformation(
    val streams: List<StreamInfo>,
    val metadata: SourceMetadata,
)

/**
 * One independent media source. Metadata lookup is separate from playback resolution.
 * All methods may block on the network, so call them off the main thread. They throw
 * [com.yusufmawj.backgroundmedia.core.MediaEngineException] with a clear message.
 */
interface MediaSourceAdapter {
    val id: String
    fun supports(url: String): Boolean
    fun extractMetadata(url: String): SourceMetadata
    fun resolvePlaybackSource(url: String): PlaybackSource
    fun getStreamInformation(url: String): StreamInformation
    fun getSourceCapabilities(): SourceCapabilities
}
