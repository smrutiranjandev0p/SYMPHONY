# SYMPHONY Desktop — Android v3.5 parity matrix

**Source of truth:** Android `main`, SYMPHONY 3.5 / versionCode 60  
**Android baseline commit:** `2c71ecea1406258d4a229194c429e1086efd36b5`  
**Desktop integration branch:** `desktop-sync-v3.5`  
**Windows targets:** Windows 10/11 x64, EXE and MSI

This matrix deliberately distinguishes implemented behavior from a matching feature that still needs a Windows-native port. A green compile is not proof of full product parity.

## Feature matrix

| Android v3.5 area | Windows equivalent | Status |
| --- | --- | --- |
| Artwork-first Flow and swipe-led discovery | Compose Desktop Flow with vertical artwork feed, transport, favorite actions, Heartfall and aura | Partial — the platform-native Flow is present; Android's full rhythm analysis, all overlays and motion details still need parity review |
| Home feed and recommendation shelves | Local Continue Listening and Favorites shelves plus cross-market public Charts shelf | Partial — local play history/favorites and refreshable chart shelves are implemented and backed up; Android cloud-personalized recommendations, mood/activity chips, mixes and continuation paging remain |
| Regional chart mixing | Same market-position round-robin and duplicate-video suppression as Android | Implemented in the Desktop data layer and covered by an offline CI assertion; live YouTube market responses still need testing |
| YouTube Music search | Signed-out WEB_REMIX search | Partial — search works through the desktop pipeline; Android cookie/account session, BotGuard PoToken, SABR/UMP and segmented/range transport are not yet ported |
| Audio source resolution | InnerTubeX JVM provider first, NewPipe fallback, expiring resolver cache | Partial — current stable main versions are aligned; live extraction on Windows and authenticated playback still need device validation |
| Local library and favorites | Windows file import, tag/cover art reading, stored library paths and favorites | Partial — core local library exists; watch folders, folder permissions, metadata edits and Android library parity remain |
| Queue, Now Playing and transport | Shared local/online queue, seek, previous/next, repeat/shuffle, media-key hooks | Partial — core controls are ported; recovery/retry behavior and edge cases need parity tests |
| SYMPHONY Jam rooms and chat | Shared Android Jam protocol, JVM WebSocket repository, room create/join, participants, chat and remote playback events | In progress — protocol/repository/UI and player event wiring are present; Windows-to-Android live room tests, reconnect tests and full queue/role moderation need verification |
| Lyrics | LRCLIB exact/search, Lyrics.ovh plain-text fallback, LRC offset/repeated-timestamp parsing, secure TTML line/word timing | Partial — provider fan-out and line/word-synced parsing are ported with offline fixtures; translation, additional providers, user-selectable provider priority and full karaoke styling remain |
| Downloads and offline library | Persistent Desktop queue, `.part` resume files, HTTP Range validation, re-resolved stream URLs, progress/status/resume/remove UI | Partial — resumable single-stream downloads and queue persistence are implemented; format/codec selection, remux/tagging, batch queue scheduling and post-download metadata remain |
| Sound Lab / DSP | 15-band EQ, bass enhancement, loudness normalization, peak protection and Studio Clarity | Partial — JVM PCM processing works; Android AutoEQ target catalog, full parametric EQ parity, native Oboe/libsoxr behavior, bit-perfect/exclusive USB and device sample-rate negotiation remain |
| AutoMix | Shared Android pure-Kotlin beat/key analyzer, FFmpeg local-file PCM analysis, Camelot compatibility, phrase cue points and cue-aware two-deck crossfade | Partial — local-file beat-grid analysis and conservative phrase-aware cue planning are implemented; vocal-span checks, tempo-stretch, automated bass swap/EQ curves and online-stream analysis remain |
| Account sign-in and cloud sync | Firebase email/password sign-up + verification, verified sign-in, password reset, DPAPI-encrypted Windows refresh-token/session restore, explicit Firestore settings upload/restore | Partial — email/password and settings sync are implemented behind local Firebase config and owner-only Firestore rules; Google/Facebook OAuth, automatic background sync and live-project validation remain |
| Profile | Windows-native on-device display name, contact email and avatar path editor | Partial — local profile editor and persistence are ported; Firebase account sign-in, verified account email and cloud/profile sync remain |
| Backup and restore | Versioned `.symphony-backup` archive with validated atomic export/import, profile/Flow/EQ/Jam settings, library paths, favorites and recent history | Implemented in code — media files and credentials are intentionally excluded; round-trip and malformed archive tests must pass Windows CI and be verified on a Windows install |
| Statistics | Local play count, last played and track counts | Partial — no Android-level listening history, time totals, streaks, scrobble aggregation or charts yet |
| Settings and appearance | Local Windows preferences for Flow style, EQ and playback | Partial — language, theme parity, settings search, connected services, permissions and all Android settings groups remain |
| Connected services and social | Desktop-native service adapters planned | Not ported — Spotify playlist import, Last.fm scrobbling, add-on ecosystem and Discord presence are not yet integrated |
| Device-specific Android features | Global Windows media-key hook; Compose system tray with Open/Play-Pause/Next/Exit, close-to-tray, and OS notifications for track start, completed downloads and cloud sync | Partial — tray, global media keys and AWT system-tray notifications are implemented; native Windows SMTC session metadata/transport and startup controls remain |

## Dependency and toolchain baseline

The desktop module is pinned against the current Android v3.5 source-of-truth versions where JVM compatibility permits. Desktop-only libraries are recorded separately rather than forcing Android-specific libraries into the Windows runtime.

| Component | Desktop baseline |
| --- | --- |
| Gradle wrapper | 9.8.1 (shared repository wrapper) |
| JDK | 21 for Windows packaging |
| Kotlin / Compose compiler plugin | 2.5.0 (aligned with Android main) |
| Compose Multiplatform | 1.13.0 stable; UI / Foundation / Material3 stay on this baseline |
| Android Gradle Plugin | 9.4.1 for the Android module only |
| InnerTubeX | 0.14.0 (JVM runtime) |
| NewPipe Extractor | v0.27.2 |
| OkHttp | 5.5.1 |
| Ktor | 3.6.3 |
| Coroutines | 1.11.0 |
| Compose Material Icons Extended | 1.7.3 (separate published icon pack) |\n| Kotlin serialization | 1.13.0 |
| JavaCV / FFmpeg | 1.5.14 / 8.1.2-1.5.14 |
| Windows audio and integration | Java Sound, jnativehook 2.2.2, FFmpeg Windows x64 runtime |

The AndroidX Compose BOM applies to the Android module; Compose Multiplatform uses its separate stable desktop artifacts. Android SDK-specific dependencies such as Media3, Credential Manager, Firebase Android SDK, Oboe and AndroidX navigation are not added to the Windows module simply to make version numbers look the same.

## Required CI and acceptance gates

- [ ] Android unit/regression workflow remains green with the desktop module included in Gradle settings.
- [ ] Windows desktop compile succeeds on the current integration branch.
- [ ] Desktop runtime verifier passes: InnerTubeX runtime construction, NewPipe classpath, resolver fallback/cache, DSP peak ceiling, Jam wire payload round-trip, cross-market chart interleaving, backup export/restore, LRC/TTML parser fixtures, download Range validation and synthetic beat-grid analysis.
- [ ] Windows EXE and MSI packages are generated and uploaded as fresh CI artifacts.
- [ ] Install MSI on a real Windows 10/11 x64 machine.
- [ ] Verify local MP3/WAV/AIFF/FLAC playback, tags and artwork.
- [ ] Verify YouTube Music chart/search/live extraction, play/pause, previous/next, seeking and extended listening.
- [ ] Verify EQ, crossfade, volume, media keys, system-tray Open/Play-Pause/Next/Exit actions, track/download/cloud notifications, app close-to-tray/reopen, app sleep/resume and selected output device.
- [ ] Verify Jam create/join/chat/leave, Android-to-Windows and Windows-to-Android playback sync, reconnect and role/cooldown behavior.
- [ ] Verify backup/restore on a Windows install, including restore into a fresh Windows profile and missing-file relinking.
- [ ] Run the DPAPI vault round-trip in Windows CI and verify Firebase sign-up/email verification/password reset, token restore and Firestore owner-only access against the configured SYMPHONY project.
- [ ] Complete the remaining feature-matrix items or explicitly agree on platform-specific exclusions before the Desktop preview is described as feature-complete.

## Release policy

Keep the Desktop integration PR in **draft** until Windows CI is green, fresh installers are available, and real Windows device checks pass. Do not merge the Desktop branch into Android `main` as part of this port. A public Desktop release should be a separately versioned preview (for example `SYMPHONY Desktop 0.1 Preview`) with its own changelog, installer checksums, license notices and known-limitations page.
