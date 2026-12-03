package com.yusufmawj.network

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * HttpURLConnection implementation. Security choices:
 * - only http and https are allowed
 * - https to http redirects are refused
 * - redirects followed manually, at most [maxRedirects]
 * - response size is capped by [HttpRequest.maxResponseBytes]
 * Platform TLS is used; certificate validation is never disabled.
 */
class UrlConnectionHttpClient(private val maxRedirects: Int = 5) : HttpClient {

    override fun execute(request: HttpRequest): HttpResponse {
        var current = request.url
        var redirects = 0
        while (true) {
            val url = parse(current)
            val conn = try {
                url.openConnection() as HttpURLConnection
            } catch (e: IOException) {
                throw HttpException("Cannot open connection", e)
            }
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = request.connectTimeoutMs
                conn.readTimeout = request.readTimeoutMs
                conn.requestMethod = request.method
                request.headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
                if (request.body != null) {
                    conn.doOutput = true
                    conn.outputStream.use { it.write(request.body) }
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw HttpException("Redirect without Location")
                    if (++redirects > maxRedirects) throw HttpException("Too many redirects")
                    val next = URI(current).resolve(loc).toString()
                    if (current.startsWith("https://", true) && next.startsWith("http://", true)) {
                        throw HttpException("Refusing https to http redirect")
                    }
                    current = next
                    continue
                }
                val stream = if (code >= 400) conn.errorStream else conn.inputStream
                val body = stream?.use { readCapped(it, request.maxResponseBytes) } ?: ByteArray(0)
                val headers = conn.headerFields.filterKeys { it != null }.mapKeys { it.key!! }
                return HttpResponse(code, headers, body)
            } catch (e: HttpException) {
                throw e
            } catch (e: IOException) {
                throw HttpException("Request failed: ${e.javaClass.simpleName}", e)
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun parse(u: String): URL {
        val url = try { URL(u) } catch (e: Exception) { throw HttpException("Invalid URL", e) }
        if (!url.protocol.equals("http", true) && !url.protocol.equals("https", true)) {
            throw HttpException("Unsupported scheme: ${url.protocol}")
        }
        return url
    }

    private fun readCapped(input: java.io.InputStream, max: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > max) throw HttpException("Response exceeds limit")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
