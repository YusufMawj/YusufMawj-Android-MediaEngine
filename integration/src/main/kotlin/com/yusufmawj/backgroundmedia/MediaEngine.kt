package com.yusufmawj.backgroundmedia

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.Player
import com.yusufmawj.backgroundmedia.background.ServiceController
import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaError
import com.yusufmawj.backgroundmedia.core.MediaItemModel
import com.yusufmawj.backgroundmedia.core.PlaybackState
import com.yusufmawj.backgroundmedia.core.UrlValidator
import com.yusufmawj.backgroundmedia.extractors.HttpFetcher
import com.yusufmawj.backgroundmedia.extractors.MediaSourceAdapter
import com.yusufmawj.backgroundmedia.extractors.SourceCapabilities
import com.yusufmawj.backgroundmedia.extractors.SourceRegistry
import com.yusufmawj.backgroundmedia.extractors.UrlConnectionFetcher
import com.yusufmawj.backgroundmedia.player.BackgroundHooks
import com.yusufmawj.backgroundmedia.player.ExoEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Options for [MediaEngine.initialize]. */
data class EngineConfig(
    /** Allow plain http links. Off by default. */
    val allowCleartext: Boolean = false,
    /** Extra adapters. They are tried before the built-in ones. */
    val extraAdapters: List<MediaSourceAdapter> = emptyList(),
    /** Replace the network fetcher used by adapters. Mainly for tests. */
    val fetcher: HttpFetcher? = null,
    /** Start value for the background setting when the app has no saved choice yet. */
    val backgroundPlaybackDefault: Boolean = true,
)

/**
 * Public entry point. One engine per process, one player, one media session.
 * Call [initialize] once, for example in Application.onCreate. All methods are
 * safe to call from any thread.
 */
object MediaEngine {
    private const val PREFS = "ybme_prefs"
    private const val KEY_BG = "background_playback"

    private val lock = Any()
    private var engine: ExoEngine? = null
    private var registry: SourceRegistry? = null
    private var appContext: Context? = null
    private var observer: DefaultLifecycleObserver? = null
    private val notInitialized = MutableStateFlow(
        PlaybackState(error = MediaError(ErrorCode.NOT_INITIALIZED, "Call MediaEngine.initialize(context) first.")),
    )

    /** True after [initialize] and before [release]. */
    val isInitialized: Boolean get() = engine != null

    fun initialize(context: Context, config: EngineConfig = EngineConfig()) {
        synchronized(lock) {
            if (engine != null) return // second call is a no-op: never a duplicate engine or session
            val app = context.applicationContext
            appContext = app
            val validator = UrlValidator(config.allowCleartext)
            val fetcher = config.fetcher ?: UrlConnectionFetcher(validator)
            val defaults = SourceRegistry.default(fetcher, validator)
            val reg = SourceRegistry(config.extraAdapters + defaults.adapterList(), validator)
            registry = reg
            val bg = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_BG, config.backgroundPlaybackDefault)
            val created = onMainBlocking { ExoEngine(app, reg, bg) }
            engine = created
            BackgroundHooks.onPlaybackRequested = { ServiceController.start(it) }
            BackgroundHooks.onStopRequested = { ServiceController.stop(it) }
            val obs = object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) = created.onAppBackgrounded()
                override fun onStart(owner: LifecycleOwner) = created.onAppForegrounded()
            }
            observer = obs
            Handler(Looper.getMainLooper()).post { ProcessLifecycleOwner.get().lifecycle.addObserver(obs) }
        }
    }

    /** Plays one item. Unsupported or invalid links publish a clear error in [observePlaybackState]. */
    fun play(item: MediaItemModel) = withEngine { it.play(item) }

    /** Convenience for a plain link. */
    fun play(url: String, title: String? = null) = play(MediaItemModel(url = url, title = title))

    fun playQueue(items: List<MediaItemModel>, startIndex: Int = 0) = withEngine { it.playQueue(items, startIndex) }
    fun pause() = withEngine { it.pause() }
    fun resume() = withEngine { it.resume() }
    fun stop() = withEngine { it.stop() }
    fun seekTo(positionMs: Long) = withEngine { it.seekTo(positionMs) }
    fun next() = withEngine { it.next() }
    fun previous() = withEngine { it.previous() }

    /**
     * Turns background playback on or off. The choice is saved. When it is off, playback
     * pauses as soon as the app is no longer visible. When it is on, it keeps playing
     * with the screen off or another app in front.
     */
    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean(KEY_BG, enabled)?.apply()
        withEngine { it.setBackgroundPlayback(enabled) }
    }

    fun isBackgroundPlaybackEnabled(): Boolean = engine?.backgroundPlaybackEnabled ?: true

    /** Current state as a StateFlow. Before [initialize] it holds a NOT_INITIALIZED error. */
    fun observePlaybackState(): StateFlow<PlaybackState> = engine?.state ?: notInitialized

    /** What each built-in source supports, for showing a "supported sources" screen. */
    fun sourceCapabilities(): List<SourceCapabilities> = registry?.capabilities() ?: emptyList()

    /**
     * The shared player, for attaching a PlayerView. Use only from the main thread and do not
     * release it yourself. Returns null before [initialize].
     */
    fun player(): Player? = engine?.player

    /** Stops playback, ends the service and frees the player. Call [initialize] again to reuse. */
    fun release() {
        synchronized(lock) {
            val e = engine ?: return
            e.stop()
            e.release()
            observer?.let { o -> Handler(Looper.getMainLooper()).post { ProcessLifecycleOwner.get().lifecycle.removeObserver(o) } }
            observer = null
            engine = null
            registry = null
            BackgroundHooks.onPlaybackRequested = null
            BackgroundHooks.onStopRequested = null
        }
    }

    private inline fun withEngine(block: (ExoEngine) -> Unit) {
        val e = engine ?: return
        block(e)
    }

    private fun <T> onMainBlocking(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        var result: Result<T>? = null
        val latch = java.util.concurrent.CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            result = runCatching(block)
            latch.countDown()
        }
        latch.await()
        return result!!.getOrThrow()
    }
}
