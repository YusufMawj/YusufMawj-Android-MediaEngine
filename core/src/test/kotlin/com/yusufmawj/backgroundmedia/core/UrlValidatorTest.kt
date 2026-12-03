package com.yusufmawj.backgroundmedia.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class UrlValidatorTest {
    private fun codeOf(url: String, cleartext: Boolean = false): ErrorCode? = try {
        UrlValidator(cleartext).validate(url)
        null
    } catch (e: MediaEngineException) {
        e.error.code
    }

    @Test fun acceptsHttps() {
        assertEquals(null, codeOf("https://example.com/a.mp3"))
    }

    @Test fun refusesCleartextByDefault() {
        assertEquals(ErrorCode.INSECURE_URL, codeOf("http://example.com/a.mp3"))
    }

    @Test fun allowsCleartextWhenEnabled() {
        assertEquals(null, codeOf("http://example.com/a.mp3", cleartext = true))
    }

    @Test fun refusesOtherSchemes() {
        assertEquals(ErrorCode.INVALID_URL, codeOf("file:///sdcard/a.mp3"))
        assertEquals(ErrorCode.INVALID_URL, codeOf("javascript:alert(1)"))
        assertEquals(ErrorCode.INVALID_URL, codeOf("content://media/1"))
    }

    @Test fun refusesEmptyAndGarbage() {
        assertEquals(ErrorCode.INVALID_URL, codeOf(""))
        assertEquals(ErrorCode.INVALID_URL, codeOf("   "))
        assertEquals(ErrorCode.INVALID_URL, codeOf("not a url at all"))
    }

    @Test fun refusesEmbeddedCredentials() {
        assertEquals(ErrorCode.INVALID_URL, codeOf("https://user:pass@example.com/a.mp3"))
    }

    @Test fun errorMessageIsReadable() {
        try {
            UrlValidator().validate("ftp://x.com/a")
            fail("expected exception")
        } catch (e: MediaEngineException) {
            assertTrue(e.error.message.isNotBlank())
        }
    }
}
