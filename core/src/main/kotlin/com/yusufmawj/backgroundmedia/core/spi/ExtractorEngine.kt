package com.yusufmawj.backgroundmedia.core.spi

/**
 * Boundary for any engine that turns a page URL into playable stream info.
 * Third-party or GPL engines (for example NewPipeExtractor in the app) live behind this
 * interface in an adapter module, never inside this Apache-2.0 library.
 * Implementations must respect each service's terms, DRM and access control.
 */
interface ExtractorEngine {
    /** True if this engine handles the URL. Must not do network I/O. */
    fun canHandle(url: String): Boolean

    /** Resolve [url]. Throws [ExtractorException] with a stable [ExtractorError] code. */
    @Throws(ExtractorException::class)
    fun extract(url: String): ExtractedMedia
}

data class ExtractedStream(val url: String, val mimeType: String?, val isAudioOnly: Boolean, val bitrate: Int? = null)

data class ExtractedMedia(val title: String, val streams: List<ExtractedStream>, val durationSeconds: Long? = null)

enum class ExtractorError { UNSUPPORTED_SOURCE, NOT_FOUND, NETWORK, BLOCKED_OR_RESTRICTED, PARSE, UNKNOWN }

class ExtractorException(val code: ExtractorError, message: String, cause: Throwable? = null) : Exception(message, cause)
