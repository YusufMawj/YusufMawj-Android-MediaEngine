package com.yusufmawj.backgroundmedia.extractors

import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaEngineException
import com.yusufmawj.backgroundmedia.core.MediaError
import com.yusufmawj.backgroundmedia.core.UrlValidator
import java.util.concurrent.ConcurrentHashMap

/**
 * Holds the adapters in priority order and caches resolved sources.
 * A cached entry is dropped when it expires or after [defaultTtlMs] if the source gives no expiry.
 */
class SourceRegistry(
    adapters: List<MediaSourceAdapter>,
    private val validator: UrlValidator = UrlValidator(),
    private val defaultTtlMs: Long = 5 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val adapters = adapters.toList()
    private data class Entry(val source: PlaybackSource, val validUntil: Long)
    private val cache = ConcurrentHashMap<String, Entry>()

    fun adapterFor(url: String): MediaSourceAdapter? = adapters.firstOrNull { it.supports(url) }

    fun requireAdapter(url: String): MediaSourceAdapter {
        validator.validate(url)
        return adapterFor(url) ?: throw MediaEngineException(
            MediaError(
                ErrorCode.UNSUPPORTED_SOURCE,
                "No adapter supports this link. Supported: " +
                    adapters.filter { it !is UnsupportedSourceAdapter }.joinToString { it.getSourceCapabilities().sourceName } + ".",
            ),
        )
    }

    fun resolve(url: String): PlaybackSource {
        val adapter = requireAdapter(url)
        val now = clock()
        cache[url]?.let { if (it.validUntil > now) return it.source else cache.remove(url) }
        val src = adapter.resolvePlaybackSource(url)
        if (adapter.getSourceCapabilities().needsResolution) {
            val until = src.expiresAtMs ?: (now + defaultTtlMs)
            cache[url] = Entry(src, until)
        }
        return src
    }

    /** Forget a cached link, for example after the server said it expired. */
    fun invalidate(url: String) { cache.remove(url) }

    fun clearCache() = cache.clear()

    fun adapterList(): List<MediaSourceAdapter> = adapters.toList()

    fun capabilities(): List<SourceCapabilities> = adapters.map { it.getSourceCapabilities() }

    companion object {
        /** Direct links, RSS and Internet Archive, plus a clear error for YouTube. */
        fun default(fetcher: HttpFetcher = UrlConnectionFetcher(), validator: UrlValidator = UrlValidator()) =
            SourceRegistry(
                listOf(
                    UnsupportedSourceAdapter(),
                    InternetArchiveAdapter(fetcher),
                    DirectMediaAdapter(validator),
                    RssFeedAdapter(fetcher, validator),
                ),
                validator,
            )
    }
}
