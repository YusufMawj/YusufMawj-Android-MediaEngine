# API reference

## `MediaEngine` (package `com.yusufmawj.backgroundmedia`)

| Member | Description |
|---|---|
| `initialize(context, config = EngineConfig())` | Once per process, main thread. Later calls do nothing. |
| `play(item: MediaItemModel)` / `play(url, title?)` | Resolve and play one item. Errors appear in the state. |
| `playQueue(items, startIndex = 0)` | Play a list. Next/previous follow the list. |
| `pause()` / `resume()` / `stop()` | Pause, continue, stop and clear the queue (ends the service). |
| `seekTo(positionMs)` | Ignored when the source is not seekable (live). |
| `next()` / `previous()` | Ignored when there is no next/previous item. |
| `setBackgroundPlaybackEnabled(Boolean)` | Saved setting. |
| `isBackgroundPlaybackEnabled()` | Current value. |
| `observePlaybackState(): StateFlow<PlaybackState>` | Live state. Before `initialize` it holds a `NOT_INITIALIZED` error. |
| `sourceCapabilities(): List<SourceCapabilities>` | What each source supports. |
| `player(): Player?` | Shared Media3 player for a `PlayerView`. |
| `release()` | Stop everything and free the player. |
| `isInitialized` | Whether `initialize` ran. |

## `EngineConfig`
`allowCleartext` (false), `extraAdapters` (empty), `fetcher` (default HttpURLConnection), `backgroundPlaybackDefault` (true).

## `PlaybackState`
`status` (IDLE, BUFFERING, PLAYING, PAUSED, ENDED, ERROR), `item`, `sourceName`, `positionMs`, `durationMs` (-1 unknown), `bufferedPositionMs`, `isLive`, `controls` (`canSeek`, `canNext`, `canPrevious`), `pauseReason` (NONE, USER, AUDIO_FOCUS_LOSS, AUDIO_BECOMING_NOISY, BACKGROUND_DISABLED), `backgroundPlaybackEnabled`, `reconnecting`, `error`.

## `MediaError`
`code` (INVALID_URL, INSECURE_URL, UNSUPPORTED_SOURCE, SOURCE_UNAVAILABLE, STREAM_EXPIRED, NETWORK, PARSE_FAILED, PLAYBACK_FAILED, NOT_INITIALIZED), `message` (clear text), `retryable`.

## `MediaSourceAdapter` (package `...extractors`)
`supports(url)`, `extractMetadata(url)`, `resolvePlaybackSource(url)`, `getStreamInformation(url)`, `getSourceCapabilities()`. Methods may block on the network and throw `MediaEngineException`.

Built in: `DirectMediaAdapter`, `RssFeedAdapter` (`#episode=N`), `InternetArchiveAdapter` (`/details/<id>`), `UnsupportedSourceAdapter` (YouTube).
