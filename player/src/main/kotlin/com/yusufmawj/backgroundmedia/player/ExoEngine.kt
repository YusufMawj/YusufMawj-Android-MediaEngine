package com.yusufmawj.backgroundmedia.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.yusufmawj.backgroundmedia.core.Controls
import com.yusufmawj.backgroundmedia.core.ErrorCode
import com.yusufmawj.backgroundmedia.core.MediaEngineException
import com.yusufmawj.backgroundmedia.core.MediaError
import com.yusufmawj.backgroundmedia.core.MediaItemModel
import com.yusufmawj.backgroundmedia.core.PauseReason
import com.yusufmawj.backgroundmedia.core.PlaybackController
import com.yusufmawj.backgroundmedia.core.PlaybackState
import com.yusufmawj.backgroundmedia.core.PlaybackStatus
import com.yusufmawj.backgroundmedia.core.StatusMapping
import com.yusufmawj.backgroundmedia.extractors.SourceRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Drives the shared ExoPlayer. Publishes [PlaybackState], resolves sources through the
 * [SourceRegistry], retries after network drops and reacts to the app going to the background.
 * All public methods are safe to call from any thread.
 */
class ExoEngine(
    context: Context,
    private val registry: SourceRegistry,
    @Volatile var backgroundPlaybackEnabled: Boolean = true,
    private val maxRetries: Int = 5,
) : PlaybackController {

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val player = PlayerHolder.getOrCreate(app, registry)

    private val _state = MutableStateFlow(PlaybackState(backgroundPlaybackEnabled = backgroundPlaybackEnabled))
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var lastReason: PauseReason = PauseReason.NONE
    private var retryCount = 0
    private var retryJob: Job? = null
    private var tickJob: Job? = null
    private var loadJob: Job? = null
    private var currentModel: MediaItemModel? = null
    private var sourceName: String? = null
    private var error: MediaError? = null
    private var inBackground = false

    private val listener = object : Player.Listener {
        override fun onEvents(p: Player, events: Player.Events) = publish()

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            lastReason = StatusMapping.pauseReason(playWhenReady, reason)
            if (playWhenReady) error = null
            publish()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                retryCount = 0
                error = null
                _state.value = _state.value.copy(reconnecting = false)
            }
            updateTicker()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) = updateTicker()

        override fun onPlayerError(e: PlaybackException) {
            val mapped = ErrorMapper.fromPlayback(e.errorCode)
            if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                player.seekToDefaultPosition()
                player.prepare()
                return
            }
            if (mapped.retryable && retryCount < maxRetries) {
                scheduleRetry()
            } else {
                error = mapped.copy(retryable = false)
                publish()
            }
        }
    }

    private val connectivity = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            onMain { if (retryJob?.isActive == true) retryNow() }
        }
    }

    init {
        onMainBlocking {
            player.addListener(listener)
            player.setPauseAtEndOfMediaItems(false)
            try {
                connectivity?.registerDefaultNetworkCallback(networkCallback)
            } catch (_: Exception) {
                // Missing permission or restricted profile. Retries then rely on the backoff timer only.
            }
        }
    }

    // ---- PlaybackController -------------------------------------------------

    override fun play(item: MediaItemModel) = playQueue(listOf(item), 0)

    override fun playQueue(items: List<MediaItemModel>, startIndex: Int) {
        loadJob?.cancel()
        loadJob = scope.launch {
            try {
                require(items.isNotEmpty()) { "The queue is empty." }
                _state.value = _state.value.copy(status = PlaybackStatus.BUFFERING, error = null, reconnecting = false)
                val built = withContext(Dispatchers.IO) { items.map { prepareItem(it) } }
                error = null
                retryCount = 0
                retryJob?.cancel()
                currentModel = items.getOrNull(startIndex.coerceIn(0, items.lastIndex))
                sourceName = built.getOrNull(startIndex.coerceIn(0, items.lastIndex))?.second
                player.setMediaItems(built.map { it.first }, startIndex.coerceIn(0, items.lastIndex), C.TIME_UNSET)
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, inBackground)
                    .build()
                player.prepare()
                player.play()
                BackgroundHooks.onPlaybackRequested?.invoke(app)
            } catch (e: MediaEngineException) {
                fail(e.error)
            } catch (e: IllegalArgumentException) {
                fail(MediaError(ErrorCode.INVALID_URL, e.message ?: "Invalid request."))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                fail(MediaError(ErrorCode.PLAYBACK_FAILED, "Could not start playback."))
            }
        }
    }

    /** Runs the blocking resolve and builds a Media3 item. Returns the item and the source name. */
    private fun prepareItem(model: MediaItemModel): Pair<MediaItem, String> {
        val adapter = registry.requireAdapter(model.url)
        val source = registry.resolve(model.url)
        val caps = adapter.getSourceCapabilities()
        val meta = if (model.title == null) {
            runCatching { adapter.extractMetadata(model.url) }.getOrNull()
        } else {
            null
        }
        val uri = if (caps.needsResolution) {
            PlayerHolder.resolvable.add(model.url)
            model.url
        } else {
            source.url
        }
        val md = MediaMetadata.Builder()
            .setTitle(model.title ?: meta?.title ?: model.url.substringAfterLast('/'))
            .setArtist(model.artist ?: meta?.artist)
            .setArtworkUri((model.artworkUrl ?: meta?.artworkUrl)?.let { Uri.parse(it) })
            .setStation(caps.sourceName)
            .build()
        val item = MediaItem.Builder()
            .setMediaId(model.id)
            .setUri(uri)
            .setMimeType(model.mimeType ?: source.mimeType)
            .setMediaMetadata(md)
            .build()
        return item to caps.sourceName
    }

    override fun pause() = onMain { player.pause() }

    override fun resume() = onMain {
        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) player.prepare()
        if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
        error = null
        player.play()
    }

    override fun stop() = onMain {
        loadJob?.cancel()
        retryJob?.cancel()
        retryCount = 0
        error = null
        player.stop()
        player.clearMediaItems()
        currentModel = null
        sourceName = null
        lastReason = PauseReason.NONE
        publish()
        BackgroundHooks.onStopRequested?.invoke(app)
    }

    override fun seekTo(positionMs: Long) = onMain {
        if (player.isCurrentMediaItemSeekable) player.seekTo(positionMs.coerceAtLeast(0))
    }

    override fun next() = onMain { if (player.hasNextMediaItem()) player.seekToNextMediaItem() }
    override fun previous() = onMain { if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() }

    // ---- Background handling ------------------------------------------------

    /** Call when the app has no visible UI (screen off, another app in front). */
    fun onAppBackgrounded() = onMain {
        inBackground = true
        if (!backgroundPlaybackEnabled && player.playWhenReady) {
            player.pause()
            lastReason = PauseReason.BACKGROUND_DISABLED
            publish()
        }
        // Video frames are not needed while nothing is visible. Dropping the video track saves battery.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
        publish()
    }

    /** Call when the app is visible again. Playback continues from the same position. */
    fun onAppForegrounded() = onMain {
        inBackground = false
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false).build()
        publish()
    }

    fun setBackgroundPlayback(enabled: Boolean) = onMain {
        backgroundPlaybackEnabled = enabled
        if (!enabled && inBackground && player.playWhenReady) {
            player.pause()
            lastReason = PauseReason.BACKGROUND_DISABLED
        }
        publish()
    }

    // ---- Internals ----------------------------------------------------------

    private fun fail(e: MediaError) {
        error = e
        publish()
    }

    private fun scheduleRetry() {
        retryJob?.cancel()
        retryCount++
        val backoff = minOf(1_000L shl (retryCount - 1), 16_000L)
        _state.value = _state.value.copy(
            status = PlaybackStatus.BUFFERING,
            reconnecting = true,
            error = null,
        )
        retryJob = scope.launch {
            delay(backoff)
            retryNow()
        }
    }

    private fun retryNow() {
        retryJob?.cancel()
        // Force a fresh link: expired URLs are the common cause of an HTTP error mid-stream.
        player.currentMediaItem?.localConfiguration?.uri?.toString()?.let { registry.invalidate(it) }
        player.prepare()
        player.play()
    }

    private fun publish() {
        val p = player
        val hasError = error != null
        val status = StatusMapping.status(p.playbackState, p.playWhenReady, hasError)
        val duration = if (p.duration == C.TIME_UNSET) -1L else p.duration
        val live = p.isCurrentMediaItemLive
        _state.value = PlaybackState(
            status = if (_state.value.reconnecting && !hasError && status != PlaybackStatus.PLAYING) PlaybackStatus.BUFFERING else status,
            item = if (p.mediaItemCount == 0) null else currentModel ?: p.currentMediaItem?.let { MediaItemModel(url = it.localConfiguration?.uri?.toString() ?: "", id = it.mediaId) },
            sourceName = sourceName,
            positionMs = p.currentPosition.coerceAtLeast(0),
            durationMs = duration,
            bufferedPositionMs = p.bufferedPosition.coerceAtLeast(0),
            isLive = live,
            controls = Controls(
                canSeek = p.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) && p.isCurrentMediaItemSeekable,
                canNext = p.hasNextMediaItem(),
                canPrevious = p.hasPreviousMediaItem(),
            ),
            pauseReason = lastReason,
            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
            reconnecting = _state.value.reconnecting && p.playbackState != Player.STATE_READY,
            error = error,
        )
        updateTicker()
    }

    private fun updateTicker() {
        val need = player.isPlaying
        if (need && tickJob?.isActive != true) {
            tickJob = scope.launch {
                while (isActive) {
                    delay(1_000)
                    _state.value = _state.value.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0),
                        bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0),
                    )
                }
            }
        } else if (!need) {
            tickJob?.cancel()
            tickJob = null
        }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private fun onMainBlocking(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else {
            val latch = java.util.concurrent.CountDownLatch(1)
            main.post { try { block() } finally { latch.countDown() } }
            latch.await()
        }
    }

    /** Releases the player and every callback. The engine cannot be used afterwards. */
    fun release() = onMain {
        loadJob?.cancel(); retryJob?.cancel(); tickJob?.cancel()
        try { connectivity?.unregisterNetworkCallback(networkCallback) } catch (_: Exception) {}
        player.removeListener(listener)
        scope.cancel()
        PlayerHolder.release()
    }
}

/** Lets the background module react to the engine without a circular module dependency. */
object BackgroundHooks {
    @Volatile var onPlaybackRequested: ((Context) -> Unit)? = null
    @Volatile var onStopRequested: ((Context) -> Unit)? = null
}
