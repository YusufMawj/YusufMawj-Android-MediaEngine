package com.yusufmawj.network

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class UrlConnectionHttpClientTest {
    private lateinit var server: HttpServer
    private val client = UrlConnectionHttpClient(maxRedirects = 3)
    private fun base() = "http://127.0.0.1:${server.address.port}"

    @Before fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/ok") { ex ->
            val b = "hello".toByteArray(); ex.sendResponseHeaders(200, b.size.toLong())
            ex.responseBody.use { it.write(b) }
        }
        server.createContext("/echo") { ex ->
            val b = ex.requestBody.readBytes() + (ex.requestHeaders.getFirst("X-T") ?: "").toByteArray()
            ex.sendResponseHeaders(200, b.size.toLong()); ex.responseBody.use { it.write(b) }
        }
        server.createContext("/redir") { ex ->
            ex.responseHeaders.add("Location", "/ok"); ex.sendResponseHeaders(302, -1); ex.close()
        }
        server.createContext("/loop") { ex ->
            ex.responseHeaders.add("Location", "/loop"); ex.sendResponseHeaders(302, -1); ex.close()
        }
        server.createContext("/missing") { ex ->
            val b = "nope".toByteArray(); ex.sendResponseHeaders(404, b.size.toLong())
            ex.responseBody.use { it.write(b) }
        }
        server.createContext("/big") { ex ->
            val b = ByteArray(5000); ex.sendResponseHeaders(200, b.size.toLong())
            ex.responseBody.use { it.write(b) }
        }
        server.start()
    }

    @After fun stop() { server.stop(0) }

    @Test fun getOk() {
        val r = client.execute(HttpRequest(base() + "/ok"))
        assertTrue(r.isSuccessful); assertEquals("hello", r.text())
    }

    @Test fun postWithHeader() {
        val r = client.execute(HttpRequest(base() + "/echo", "POST", mapOf("X-T" to "H"), "abc".toByteArray()))
        assertEquals("abcH", r.text())
    }

    @Test fun followsRedirect() { assertEquals("hello", client.execute(HttpRequest(base() + "/redir")).text()) }

    @Test fun redirectLoopFails() {
        try { client.execute(HttpRequest(base() + "/loop")); fail() } catch (e: HttpException) {
            assertTrue(e.message!!.contains("redirect", true))
        }
    }

    @Test fun errorStatusReturnsBody() {
        val r = client.execute(HttpRequest(base() + "/missing"))
        assertEquals(404, r.code); assertEquals("nope", r.text())
    }

    @Test fun sizeCapEnforced() {
        try { client.execute(HttpRequest(base() + "/big", maxResponseBytes = 1000)); fail() } catch (e: HttpException) {}
    }

    @Test fun rejectsNonHttpScheme() {
        try { client.execute(HttpRequest("file:///etc/passwd")); fail() } catch (e: HttpException) {}
    }

    @Test fun rejectsInvalidUrl() {
        try { client.execute(HttpRequest("not a url")); fail() } catch (e: HttpException) {}
    }

    @Test fun connectionRefusedIsHttpException() {
        val port = server.address.port; server.stop(0)
        try { client.execute(HttpRequest("http://127.0.0.1:$port/ok", connectTimeoutMs = 1000)); fail() } catch (e: HttpException) {}
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0); server.start()
    }
}
