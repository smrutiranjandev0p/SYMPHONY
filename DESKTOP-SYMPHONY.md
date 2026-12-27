# SYMPHONY Desktop — Windows Edition

Integration branch: `desktop-sync-v3.5` (created from Android `main` v3.5). Legacy `Desktop-SYMPHONY` is retained as the original port history.

Android `main` v3.5 is the feature and dependency source of truth. Windows implementations must provide desktop-native equivalents; Android-only APIs are not copied blindly.

## Ported desktop capabilities

- Compose Desktop shell with Flow, Home, Discover, Queue, Lyrics, Downloads, Statistics, Library, Favorites, Sound Lab and Settings.
- Artwork-first vertical Flow with the Android-style centred transport, track metadata, favorites, cinematic overlay, artwork borders and Heartfall.
- Local music import and embedded tag/cover-art extraction.
- YouTube Music WEB_REMIX search using the live signed-out web bootstrap configuration.
- Shared online/local track model and queue used by Flow, search, library and player controls.
- InnerTubeX JVM extractor adapter as primary provider, with NewPipe Extractor fallback through one expiring source resolver.
- FFmpeg decoding for local and HTTPS media streams, with request-header forwarding and Windows audio output through Java Sound's `SourceDataLine`.
- Dedicated 15-band EQ matching Android's frequency centres, bass enhancement, loudness adjustment using source loudness metadata when available, peak protection and Studio Clarity stage.
- Two-deck overlap/crossfade transport.
- LRCLIB lyrics lookup, current-track lyrics screen and an audio download path that reuses the stream resolver.
- Global Windows media-key hooks for Play/Pause, Previous and Next, plus keyboard controls.
- Per-user persistence for library paths, favorites, volume, EQ, Flow effects, shuffle/repeat, crossfade and AutoMix toggle.
- Windows EXE/MSI packaging workflow.

## Current limitations — do not treat as full Android parity yet

- InnerTubeX is hosted through its JVM runtime API and uses a signed-out session. Android's account-cookie/token provider, BotGuard PoToken generation and authenticated library features are not yet ported.
- Windows FFmpeg reads the resolved URL directly. Android-specific bounded-range/SABR/segmented paths are not all implemented in the desktop transport.
- LRCLIB lyrics are fetched, but Android's full karaoke line timing, translation/source selection and lyric styling are not yet ported.
- AutoMix currently schedules a two-deck crossfade. Android's acoustic signature extraction, beat/key analysis, transition planning, deck EQ and vocal checks are not yet ported.
- The desktop DSP is a working JVM PCM implementation, not a bit-identical port of every Android native Oboe/libsoxr/direct-output path. Bit-perfect USB output, device-specific sample-rate negotiation, exclusive output and full signal-path diagnostics are not yet ported.
- Downloaded streams are saved as audio files, but the complete Android download stack (format/codec remux, tags, playlist management, progress persistence, resume, notifications and offline library integration) is not yet ported.
- Windows media keys are handled through a keyboard hook. Windows System Media Transport Controls, lock-screen metadata, tray integration, notifications and startup controls are not yet ported.
- Cloud/account sync, Android Cast, Android Auto, torch hardware integration, phone widgets, sharing and other Android-only services need separate Windows product decisions.
- The artwork aura uses the desktop decoder's PCM level. It is not yet the same full Android Flow rhythm analyser.

## Android v3.5 synchronization baseline

- Android baseline: v3.5 / versionCode 60 / commit `2c71ecea1406258d4a229194c429e1086efd36b5`.
- Kotlin, Compose compiler and Android Gradle Plugin stay aligned with the main version catalogue.
- Compose Multiplatform uses a stable desktop UI dependency set and does not use deprecated `compose.desktop.currentOs`.
- InnerTubeX, NewPipe Extractor, Ktor, OkHttp and coroutines follow the current main stable versions where JVM compatibility permits.

## Verification and release gate

A green CI run proves that the Windows code compiles and the installer packages. It does not prove that online extraction works against live YouTube sessions, every codec plays on every sound device, EQ is perceptually matched, or the application behaves correctly across suspend/resume and extended listening. Keep the Desktop integration PR in draft until CI passes and current Windows EXE/MSI artifacts are installed and tested on a real Windows machine.
