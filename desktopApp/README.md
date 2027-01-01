# SYMPHONY Desktop

The Windows companion for SYMPHONY. This integration branch is based on current Android main and provides Windows-native equivalents where Android APIs do not apply. Android main remains the source of truth for feature behavior and compatible shared dependencies.

## Current Windows preview

- Compose Desktop app with Flow, Home, Discover, Queue, Now Playing, Jam, Lyrics, Downloads, Statistics, Library, Favorites, Sound Lab, Profile, Account, Backup & Restore and Settings.
- Local MP3, WAV, AIFF and FLAC library import, metadata/artwork extraction, stored library paths and favorites.
- Home shelves for Continue Listening, Favorites and cross-market chart discovery.
- YouTube Music signed-out search and shared local/online queue.
- InnerTubeX JVM provider with NewPipe Extractor fallback through an expiring source resolver.
- FFmpeg decoding for local and HTTPS streams; Java Sound output to the selected Windows device.
- 15-band EQ, bass enhancement, loudness normalization, peak protection and Studio Clarity.
- Two-deck crossfade plus local-file beat-grid/BPM/Camelot AutoMix analysis and phrase-aware cue planning. Online tracks use a safe crossfade fallback; tempo-stretch and automated bass/EQ transitions are not yet ported.
- LRCLIB exact/search lookup, Lyrics.ovh plain-text fallback, LRC timestamp/offset parsing and secure TTML line/word timing.
- Persistent resumable download queue with partial-file retention, HTTP Range validation, progress, retry/resume and remove controls.
- SYMPHONY Jam room/chat UI and cross-device playback event wiring.
- Local profile settings and validated portable backup/restore for profile, preferences, favorites, recent history and library file references.
- Optional Firebase email/password sign-up, email verification, verified sign-in, password reset, DPAPI-encrypted session restore and explicit Firestore upload/restore when configured.
- Global Windows media-key hooks and a system tray with Open, Play/Pause, Next, close-to-tray and Windows notifications for playback/download/cloud events.
- Windows EXE and MSI packaging.

See DESKTOP-PARITY.md at the repository root for the detailed Android v3.5 feature matrix and release acceptance gates.

The default-branch manual workflow at `.github/workflows/desktop-preview-dispatch.yml` can package EXE/MSI installers, checksums and release notes into an **unpublished draft Preview** after the dispatcher PR is merged. It does not publish a public release. Publish that draft only after the real Windows 10/11 installation and acceptance checklist below is completed.

## Build

Requires JDK 21 and a Windows 10/11 x64 environment for installer/runtime validation.

~~~powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :desktopApp:compileKotlin
.\gradlew.bat :desktopApp:verifyDesktopRuntime
.\gradlew.bat :desktopApp:packageExe :desktopApp:packageMsi
~~~

### Optional Firebase account and cloud setup

Read docs/desktop-account-setup.md. Add the Firebase Web API key and project ID to a local ignored .env file. DPAPI stores refresh tokens for the current Windows user; there is no plaintext fallback. Firestore rules must restrict access to the authenticated UID.

## Verification boundaries

Windows CI compiles the application, verifies InnerTubeX/NewPipe runtime dependencies, runs offline resolver/DSP/Jam/chart/download/backup/lyrics/AutoMix checks, verifies the desktop entry point and packages EXE/MSI installers.

CI cannot verify a user's Firebase project, Firestore rules or email delivery. Those require the configured Firebase project. CI also does not prove live YouTube extraction, sound-device routing, suspend/resume, long-session playback, tray/toast behavior on a normal desktop session or actual Windows installer upgrade behavior. Install the MSI on a real Windows 10/11 x64 PC before a public preview.

## Remaining Android parity work

- Google and Facebook desktop OAuth providers and profile editing through Firebase; automated background cloud conflict resolution.
- Full Android authenticated YouTube session/cookie, BotGuard PoToken, SABR/UMP and segmented stream pipeline.
- Full personalized Home shelves, mood/activity chips, remote mixes and cloud-personalized continuation paging.
- Additional lyrics providers (Apple, BetterLyrics, Kugou, Bini, Musixmatch, LyricsPlus, Unison, YouTube captions, Spotify, Genius, etc.), provider priority settings, translation/transliteration, duet/backing-vocal roles and full karaoke styling.
- Full AutoMix vocal-span analysis, tempo-stretch, bass-swap/track-specific EQ automation and live-stream analysis.
- Advanced resumable queue scheduling, codec/format choice, remux/tagging and offline library reconciliation.
- Native Windows System Media Transport Controls session metadata/transport, Windows startup controls and hardware/device-specific audio routing equivalents. Global media keys, system tray and app notifications are present.
- Windows hardware validation for Jam cross-play/reconnect/moderation, media keys, tray and notifications.

The Desktop integration PR remains draft. The Windows app must not be described as full Android feature parity or public-release ready until the remaining matrix and physical-device acceptance gates are cleared.
