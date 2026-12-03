package com.yusufmawj.backgroundmedia.sample

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.yusufmawj.backgroundmedia.MediaEngine
import kotlinx.coroutines.launch

/** Minimal host app. Paste a direct audio link, an RSS feed or an archive.org item and press Play. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 48, 32, 32) }
        val url = EditText(this).apply { hint = "https://example.com/audio.mp3" }
        val status = TextView(this)
        val bg = CheckBox(this).apply {
            text = "Background playback"
            isChecked = MediaEngine.isBackgroundPlaybackEnabled()
            setOnCheckedChangeListener { _, on -> MediaEngine.setBackgroundPlaybackEnabled(on) }
        }
        fun button(label: String, action: () -> Unit) = Button(this).apply {
            text = label
            setOnClickListener { action() }
        }
        root.addView(url, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        root.addView(button("Play") { MediaEngine.play(url.text.toString()) })
        root.addView(button("Pause") { MediaEngine.pause() })
        root.addView(button("Resume") { MediaEngine.resume() })
        root.addView(button("Stop") { MediaEngine.stop() })
        root.addView(bg)
        root.addView(status)
        setContentView(root)

        lifecycleScope.launch {
            MediaEngine.observePlaybackState().collect { s ->
                status.text = buildString {
                    append(s.status).append(" ").append(s.item?.title ?: "")
                    if (s.sourceName != null) append("\nSource: ").append(s.sourceName)
                    append("\n").append(s.positionMs / 1000).append("s")
                    if (s.durationMs > 0) append(" / ").append(s.durationMs / 1000).append("s")
                    if (s.reconnecting) append("\nReconnecting...")
                    s.error?.let { append("\nError: ").append(it.message) }
                }
            }
        }
    }
}
