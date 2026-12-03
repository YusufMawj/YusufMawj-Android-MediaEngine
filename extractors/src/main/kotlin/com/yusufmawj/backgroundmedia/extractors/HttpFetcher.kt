package com.yusufmawj.backgroundmedia.extractors

import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaEngineException
import com.yusufmawj.backgroundmedia.core.MediaError
import com.yusufmawj.backgroundmedia.core.UrlValidator
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Small text fetcher used by adapters. Replaceable in tests. */
fun interface HttpFetcher {
    fun fetchText(url: String): String
}

/** Fetches with HttpURLConnection. Validates the URL first and caps the body size. */
class UrlConnectionFetcher(
    private val validator: UrlValidator = UrlValidator(),
    private val timeoutMs: Int = 10_000,
    private val maxBytes: Int = 2_000_000,
) : HttpFetcher {

    override fun fetchText(url: String): String {
        validator.validate(url)
        val conn = java.net.URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "YBME/0.1 (+https://github.com/YusufMawj/YusufMawj-Android-MediaEngine)")
            val code = conn.responseCode
            if (code == 404 || code == 410) {
                throw MediaEngineException(
                    MediaError(ErrorCode.SOURCE_UNAVAILABLE, "The media is no longer available (HTTP $code)."),
                )
            }
            if (code !in 200..299) {
                throw MediaEngineException(
                    MediaError(ErrorCode.SOURCE_UNAVAILABLE, "The server answered HTTP $code.", retryable = code >= 500),
                )
            }
            conn.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > maxBytes) {
                        throw MediaEngineException(MediaError(ErrorCode.PARSE_FAILED, "The response was too large."))
                    }
                }
                return out.toString(Charsets.UTF_8.name())
            }
        } catch (e: MediaEngineException) {
            throw e
        } catch (e: UnknownHostException) {
            throw net(e)
        } catch (e: SocketTimeoutException) {
            throw net(e)
        } catch (e: IOException) {
            throw net(e)
        } finally {
            conn.disconnect()
        }
    }

    private fun net(e: Exception) = MediaEngineException(
        MediaError(ErrorCode.NETWORK, "Could not reach the server. Check the connection.", retryable = true),
        e,
    )
}
