package com.yusufmawj.backgroundmedia.extractors

import com.yusufmawj.backgroundmedia.core.UrlValidator
import java.net.URI

/** Plain links to audio or video files and adaptive streams (HLS, DASH). */
class DirectMediaAdapter(private val validator: UrlValidator = UrlValidator()) : MediaSourceAdapter {
    override val id = "direct"

    override fun supports(url: String): Boolean {
        val ext = extensionOf(url) ?: return false
        return ext in MIME_BY_EXT
    }

    override fun extractMetadata(url: String): SourceMetadata {
        val uri = validator.validate(url)
        val name = uri.path.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
        return SourceMetadata(title = name.ifBlank { uri.host })
    }

    override fun resolvePlaybackSource(url: String): PlaybackSource {
        validator.validate(url)
        return PlaybackSource(url = url.trim(), mimeType = MIME_BY_EXT[extensionOf(url)])
    }

    override fun getStreamInformation(url: String): StreamInformation {
        val src = resolvePlaybackSource(url)
        val audioOnly = src.mimeType?.startsWith("audio/") == true
        return StreamInformation(
            streams = listOf(StreamInfo(src.url, src.mimeType, audioOnly, "direct")),
            metadata = extractMetadata(url),
        )
    }

    override fun getSourceCapabilities(): SourceCapabilities {
        return SourceCapabilities(
            sourceName = "Direct link",
            canSeek = true,
            isLive = false,
            backgroundPlaybackSupported = true,
            needsResolution = false,
            notes = "Streams that support HTTP range requests can seek. Live HLS streams cannot.",
        )
    }

    companion object {
        val MIME_BY_EXT = mapOf(
            "mp3" to "audio/mpeg",
            "m4a" to "audio/mp4",
            "aac" to "audio/aac",
            "ogg" to "audio/ogg",
            "oga" to "audio/ogg",
            "opus" to "audio/ogg",
            "wav" to "audio/wav",
            "flac" to "audio/flac",
            "mp4" to "video/mp4",
            "m4v" to "video/mp4",
            "webm" to "video/webm",
            "mkv" to "video/x-matroska",
            "m3u8" to "application/x-mpegURL",
            "mpd" to "application/dash+xml",
        )

        internal fun extensionOf(url: String): String? {
            val path = try {
                URI(url.trim()).path
            } catch (e: Exception) {
                return null
            } ?: return null
            val last = path.substringAfterLast('/')
            if (!last.contains('.')) return null
            return last.substringAfterLast('.').lowercase()
        }
    }
}
