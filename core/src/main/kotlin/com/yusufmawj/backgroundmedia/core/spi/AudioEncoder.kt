package com.yusufmawj.backgroundmedia.core.spi

import java.io.InputStream
import java.io.OutputStream

/** Boundary for audio encoding (MediaCodec AAC by default, an isolated LAME adapter if MP3 is needed). */
interface AudioEncoder {
    /** Container/codec this encoder writes, for example "audio/mp4a-latm" or "audio/mpeg". */
    val outputMimeType: String

    /** Encode 16-bit little-endian PCM from [pcm] to [out]. Does not close the streams. */
    @Throws(AudioEncodeException::class)
    fun encode(pcm: InputStream, sampleRate: Int, channels: Int, out: OutputStream)
}

class AudioEncodeException(message: String, cause: Throwable? = null) : Exception(message, cause)
