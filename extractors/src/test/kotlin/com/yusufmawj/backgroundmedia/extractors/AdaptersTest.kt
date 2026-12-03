package com.yusufmawj.backgroundmedia.extractors

import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaEngineException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private fun codeOf(block: () -> Unit): ErrorCode? = try {
    block(); null
} catch (e: MediaEngineException) {
    e.error.code
}

class DirectMediaAdapterTest {
    private val a = DirectMediaAdapter()

    @Test fun supportsKnownExtensions() {
        assertTrue(a.supports("https://example.com/audio/Some_Song.mp3"))
        assertTrue(a.supports("https://example.com/live/index.m3u8?token=1"))
        assertFalse(a.supports("https://example.com/page"))
        assertFalse(a.supports("https://example.com/file.pdf"))
    }

    @Test fun resolvesWithMime() {
        val s = a.resolvePlaybackSource("https://example.com/a/b.mp3")
        assertEquals("audio/mpeg", s.mimeType)
        assertEquals("https://example.com/a/b.mp3", s.url)
    }

    @Test fun metadataFromFilename() {
        assertEquals("Some Song", a.extractMetadata("https://example.com/Some_Song.mp3").title)
    }

    @Test fun refusesCleartext() {
        assertEquals(ErrorCode.INSECURE_URL, codeOf { a.resolvePlaybackSource("http://example.com/a.mp3") })
    }

    @Test fun doesNotNeedResolution() {
        assertFalse(a.getSourceCapabilities().needsResolution)
    }
}

class RssFeedAdapterTest {
    private val feed = """<?xml version="1.0"?>
<rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd"><channel>
<title>My Show</title><itunes:author>Ann</itunes:author>
<item><title>Newest</title><enclosure url="https://cdn.example.com/e2.mp3" type="audio/mpeg"/></item>
<item><title>Notes only</title></item>
<item><title>Older</title><enclosure url="https://cdn.example.com/e1.mp3" type="audio/mpeg"/></item>
</channel></rss>"""

    private fun adapter(body: String = feed) = RssFeedAdapter(fetcher = { body })

    @Test fun supportsFeedUrls() {
        val a = adapter()
        assertTrue(a.supports("https://example.com/podcast.rss"))
        assertTrue(a.supports("https://example.com/feed"))
        assertFalse(a.supports("https://example.com/song.mp3"))
    }

    @Test fun newestEpisodeByDefault() {
        val s = adapter().resolvePlaybackSource("https://example.com/show.rss")
        assertEquals("https://cdn.example.com/e2.mp3", s.url)
        assertEquals("audio/mpeg", s.mimeType)
    }

    @Test fun episodeIndexSkipsItemsWithoutEnclosure() {
        val s = adapter().resolvePlaybackSource("https://example.com/show.rss#episode=1")
        assertEquals("https://cdn.example.com/e1.mp3", s.url)
    }

    @Test fun metadata() {
        val m = adapter().extractMetadata("https://example.com/show.rss")
        assertEquals("Newest", m.title)
        assertEquals("Ann", m.artist)
    }

    @Test fun missingEpisodeIsClearError() {
        assertEquals(ErrorCode.SOURCE_UNAVAILABLE, codeOf { adapter().resolvePlaybackSource("https://example.com/show.rss#episode=9") })
    }

    @Test fun garbageIsParseError() {
        assertEquals(ErrorCode.PARSE_FAILED, codeOf { adapter("not xml").resolvePlaybackSource("https://example.com/show.rss") })
    }

    @Test fun doctypeIsRejected() {
        val evil = """<?xml version="1.0"?><!DOCTYPE x [<!ENTITY e SYSTEM "file:///etc/passwd">]><rss><channel><title>&e;</title></channel></rss>"""
        assertEquals(ErrorCode.PARSE_FAILED, codeOf { adapter(evil).resolvePlaybackSource("https://example.com/show.rss") })
    }

    @Test fun nonMediaEnclosuresAreIgnored() {
        val pdf = """<rss><channel><title>x</title><item><enclosure url="https://e.com/a.pdf" type="application/pdf"/></item></channel></rss>"""
        assertEquals(ErrorCode.SOURCE_UNAVAILABLE, codeOf { adapter(pdf).resolvePlaybackSource("https://example.com/show.rss") })
    }
}

class InternetArchiveAdapterTest {
    private val json = """{"metadata":{"title":"A Talk","creator":"Bob"},
 "files":[{"name":"cover.jpg"},{"name":"talk 1.ogg"},{"name":"talk.mp3"},{"name":"talk.mp4"}]}"""

    private fun adapter(body: String = json) = InternetArchiveAdapter { body }

    @Test fun supportsDetailsLinksOnly() {
        val a = adapter()
        assertTrue(a.supports("https://archive.org/details/talk_2020"))
        assertFalse(a.supports("https://archive.org/download/talk_2020/talk.mp3"))
        assertFalse(a.supports("https://example.com/details/talk"))
        assertFalse(a.supports("https://archive.org/about"))
    }

    @Test fun prefersMp3AndBuildsDownloadUrl() {
        val s = adapter().resolvePlaybackSource("https://archive.org/details/talk_2020")
        assertEquals("https://archive.org/download/talk_2020/talk.mp3", s.url)
        assertEquals("audio/mpeg", s.mimeType)
    }

    @Test fun encodesSpacesInFileNames() {
        val only = """{"metadata":{"title":"t"},"files":[{"name":"talk 1.ogg"}]}"""
        val s = adapter(only).resolvePlaybackSource("https://archive.org/details/x")
        assertEquals("https://archive.org/download/x/talk%201.ogg", s.url)
    }

    @Test fun streamInformationListsPlayableFilesOnly() {
        val info = adapter().getStreamInformation("https://archive.org/details/talk_2020")
        assertEquals(3, info.streams.size)
        assertEquals("A Talk", info.metadata.title)
    }

    @Test fun noPlayableFileIsClearError() {
        val none = """{"metadata":{"title":"t"},"files":[{"name":"cover.jpg"}]}"""
        assertEquals(ErrorCode.SOURCE_UNAVAILABLE, codeOf { adapter(none).resolvePlaybackSource("https://archive.org/details/x") })
    }

    @Test fun missingItemIsClearError() {
        assertEquals(ErrorCode.SOURCE_UNAVAILABLE, codeOf { adapter("{}").resolvePlaybackSource("https://archive.org/details/x") })
    }
}

class UnsupportedSourceAdapterTest {
    private val a = UnsupportedSourceAdapter()

    @Test fun recognizesYouTubeHosts() {
        assertTrue(a.supports("https://www.youtube.com/watch?v=abc"))
        assertTrue(a.supports("https://youtu.be/abc"))
        assertTrue(a.supports("https://music.youtube.com/watch?v=abc"))
        assertFalse(a.supports("https://notyoutube.com/x"))
    }

    @Test fun failsWithClearMessage() {
        try {
            a.resolvePlaybackSource("https://youtu.be/abc")
            fail("expected exception")
        } catch (e: MediaEngineException) {
            assertEquals(ErrorCode.UNSUPPORTED_SOURCE, e.error.code)
            assertTrue(e.error.message.contains("YouTube"))
        }
    }

    @Test fun capabilitiesSayNoBackground() {
        assertFalse(a.getSourceCapabilities().backgroundPlaybackSupported)
    }
}

class SourceRegistryTest {
    private class Counting : MediaSourceAdapter {
        var calls = 0
        override val id = "counting"
        override fun supports(url: String) = url.contains("counted")
        override fun extractMetadata(url: String) = SourceMetadata("t")
        override fun resolvePlaybackSource(url: String): PlaybackSource { calls++; return PlaybackSource("https://cdn.example.com/$calls.mp3") }
        override fun getStreamInformation(url: String) = StreamInformation(emptyList(), SourceMetadata("t"))
        override fun getSourceCapabilities() = SourceCapabilities("Counting", true, false, true, needsResolution = true)
    }

    @Test fun unsupportedLinkGivesClearErrorListingSources() {
        val r = SourceRegistry.default()
        try {
            r.resolve("https://example.com/page.html")
            fail("expected exception")
        } catch (e: MediaEngineException) {
            assertEquals(ErrorCode.UNSUPPORTED_SOURCE, e.error.code)
            assertTrue(e.error.message.contains("Internet Archive"))
        }
    }

    @Test fun youtubeIsRefusedThroughRegistry() {
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, codeOf { SourceRegistry.default().resolve("https://www.youtube.com/watch?v=abc") })
    }

    @Test fun invalidUrlIsRejectedBeforeAdapters() {
        assertEquals(ErrorCode.INVALID_URL, codeOf { SourceRegistry.default().resolve("file:///a.mp3") })
    }

    @Test fun cachesUntilExpiry() {
        val a = Counting()
        var now = 1_000L
        val r = SourceRegistry(listOf(a), defaultTtlMs = 100, clock = { now })
        val u = "https://example.com/counted"
        assertEquals("https://cdn.example.com/1.mp3", r.resolve(u).url)
        assertEquals("https://cdn.example.com/1.mp3", r.resolve(u).url)
        assertEquals(1, a.calls)
        now += 101
        assertEquals("https://cdn.example.com/2.mp3", r.resolve(u).url)
        assertEquals(2, a.calls)
    }

    @Test fun invalidateForcesRefresh() {
        val a = Counting()
        val r = SourceRegistry(listOf(a))
        val u = "https://example.com/counted"
        r.resolve(u); r.invalidate(u); r.resolve(u)
        assertEquals(2, a.calls)
    }

    @Test fun directLinksAreNotCached() {
        val r = SourceRegistry.default()
        val s = r.resolve("https://example.com/a.mp3")
        assertEquals("https://example.com/a.mp3", s.url)
        assertNull(s.expiresAtMs)
    }
}
