package com.yusufmawj.backgroundmedia.extractors

import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaEngineException
import com.yusufmawj.backgroundmedia.core.MediaError
import java.net.URI

/**
 * Recognizes services this library deliberately does not play, so the host app gets a
 * clear error instead of a confusing failure. YouTube is the main case: its terms and
 * official players restrict background playback, and this library does not bypass that.
 * Apps that hold a licence for such a source can plug in their own adapter.
 */
class UnsupportedSourceAdapter(
    private val hosts: Set<String> = DEFAULT_HOSTS,
    private val name: String = "YouTube",
    private val reason: String =
        "YouTube is not supported. Its terms restrict playback outside the official player, " +
            "and this library does not bypass YouTube Premium, DRM or platform limits.",
) : MediaSourceAdapter {
    override val id = "unsupported-" + name.lowercase()

    override fun supports(url: String): Boolean {
        val host = try { URI(url.trim()).host?.lowercase() } catch (e: Exception) { null } ?: return false
        return hosts.any { host == it || host.endsWith(".$it") }
    }

    private fun fail(): Nothing =
        throw MediaEngineException(MediaError(ErrorCode.UNSUPPORTED_SOURCE, reason))

    override fun extractMetadata(url: String): SourceMetadata = fail()
    override fun resolvePlaybackSource(url: String): PlaybackSource = fail()
    override fun getStreamInformation(url: String): StreamInformation = fail()
    override fun getSourceCapabilities() = SourceCapabilities(
        sourceName = name,
        canSeek = false,
        isLive = false,
        backgroundPlaybackSupported = false,
        needsResolution = false,
        notes = reason,
    )

    companion object {
        val DEFAULT_HOSTS = setOf("youtube.com", "youtu.be", "youtube-nocookie.com", "music.youtube.com")
    }
}
