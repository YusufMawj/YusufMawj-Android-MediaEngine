package com.yusufmawj.backgroundmedia.extractors

import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaEngineException
import com.yusufmawj.backgroundmedia.core.MediaError
import org.json.JSONObject
import java.net.URI

/** archive.org item pages: https://archive.org/details/<identifier>. Direct download links go through the direct adapter. Uses the public metadata API. */
class InternetArchiveAdapter(
    private val fetcher: HttpFetcher = UrlConnectionFetcher(),
) : MediaSourceAdapter {
    override val id = "internet-archive"

    private fun identifier(url: String): String? {
        val uri = try { URI(url.trim()) } catch (e: Exception) { return null }
        val host = uri.host?.lowercase() ?: return null
        if (host != "archive.org" && host != "www.archive.org") return null
        val parts = uri.path.split('/').filter { it.isNotEmpty() }
        if (parts.size < 2 || parts[0] != "details") return null
        return parts[1].takeIf { it.matches(Regex("[A-Za-z0-9._-]+")) }
    }

    override fun supports(url: String) = identifier(url) != null

    private data class Loaded(val id: String, val title: String?, val creator: String?, val files: List<Pair<String, String>>)

    private fun load(url: String): Loaded {
        val ident = identifier(url)
            ?: throw MediaEngineException(MediaError(ErrorCode.UNSUPPORTED_SOURCE, "Not an Internet Archive item link."))
        val body = fetcher.fetchText("https://archive.org/metadata/$ident")
        try {
            val root = JSONObject(body)
            val meta = root.optJSONObject("metadata")
                ?: throw MediaEngineException(MediaError(ErrorCode.SOURCE_UNAVAILABLE, "That Internet Archive item does not exist."))
            val filesJson = root.optJSONArray("files")
            val files = ArrayList<Pair<String, String>>()
            if (filesJson != null) {
                for (i in 0 until filesJson.length()) {
                    val f = filesJson.getJSONObject(i)
                    val name = f.optString("name")
                    val mime = DirectMediaAdapter.MIME_BY_EXT[name.substringAfterLast('.', "").lowercase()]
                    // Original uploads and the common derivatives. Skip thumbnails and metadata files.
                    if (mime != null && (mime.startsWith("audio/") || mime.startsWith("video/"))) files += name to mime
                }
            }
            return Loaded(ident, meta.optString("title").ifBlank { null }, meta.optString("creator").ifBlank { null }, files)
        } catch (e: MediaEngineException) {
            throw e
        } catch (e: Exception) {
            throw MediaEngineException(MediaError(ErrorCode.PARSE_FAILED, "The Internet Archive response could not be read."), e)
        }
    }

    private fun best(l: Loaded): Pair<String, String> {
        // Prefer audio (smaller, good for background play), then video.
        return l.files.firstOrNull { it.second == "audio/mpeg" }
            ?: l.files.firstOrNull { it.second.startsWith("audio/") }
            ?: l.files.firstOrNull { it.second == "video/mp4" }
            ?: l.files.firstOrNull()
            ?: throw MediaEngineException(MediaError(ErrorCode.SOURCE_UNAVAILABLE, "This item has no playable audio or video file."))
    }

    private fun fileUrl(l: Loaded, name: String): String {
        val enc = name.split('/').joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        return "https://archive.org/download/${l.id}/$enc"
    }

    override fun extractMetadata(url: String): SourceMetadata {
        val l = load(url)
        return SourceMetadata(title = l.title, artist = l.creator)
    }

    override fun resolvePlaybackSource(url: String): PlaybackSource {
        val l = load(url)
        val (name, mime) = best(l)
        return PlaybackSource(fileUrl(l, name), mime)
    }

    override fun getStreamInformation(url: String): StreamInformation {
        val l = load(url)
        if (l.files.isEmpty()) best(l)
        return StreamInformation(
            streams = l.files.map { (n, m) -> StreamInfo(fileUrl(l, n), m, m.startsWith("audio/"), n) },
            metadata = SourceMetadata(l.title, l.creator),
        )
    }

    override fun getSourceCapabilities() = SourceCapabilities(
        sourceName = "Internet Archive",
        canSeek = true,
        isLive = false,
        backgroundPlaybackSupported = true,
        needsResolution = true,
        notes = "Only items with a playable audio or video file. Some items are lending-restricted and will fail.",
    )
}
