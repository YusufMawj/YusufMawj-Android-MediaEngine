# Integration guide

## 1. Initialize once

```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        MediaEngine.initialize(
            this,
            EngineConfig(allowCleartext = false, backgroundPlaybackDefault = true),
        )
    }
}
```

Call it on the main thread. A second call does nothing, so there is never a second player.

## 2. Ask for the notification permission (Android 13+)

```kotlin
if (Build.VERSION.SDK_INT >= 33) {
    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
}
```

## 3. Play and control

```kotlin
MediaEngine.play(MediaItemModel(url = "https://example.com/talk.mp3", title = "Talk", artist = "Ann"))
MediaEngine.playQueue(listOf(item1, item2), startIndex = 0)
MediaEngine.pause(); MediaEngine.resume(); MediaEngine.seekTo(30_000)
MediaEngine.next(); MediaEngine.previous(); MediaEngine.stop()
```

## 4. Observe state

```kotlin
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        MediaEngine.observePlaybackState().collect { s ->
            title.text = s.item?.title
            progress.max = s.durationMs.toInt(); progress.progress = s.positionMs.toInt()
            error.text = s.error?.message          // clear text, safe to show
            next.isEnabled = s.controls.canNext
        }
    }
}
```

## 5. Background setting

```kotlin
switch.setOnCheckedChangeListener { _, on -> MediaEngine.setBackgroundPlaybackEnabled(on) }
```

The value is saved. Off means playback pauses when the app is no longer visible (`pauseReason = BACKGROUND_DISABLED`).

## 6. Video

```kotlin
playerView.player = MediaEngine.player()   // main thread; do not release it yourself
```

The video track is switched off while the app is not visible and comes back on return.

## 7. Add your own source

```kotlin
class MySource : MediaSourceAdapter { /* supports, extractMetadata, resolvePlaybackSource, ... */ }
MediaEngine.initialize(this, EngineConfig(extraAdapters = listOf(MySource())))
```

Only add a source you have the right to play in the background. Set `needsResolution = true` in its capabilities if its stream links expire, so they are resolved on every network open.

## Stopping

`MediaEngine.stop()` stops playback, clears the queue and stops the service. `MediaEngine.release()` also frees the player.

A complete runnable example is in `sample/`.
