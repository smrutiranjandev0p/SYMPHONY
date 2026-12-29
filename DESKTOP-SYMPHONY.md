# SYMPHONY Desktop — Windows Edition

Integration branch: desktop-sync-v3.5, based on Android main v3.5 and kept separate from the Android release branch.

Android main remains the feature/dependency source of truth. Desktop-specific implementations are used instead of copying Android-only APIs.

## Ported Windows capabilities

- Compose Desktop shell with Flow, Home, Discover, Queue, Jam, Lyrics, Downloads, Statistics, Library, Favorites, Sound Lab, Profile, Account, Backup & Restore and Settings.
- Artwork-first vertical Flow, transport controls, favorites, Heartfall, artwork treatment and audio-level aura.
- Local media import, metadata/cover-art extraction, persistent library paths and favorite tracks.
- Continue Listening and Favorites Home shelves plus regional chart discovery across markets.
- Signed-out YouTube Music search, InnerTubeX JVM extraction, NewPipe fallback and expiring source resolution.
- FFmpeg PCM decoding for local and HTTPS sources; Java Sound Windows output.
- 15-band EQ, bass enhancement, loudness normalization, peak protection and Studio Clarity.
- Android pure-Kotlin AutoMix beat/key analysis reused on local decoded PCM, Camelot compatibility and conservative phrase-aware cue/crossfade planner.
- LRCLIB exact/search and Lyrics.ovh fallback; LRC parsing, secure TTML line/word timing and plain-text rendering.
- Persistent download queue, partial-file resume, HTTP Range validation, progress and retry actions.
- Shared Jam wire protocol, WebSocket room repository, participants/chat and remote playback event wiring.
- Local profile preferences and versioned backup export/import with path validation; secrets and audio files are excluded.
- Optional Firebase email/password sign-up, verification, verified sign-in, password reset, Windows DPAPI refresh-token vault and explicit Firestore settings upload/restore.
- Global Windows media-key hooks, tray Open/Play-Pause/Next/Exit, close-to-tray and notifications.
- EXE/MSI packaging.

## Known platform gaps

- No Google/Facebook desktop OAuth yet. Firebase email/password requires local Web API key/Project ID configuration and live verification against the project's Authentication/Firestore settings.
- The Firestore settings snapshot is explicitly uploaded/restored; continuous automatic cloud sync and conflict resolution are not implemented.
- Full authenticated Android YouTube session/cookie, BotGuard PoToken, SABR/UMP and segmented streaming paths are not yet ported.
- Android Home recommendation shelves, activity/mood chips, remote mixes and cloud-personalized continuation are only partially represented by local recent/favorite/chart shelves.
- Android's full lyrics provider ecosystem, provider priority, translation/transliteration, duet/background vocal roles and karaoke styling are not all ported.
- AutoMix local beat/key analysis is in place, but vocal detection, tempo-stretch, bass swaps and per-track EQ automation remain.
- Download queue resume is present, but batch scheduler policy, codecs/format selection, remux, tag writing and deep offline-library reconciliation remain.
- Native Windows System Media Transport Controls metadata/transport and startup controls are not implemented. Keyboard media hooks, system tray and app notifications are present.
- The desktop DSP is a JVM PCM implementation, not a bit-identical port of every Android native Oboe/libsoxr/bit-perfect path. Exclusive USB and device sample-rate negotiation remain platform-specific.
- Jam cross-device/reconnect/moderation, tray/toasts, physical sound devices, suspend/resume and long-session behavior require real Windows device testing.

## Android v3.5 synchronization baseline

- Android baseline: v3.5 / versionCode 60 / main commit 2c71ecea1406258d4a229194c429e1086efd36b5.
- Shared Kotlin/Gradle and media dependencies follow Android main where JVM-compatible.
- Desktop-only dependencies are pinned separately; AndroidX Firebase/Media3/Oboe APIs are not forced into Windows sources.

## Verification and release gate

A successful Windows CI run verifies compilation, offline runtime contracts and EXE/MSI packaging. It does not validate a user's Firebase configuration or prove live extractor/device behavior. Keep PR #53 in draft until CI is green, the MSI is installed on Windows 10/11 x64, and real device tests cover playback, download resume, lyrics, AutoMix, Jam, account/cloud flows and tray/media controls.

See DESKTOP-PARITY.md for the complete acceptance matrix and docs/desktop-account-setup.md for Firebase setup.
