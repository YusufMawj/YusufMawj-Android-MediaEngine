package com.yusufmawj.backgroundmedia.player

import androidx.media3.common.PlaybackException
import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaError

/** Turns Media3 error codes into clear engine errors and says which ones are worth retrying. */
object ErrorMapper {
    fun fromPlayback(errorCode: Int): MediaError = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            MediaError(ErrorCode.NETWORK, "The connection dropped. Reconnecting.", retryable = true)

        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            // 403 and 410 usually mean the stream link expired. A fresh resolve often fixes it.
            MediaError(ErrorCode.STREAM_EXPIRED, "The stream link may have expired. Trying a fresh link.", retryable = true)

        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            MediaError(ErrorCode.SOURCE_UNAVAILABLE, "The media was not found.")

        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
            MediaError(ErrorCode.UNSUPPORTED_SOURCE, "This media format is not supported.")

        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            MediaError(ErrorCode.UNSUPPORTED_SOURCE, "This device cannot decode the media.")

        else -> MediaError(ErrorCode.PLAYBACK_FAILED, "Playback failed (code $errorCode).")
    }
}
