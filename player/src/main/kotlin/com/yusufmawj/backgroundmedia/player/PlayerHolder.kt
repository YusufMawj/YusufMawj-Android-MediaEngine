package com.yusufmawj.backgroundmedia.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.yusufmawj.backgroundmedia.extractors.SourceRegistry
import java.util.concurrent.ConcurrentHashMap

/**
 * Owns the single ExoPlayer for the process. The engine and the background service
 * both use this instance, so there is never a second player or a second session.
 */
object PlayerHolder {
    private val lock = Any()
    @Volatile private var player: ExoPlayer? = null

    /** Original URLs that must be resolved by an adapter every time the network layer opens them. */
    internal val resolvable: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** The current player, or null if the engine is not initialized or was released. */
    fun peek(): ExoPlayer? = player

    fun getOrCreate(context: Context, registry: SourceRegistry): ExoPlayer {
        player?.let { return it }
        synchronized(lock) {
            player?.let { return it }
            val app = context.applicationContext
            val http = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(false)
                .setConnectTimeoutMs(10_000)
                .setReadTimeoutMs(10_000)
            val resolving = ResolvingDataSource.Factory(http) { spec ->
                val original = spec.uri.toString()
                if (original in resolvable) {
                    val resolved = try {
                        registry.resolve(original)
                    } catch (e: com.yusufmawj.backgroundmedia.core.MediaEngineException) {
                        throw java.io.IOException(e.error.message, e)
                    }
                    spec.buildUpon().setUri(android.net.Uri.parse(resolved.url)).build()
                } else {
                    spec
                }
            }
            val created = ExoPlayer.Builder(app)
                .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(app, resolving)))
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    /* handleAudioFocus = */ true,
                )
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()
            player = created
            return created
        }
    }

    fun release() {
        synchronized(lock) {
            player?.release()
            player = null
            resolvable.clear()
        }
    }
}
