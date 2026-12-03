package com.yusufmawj.backgroundmedia.extractors

import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaEngineException
import com.yusufmawj.backgroundmedia.core.MediaError
import com.yusufmawj.backgroundmedia.core.UrlValidator
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

/**
 * Podcast and RSS feeds. A feed URL resolves to the newest item that has an audio or
 * video enclosure. Add `#episode=N` (0 is newest) to pick another one.
 */
class RssFeedAdapter(
    private val fetcher: HttpFetcher = UrlConnectionFetcher(),
    private val validator: UrlValidator = UrlValidator(),
) : MediaSourceAdapter {
    override val id = "rss"

    override fun supports(url: String): Boolean {
        val lower = url.substringBefore('#').lowercase()
        val path = lower.substringBefore('?')
        return path.endsWith(".rss") || path.endsWith(".xml") || path.endsWith("/feed") ||
            path.endsWith("/rss") || path.contains("/feed/") || lower.contains("format=rss")
    }

    private data class Episode(val title: String?, val url: String, val mime: String?)
    private data class Feed(val title: String?, val author: String?, val image: String?, val episodes: List<Episode>)

    private fun load(url: String): Pair<Feed, Int> {
        val clean = url.substringBefore('#')
        validator.validate(clean)
        val index = url.substringAfter("#episode=", "0").toIntOrNull() ?: 0
        val feed = parse(fetcher.fetchText(clean))
        return feed to index
    }

    private fun parse(xml: String): Feed {
        try {
            val f = DocumentBuilderFactory.newInstance()
            // Block external entities and DTDs. Feeds are untrusted input.
            runCatching { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { f.setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { f.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            f.isXIncludeAware = false
            f.isExpandEntityReferences = false
            val doc = f.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val channel = doc.getElementsByTagName("channel").item(0) as? Element
                ?: throw parseError("The feed has no channel.")
            val items = channel.getElementsByTagName("item")
            val eps = ArrayList<Episode>()
            for (i in 0 until items.length) {
                val item = items.item(i) as Element
                val enc = item.getElementsByTagName("enclosure").item(0) as? Element ?: continue
                val u = enc.getAttribute("url")
                if (u.isBlank()) continue
                val type = enc.getAttribute("type").ifBlank { null }
                if (type != null && !(type.startsWith("audio/") || type.startsWith("video/"))) continue
                eps += Episode(childText(item, "title"), u.trim(), type)
            }
            val image = (channel.getElementsByTagName("itunes:image").item(0) as? Element)?.getAttribute("href")?.ifBlank { null }
            return Feed(childText(channel, "title"), childText(channel, "itunes:author") ?: childText(channel, "author"), image, eps)
        } catch (e: MediaEngineException) {
            throw e
        } catch (e: Exception) {
            throw MediaEngineException(MediaError(ErrorCode.PARSE_FAILED, "The feed could not be read."), e)
        }
    }

    private fun childText(parent: Element, tag: String): String? {
        var n: Node? = parent.firstChild
        while (n != null) {
            if (n is Element && n.tagName == tag) return n.textContent?.trim()?.ifBlank { null }
            n = n.nextSibling
        }
        return null
    }

    private fun parseError(msg: String) = MediaEngineException(MediaError(ErrorCode.PARSE_FAILED, msg))

    private fun pick(feed: Feed, index: Int): Episode {
        if (feed.episodes.isEmpty()) {
            throw MediaEngineException(MediaError(ErrorCode.SOURCE_UNAVAILABLE, "The feed has no playable episodes."))
        }
        return feed.episodes.getOrNull(index)
            ?: throw MediaEngineException(MediaError(ErrorCode.SOURCE_UNAVAILABLE, "The feed has no episode number $index."))
    }

    override fun extractMetadata(url: String): SourceMetadata {
        val (feed, idx) = load(url)
        val ep = pick(feed, idx)
        return SourceMetadata(title = ep.title ?: feed.title, artist = feed.author ?: feed.title, artworkUrl = feed.image)
    }

    override fun resolvePlaybackSource(url: String): PlaybackSource {
        val (feed, idx) = load(url)
        val ep = pick(feed, idx)
        validator.validate(ep.url)
        return PlaybackSource(ep.url, ep.mime ?: DirectMediaAdapter.MIME_BY_EXT[DirectMediaAdapter.extensionOf(ep.url)])
    }

    override fun getStreamInformation(url: String): StreamInformation {
        val (feed, idx) = load(url)
        val ep = pick(feed, idx)
        validator.validate(ep.url)
        val mime = ep.mime ?: DirectMediaAdapter.MIME_BY_EXT[DirectMediaAdapter.extensionOf(ep.url)]
        return StreamInformation(
            streams = listOf(StreamInfo(ep.url, mime, mime?.startsWith("audio/") == true, "enclosure")),
            metadata = SourceMetadata(ep.title ?: feed.title, feed.author ?: feed.title, feed.image),
        )
    }

    override fun getSourceCapabilities() = SourceCapabilities(
        sourceName = "RSS / podcast feed",
        canSeek = true,
        isLive = false,
        backgroundPlaybackSupported = true,
        needsResolution = true,
        notes = "Plays the newest episode by default. Use #episode=N for another. Respect each publisher's terms.",
    )
}
