# SYMPHONY Desktop

The Windows companion for SYMPHONY. This branch is based on Android `main` v3.5. Platform-specific code remains Windows-native while Android main is the source of truth for features and dependency versions.

## Current Windows preview — Android v3.5 baseline

- Compose Desktop interface with artwork-first Flow, Home, Discover, Queue, Now Playing, Lyrics, Downloads, Statistics, Library, Favorites, Sound Lab and Settings.
- Local MP3, WAV and AIFF import, embedded metadata/artwork, persistent library paths and favorites.
- YouTube Music signed-out search and a shared online/local queue.
- Online playback is wired through an expiring source pipeline: InnerTubeX JVM is primary and NewPipe Extractor is the fallback.
- FFmpeg decodes local and HTTPS audio to PCM; Java Sound sends audio to the selected Windows output device.
- 15-band equalizer, bass enhancement, loudness normalization, peak protection and Studio Clarity.
- Two-deck crossfade transport and an AutoMix toggle (currently crossfade-based, without the Android acoustic transition planner).
- LRCLIB lyrics lookup, audio download path, playback statistics, keyboard shortcuts and Windows media-key hooks.
- Windows EXE and MSI packaging.

## Build

Requires JDK 21.

```powershell
.\\gradlew.bat :desktopApp:run
.\\gradlew.bat :desktopApp:compileKotlin
.\\gradlew.bat :desktopApp:verifyDesktopRuntime
.\\gradlew.bat :desktopApp:packageExe :desktopApp:packageMsi
```

See [DESKTOP-PARITY.md](../DESKTOP-PARITY.md) for the Android v3.5 feature parity matrix and release acceptance checklist.

## Verification boundaries

The Windows CI workflow compiles the Kotlin app, verifies that the runtime-only InnerTubeX dependency can construct its JVM extractor, checks that the NewPipe YouTube extractor classes are present, runs offline resolver/cache and DSP peak-protection checks, verifies the desktop entry point, and packages EXE/MSI installers.

These checks do **not** exercise live YouTube extraction, actual audio output on a physical device, sleep/resume, or long-duration playback. Install the MSI on Windows and test local files, online search/playback, previous/next, seeking, EQ, crossfade and media keys before treating the preview as release-ready.

## Remaining Android parity work

- Android account-cookie/token and BotGuard PoToken integration.
- SABR/UMP and bounded-range streaming paths not supported by this desktop transport.
- Karaoke-grade lyric timing, translations and styling.
- Acoustic signature / beat / key analysis and the full Android AutoMix transition planner.
- Bit-perfect USB output, exclusive output and device-specific sample-rate negotiation.
- Windows System Media Transport Controls, lock-screen metadata, tray integration and notifications.
- Full Android download parity (resume, queue/progress persistence, metadata remux and offline-library integration).

The Android v3.5 release is the feature reference. This Windows port is not yet at full feature parity and must not be treated as release-ready until the parity checklist is cleared.
