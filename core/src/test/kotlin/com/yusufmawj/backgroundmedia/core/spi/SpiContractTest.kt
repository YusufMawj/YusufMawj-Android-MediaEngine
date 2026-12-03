package com.yusufmawj.backgroundmedia.core.spi

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SpiContractTest {
    private class FakeExtractor : ExtractorEngine {
        override fun canHandle(url: String) = url.startsWith("https://example.test/")
        override fun extract(url: String): ExtractedMedia {
            if (!canHandle(url)) throw ExtractorException(ExtractorError.UNSUPPORTED_SOURCE, "no")
            return ExtractedMedia("t", listOf(ExtractedStream("https://example.test/a.mp3", "audio/mpeg", true)))
        }
    }

    private class PassthroughEncoder : AudioEncoder {
        override val outputMimeType = "audio/x-test"
        override fun encode(pcm: java.io.InputStream, sampleRate: Int, channels: Int, out: java.io.OutputStream) {
            if (sampleRate <= 0 || channels !in 1..2) throw AudioEncodeException("bad params")
            out.write(pcm.readBytes())
        }
    }

    @Test fun extractorHandlesAndRejects() {
        val e = FakeExtractor()
        assertTrue(e.canHandle("https://example.test/x"))
        assertFalse(e.canHandle("https://other.test/x"))
        assertEquals(1, e.extract("https://example.test/x").streams.size)
        try { e.extract("https://other.test/x"); fail() } catch (x: ExtractorException) {
            assertEquals(ExtractorError.UNSUPPORTED_SOURCE, x.code)
        }
    }

    @Test fun encoderValidatesAndWrites() {
        val out = ByteArrayOutputStream()
        PassthroughEncoder().encode(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 44100, 2, out)
        assertEquals(3, out.size())
        try { PassthroughEncoder().encode(ByteArrayInputStream(ByteArray(0)), 0, 2, out); fail() } catch (x: AudioEncodeException) {}
    }
}
