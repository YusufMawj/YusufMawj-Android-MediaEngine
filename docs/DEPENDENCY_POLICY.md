# Dependency Policy

Applies to all YusufMawj library modules (proposed group `com.yusufmawj`).

## Allowed
- Android platform libraries: Media3, AndroidX, Kotlin stdlib/coroutines. Always wrapped behind a YusufMawj interface at module boundaries.
- Licenses: Apache-2.0, MIT, BSD-2/3, ISC. MPL-2.0 only unmodified, with attribution.

## Restricted (app-level adapter only, with a written reason)
- GPL/LGPL/AGPL code (for example NewPipeExtractor, GPLv3; LAME, LGPL). Never linked into an Apache-2.0 library module. Kept in an adapter module or the app, behind an interface, and documented in the license audit.
- Proprietary SDKs (Google Play services for Cast): optional module only, absent from the F-Droid flavor.

## Rules
1. Every new third-party dependency needs an entry in THIRD_PARTY_DEPENDENCIES with license, purpose and replacement note, added in the same change.
2. No dependency from an unpinned source. Prefer Maven Central or Google Maven. JitPack only with a pinned version and checksum verification.
3. Known HIGH or CRITICAL OSV findings block a release unless a written exception exists.
4. Removing or replacing a dependency needs: both flavors build, tests pass, and a physical-device playback check. Not claimed until verified on a device.
5. Source adapters for any service respect that service's terms, DRM and access control. No bypasses.
6. Re-run the Audit workflow before each release and update the audit docs.
