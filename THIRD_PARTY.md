# Third-party components

| Component | Purpose | License |
|---|---|---|
| yt-dlp | Link analysis and downloading | Unlicense |
| youtubedl-android (junkfood02 fork) | Android wrapper for yt-dlp | GPL-3.0 |
| FFmpeg (via youtubedl-android `ffmpeg` module) | Merge / convert audio and video | LGPL-2.1+ / GPL builds |
| Python for Android runtime (bundled by the wrapper) | Runs yt-dlp | PSF |
| AndroidX, Jetpack Compose, Material 3, Room, DataStore | App framework | Apache-2.0 |
| Kotlin, kotlinx.coroutines | Language / concurrency | Apache-2.0 |
| Coil | Thumbnail loading | Apache-2.0 |

**Important:** the youtubedl-android wrapper is GPL-3.0. Distributing an APK that includes it
means the combined app must comply with the GPL (provide source under a GPL-compatible license).
Choose the project license accordingly before publishing, and verify each component's license
at the versions you ship.
