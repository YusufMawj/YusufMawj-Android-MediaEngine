package com.yusufmawj.network

/** Minimal HTTP abstraction. No third-party dependencies. */
data class HttpRequest(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray? = null,
    val connectTimeoutMs: Int = 15_000,
    val readTimeoutMs: Int = 30_000,
    val maxResponseBytes: Long = 64L * 1024 * 1024,
)

class HttpResponse(val code: Int, val headers: Map<String, List<String>>, val body: ByteArray) {
    val isSuccessful: Boolean get() = code in 200..299
    fun text(): String = String(body, Charsets.UTF_8)
}

class HttpException(message: String, cause: Throwable? = null) : Exception(message, cause)

interface HttpClient {
    @Throws(HttpException::class)
    fun execute(request: HttpRequest): HttpResponse
}
