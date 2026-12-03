package com.yusufmawj.backgroundmedia.core

import java.net.URI

/**
 * Validates URLs coming from outside the app before they reach the network layer.
 * Only http and https are allowed. Plain http is refused unless [allowCleartext] is set.
 */
class UrlValidator(private val allowCleartext: Boolean = false) {

    fun validate(raw: String): URI {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) throw invalid("The media link is empty.")
        val uri = try {
            URI(trimmed)
        } catch (e: Exception) {
            throw invalid("The media link is not a valid URL.", e)
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") {
            throw MediaEngineException(
                MediaError(ErrorCode.INVALID_URL, "Only http and https links are supported."),
            )
        }
        if (uri.host.isNullOrBlank()) throw invalid("The media link has no host.")
        if (!uri.userInfo.isNullOrEmpty()) {
            throw invalid("Links with embedded credentials are not accepted.")
        }
        if (scheme == "http" && !allowCleartext) {
            throw MediaEngineException(
                MediaError(
                    ErrorCode.INSECURE_URL,
                    "This link uses plain http. Use an https link, or enable cleartext in the engine config.",
                ),
            )
        }
        return uri
    }

    private fun invalid(msg: String, cause: Throwable? = null) =
        MediaEngineException(MediaError(ErrorCode.INVALID_URL, msg), cause)
}
