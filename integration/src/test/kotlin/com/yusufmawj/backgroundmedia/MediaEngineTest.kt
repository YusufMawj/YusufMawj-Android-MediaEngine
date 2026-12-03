package com.yusufmawj.backgroundmedia

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.PlaybackState
import com.yusufmawj.backgroundmedia.core.PlaybackStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaEngineTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        MediaEngine.release()
        context.getSharedPreferences("ybme_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After fun tearDown() {
        MediaEngine.release()
    }

    private fun awaitError(): PlaybackState {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val s = MediaEngine.observePlaybackState().value
            if (s.error != null) return s
            Thread.sleep(20)
        }
        return MediaEngine.observePlaybackState().value
    }

    @Test fun beforeInitializeStateSaysSo() {
        assertFalse(MediaEngine.isInitialized)
        assertEquals(ErrorCode.NOT_INITIALIZED, MediaEngine.observePlaybackState().value.error?.code)
        MediaEngine.play("https://example.com/a.mp3") // must not crash
    }

    @Test fun initializeStartsIdleWithBackgroundOn() {
        MediaEngine.initialize(context)
        assertTrue(MediaEngine.isInitialized)
        val s = MediaEngine.observePlaybackState().value
        assertEquals(PlaybackStatus.IDLE, s.status)
        assertTrue(s.backgroundPlaybackEnabled)
        assertNotNull(MediaEngine.player())
    }

    @Test fun secondInitializeKeepsTheSamePlayer() {
        MediaEngine.initialize(context)
        val first = MediaEngine.player()
        MediaEngine.initialize(context)
        assertSame(first, MediaEngine.player())
    }

    @Test fun backgroundSettingIsSaved() {
        MediaEngine.initialize(context)
        MediaEngine.setBackgroundPlaybackEnabled(false)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(MediaEngine.isBackgroundPlaybackEnabled())
        assertFalse(MediaEngine.observePlaybackState().value.backgroundPlaybackEnabled)
        MediaEngine.release()
        MediaEngine.initialize(context)
        assertFalse(MediaEngine.isBackgroundPlaybackEnabled())
    }

    @Test fun youtubeLinkGivesClearUnsupportedError() {
        MediaEngine.initialize(context)
        MediaEngine.play("https://www.youtube.com/watch?v=abc")
        val s = awaitError()
        assertEquals(PlaybackStatus.ERROR, s.status)
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, s.error?.code)
        assertTrue(s.error!!.message.contains("YouTube"))
    }

    @Test fun cleartextLinkIsRefused() {
        MediaEngine.initialize(context)
        MediaEngine.play("http://example.com/a.mp3")
        assertEquals(ErrorCode.INSECURE_URL, awaitError().error?.code)
    }

    @Test fun unknownLinkIsRefusedWithSupportedList() {
        MediaEngine.initialize(context)
        MediaEngine.play("https://example.com/some/page")
        val s = awaitError()
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, s.error?.code)
        assertTrue(s.error!!.message.contains("Direct link"))
    }

    @Test fun stopWhenNothingPlayingIsSafe() {
        MediaEngine.initialize(context)
        MediaEngine.stop()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(PlaybackStatus.IDLE, MediaEngine.observePlaybackState().value.status)
    }

    @Test fun releaseThenUseDoesNotCrash() {
        MediaEngine.initialize(context)
        MediaEngine.release()
        MediaEngine.pause()
        MediaEngine.seekTo(1000)
        assertFalse(MediaEngine.isInitialized)
    }
}
