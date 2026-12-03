package com.yusufmawj.backgroundmedia.core

enum class ErrorCode {
    INVALID_URL,
    INSECURE_URL,
    UNSUPPORTED_SOURCE,
    SOURCE_UNAVAILABLE,
    STREAM_EXPIRED,
    NETWORK,
    PARSE_FAILED,
    PLAYBACK_FAILED,
    NOT_INITIALIZED,
}

/** A clear, user-presentable error. [message] is safe to show in a UI. */
data class MediaError(
    val code: ErrorCode,
    val message: String,
    val retryable: Boolean = false,
)

/** Thrown by adapters and validators. Carries the [MediaError] to publish. */
class MediaEngineException(val error: MediaError, cause: Throwable? = null) :
    Exception(error.message, cause)
