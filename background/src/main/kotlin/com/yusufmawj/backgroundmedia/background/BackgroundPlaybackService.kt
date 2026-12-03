package com.yusufmawj.backgroundmedia.background

import android.content.Intent
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.yusufmawj.backgroundmedia.player.PlayerHolder

/**
 * Foreground media service. It wraps the shared player in one MediaSession, which gives
 * the system notification, the lock-screen controls and Bluetooth/headset buttons.
 * Media3 posts the notification and moves the service to the foreground while playing.
 */
class BackgroundPlaybackService : MediaSessionService() {

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = PlayerHolder.peek()
        if (player == null) {
            // The process was restarted and the engine is not initialized. Nothing to play.
            stopSelf()
            return
        }
        val stop = CommandButton.Builder()
            .setDisplayName("Stop")
            .setIconResId(android.R.drawable.ic_menu_close_clear_cancel)
            .setSessionCommand(SessionCommand(ACTION_STOP, Bundle.EMPTY))
            .build()
        session = MediaSession.Builder(this, player)
            .setId(SESSION_ID)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(SessionCommand(ACTION_STOP, Bundle.EMPTY))
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(commands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == ACTION_STOP) {
                        stopPlaybackAndService()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
                }
            })
            .setCustomLayout(ImmutableList.of(stop))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Stops playback, clears the queue and ends the service so nothing keeps running. */
    private fun stopPlaybackAndService() {
        PlayerHolder.peek()?.let {
            it.stop()
            it.clearMediaItems()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // App swiped away. Keep playing only if something is actively playing.
        val p = PlayerHolder.peek()
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 || p.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.release()
        session = null
        super.onDestroy()
    }

    companion object {
        const val SESSION_ID = "ybme-session"
        const val ACTION_STOP = "com.yusufmawj.backgroundmedia.STOP"
    }
}
