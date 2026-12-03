# Yusuf Background Media Engine (YBME)

Reusable Android library for background audio and video playback of **legally supported media sources**.
Built on AndroidX Media3 (ExoPlayer, MediaSession, MediaSessionService). Kotlin, Apache-2.0.

Package: `com.yusufmawj.backgroundmedia`

## What it does

- Keeps playback going with the screen off, on the lock screen and when another app is in front.
- One shared player and one media session per process. No duplicate sessions.
- System notification and lock-screen controls (play, pause, stop, seek, next, previous), only the ones the current source supports.
- Audio focus, phone calls, headphone unplug (pauses), Bluetooth/headset buttons through MediaSession.
- Background playback setting (saved). When off, playback pauses when the app is no longer visible.
- Drops the video track while the app is not visible (saves battery) and brings it back on return, same position.
- Retries after network drops with backoff and a fresh stream link.
- Source adapters: direct links (mp3, m4a, mp4, HLS, DASH...), RSS/podcast feeds, Internet Archive items.

## Not supported, on purpose

**YouTube.** Its terms restrict playback outside its official players. This library does not bypass YouTube Premium, DRM, authentication or anti-bot checks, and it does not promise YouTube background playback. A YouTube link returns a clear `UNSUPPORTED_SOURCE` error. See [ARCHITECTURE.md](ARCHITECTURE.md#source-restrictions).

## Quick start

```kotlin
// Application.onCreate
MediaEngine.initialize(this)

// Anywhere
MediaEngine.play("https://example.com/talk.mp3")
MediaEngine.pause()
MediaEngine.resume()
MediaEngine.stop()
lifecycleScope.launch { MediaEngine.observePlaybackState().collect { render(it) } }
```

See [INSTALLATION.md](INSTALLATION.md) and [INTEGRATION_GUIDE.md](INTEGRATION_GUIDE.md).

## Verification status (read this)

| Level | Status |
|---|---|
| Unit tests on JVM (adapters, validation, mappings, caching, errors) | Run in GitHub Actions on every push |
| Robolectric tests of the public API (init, settings, error states) | Run in GitHub Actions |
| AAR and sample app build | Built in GitHub Actions |
| Screen-off, lock-screen, call, headphone, network-drop behaviour on a real phone | **NOT TESTED.** No physical Android device was available. Do not treat these as verified. |

The per-scenario table is in [ARCHITECTURE.md](ARCHITECTURE.md#test-matrix).

## Requirements

minSdk 26 (Android 8.0), compileSdk 34, Java 17, Media3 1.3.1.

## License

Apache License 2.0 for the code in this repository. Dependencies keep their own licenses (Media3: Apache-2.0, kotlinx.coroutines: Apache-2.0). NewPipeExtractor is GPLv3 and is **not** used or copied here.

## Ecosystem audit (Phase 1)
See [docs/ecosystem-audit](docs/ecosystem-audit/): THIRD_PARTY_DEPENDENCIES, DEPENDENCY_LICENSE_AUDIT, TRANSITIVE_DEPENDENCIES, SECURITY_AUDIT, REPLACEMENT_ROADMAP, PHASE2_PLAN.
