# Architecture

```
integration  MediaEngine facade, EngineConfig, app-lifecycle hook, saved setting
background   BackgroundPlaybackService (MediaSessionService), Stop action, service start/stop
player       PlayerHolder (single ExoPlayer), ExoEngine (state, retries, background), ErrorMapper
extractors   MediaSourceAdapter, SourceRegistry (cache), Direct / RSS / Internet Archive / Unsupported
core         models, PlaybackState, errors, UrlValidator, StatusMapping (no Android)
```

Dependencies point down: integration → background → player → extractors → core.

## Key decisions

- **One player, one session.** `PlayerHolder` creates a single ExoPlayer per process. The service builds one `MediaSession` around it (`setId("ybme-session")`). `initialize` twice is a no-op.
- **Media3 owns the notification.** `MediaSessionService` posts the media notification and moves the service to the foreground while playing. Lock-screen and Bluetooth controls come from the session. Buttons shown depend on the player's available commands, so a live stream shows no seek and a single item shows no next/previous.
- **Foreground service type** `mediaPlayback` with `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (needed on Android 14+).
- **Audio focus** is handled by ExoPlayer (`handleAudioFocus = true`). Calls and other apps pause playback (`pauseReason = AUDIO_FOCUS_LOSS`). Unplugging headphones pauses it (`setHandleAudioBecomingNoisy`).
- **Stream resolution on the loader thread.** Sources that need it (`needsResolution`) are opened through a `ResolvingDataSource`, so an expired link is re-resolved when ExoPlayer reopens it. Direct links bypass this.
- **Metadata is separate from playback.** `extractMetadata` and `resolvePlaybackSource` are different calls. Resolved links are cached with a TTL and dropped on error.
- **Battery.** No screen wake lock, no keep-screen-on. The video track is disabled while the app is not visible. Position updates tick once a second and only while playing. Wake mode is network only (needed to keep streaming with the CPU asleep).
- **Network recovery.** On a network or HTTP error the engine retries up to 5 times (1, 2, 4, 8, 16 s), invalidates the cached link and also retries when the system reports a network. The state shows `reconnecting = true`.
- **Security.** Only http/https, https by default, no embedded credentials, XML parsing with DTDs disabled, response size cap. No secrets are stored. The only saved value is the background on/off flag.

## Source restrictions

| Source | Status |
|---|---|
| Direct links to audio/video files, HLS, DASH | Supported. Seek works when the server allows range requests. |
| RSS / podcast enclosures | Supported. Plays the newest item or `#episode=N`. Respect each publisher's terms. |
| Internet Archive `/details/<id>` | Supported for items with an audio or video file. Lending-restricted items fail with a clear error. |
| YouTube (youtube.com, youtu.be, music.youtube.com) | **Not supported.** Returns `UNSUPPORTED_SOURCE`. No bypass of Premium, DRM, sign-in or anti-bot checks. Official playback only. |
| DRM-protected streams | Not supported. |

NewPipeExtractor (GPLv3) was studied as a reference for the adapter idea. No code was copied or linked, because GPLv3 would not fit an Apache-2.0 library. A host app that decides to use it takes on GPL obligations and YouTube's terms itself, and can add it as its own adapter.

## Test matrix

Status: PASS = automated test in CI. NOT TESTED = needs a physical device, none was available.

| # | Scenario | Status | Notes |
|---|---|---|---|
| 1 | Play a supported source | Partly: source resolution and API state PASS in CI. Real ExoPlayer playback NOT TESTED | |
| 2 | Lock the screen | NOT TESTED | Design: service + session + no wake-lock dependency on UI |
| 3 | Playback continues after lock | NOT TESTED | |
| 4 | Switch to another app | NOT TESTED | Lifecycle hook only drops the video track |
| 5 | Playback continues in other app | NOT TESTED | |
| 6 | Pause from lock screen | NOT TESTED | |
| 7 | Resume from notification | NOT TESTED | |
| 8 | Headphones unplugged | NOT TESTED | Uses Media3 noisy-audio handling; reason mapping PASS in JVM test |
| 9 | Incoming call | NOT TESTED | Uses Media3 audio focus; reason mapping PASS in JVM test |
| 10 | Network interruption recovery | NOT TESTED | Error classification (retryable, fresh link) PASS in JVM test; retry loop not run against a real drop |
| 11 | Stop and service cleanup | Partly: stop on idle/release PASS (Robolectric). Service teardown NOT TESTED | |
| 12 | Unsupported source gives clear error | PASS | YouTube, unknown link, http, invalid scheme |
