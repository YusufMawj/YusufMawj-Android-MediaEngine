package com.yusufmawj.backgroundmedia.background

import android.content.Context
import android.content.Intent

/** Starts and stops the playback service. Called from the engine on the main thread. */
object ServiceController {
    fun start(context: Context) {
        try {
            context.startService(Intent(context, BackgroundPlaybackService::class.java))
        } catch (e: IllegalStateException) {
            // Android refuses background starts. If the app is not visible and the session
            // is already running, Media3 keeps the existing service alive, so this is safe to ignore.
        } catch (e: SecurityException) {
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, BackgroundPlaybackService::class.java))
    }
}
