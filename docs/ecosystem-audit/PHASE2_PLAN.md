# Phase 2 Plan: Module Structure

Proposal only. Nothing is implemented. Group `com.yusufmawj`, Apache-2.0 for new code (NewPipeExtractor stays GPL and separate).

## Mapping of proposed modules to what exists
| Proposed | Artifact | Relation to YBME v0.1.0 | Priority |
|---|---|---|---|
| A Core | yusuf-core | = YBME `core` (exists) | done, extend |
| B MediaEngine | yusuf-media | = YBME `player` (exists, Media3 wrapper); add AudioEncoder | P1 |
| C BackgroundEngine | yusuf-background | = YBME `background` (exists; NOT device-tested) | P1 (device test first) |
| D Extractor | yusuf-extractor | YBME `extractors` is JVM, direct-URL only. Add ExtractorEngine interface; app adapter for NewPipeExtractor lives in the app, GPL | P1 |
| E Network | yusuf-network | new, HttpURLConnection | P2 |
| F Storage | yusuf-storage | new (settings, backup, SAF) | P3 |
| G Downloader | yusuf-downloader | new; app worker is building downloads in 0.23.0, avoid overlap | P3, coordinate |
| H UI | yusuf-ui | new; app worker is building immersive player UI in 0.24.0 | P4, coordinate |
| I Security | yusuf-security | new (crypto stays platform JCA) | P3 |
| J Updater | yusuf-updater | new; must verify signatures | P4 |
| (extra) integration | yusuf-integration | = YBME `integration` | exists |

## Rules
- Modules depend downward only (core at bottom); no module imports the app.
- Third-party code allowed only behind an interface in one adapter module, listed in a dependency policy (allowed licenses: Apache-2.0, MIT, BSD, MPL-2.0 with care; GPL/LGPL only in app-level adapters with documented reason).
- CI: tests, SBOM, license check, OSV scan (the Audit workflow is the seed).
- Reality of testing: GitHub Actions only (JVM + Robolectric). Device behavior is NOT tested until run on a physical device.

## Open decisions for the user
1. Approve the roadmap classification (especially: keep NewPipeExtractor isolated, replace OkHttp or not).
2. LAME: switch to MediaCodec AAC or keep MP3 via isolated LAME.
3. Should `yusuf-*` live in one multi-module repo (proposed: the existing YBME repo, renamed later) or separate repos?
4. Priority between G/H and the app worker's 0.23.0/0.24.0.
