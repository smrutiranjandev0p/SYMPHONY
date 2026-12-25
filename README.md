<div align="center">

  <img src="assets/symphony-v1.4-banner.jpg.png" alt="SYMPHONY — artwork-first music player showcase" width="100%" />

  # SYMPHONY

  **Your music. In motion.**

  An independent Android music player built around immersive Flow discovery, flexible playback and personalisation.

  [![Release](https://img.shields.io/badge/Latest%20Published-v3.1.1-e7b8bd?style=for-the-badge)](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.1.1)
  [![Main Build](https://img.shields.io/badge/Main%20Build-v3.1.1-8b7cf6?style=for-the-badge)](https://github.com/smrutiranjandev0p/SYMPHONY/actions/workflows/build.yml)
  [![Stars](https://img.shields.io/github/stars/smrutiranjandev0p/SYMPHONY?style=for-the-badge&color=F5C451)](https://github.com/smrutiranjandev0p/SYMPHONY/stargazers)
  [![Forks](https://img.shields.io/github/forks/smrutiranjandev0p/SYMPHONY?style=for-the-badge&color=64748B)](https://github.com/smrutiranjandev0p/SYMPHONY/network/members)
  [![Issues](https://img.shields.io/github/issues/smrutiranjandev0p/SYMPHONY?style=for-the-badge&color=38BDF8)](https://github.com/smrutiranjandev0p/SYMPHONY/issues)

  [**Download latest published v3.1.1**](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.1.1) · [Features](#experience) · [What's New](CHANGELOG.md) · [Build](#build-from-source)

</div>

---

## About

**SYMPHONY 3.1.1** is the latest published GitHub release and current main-branch version of this independent, native Android music player designed around an artwork-first listening experience. Its four primary destinations are **Flow, Home, Statistics and Library**.

Flow uses swipe-led, full-screen music discovery inspired by the interaction style popularised by Resso, while retaining SYMPHONY's own visual identity, playback system and feature set. SYMPHONY is not affiliated with or endorsed by Resso.

## Download

The latest published GitHub release is v3.1.1 (versionCode 56) and includes four APK variants and SHA-256 checksums. A separate Play Store distribution candidate, v3.1.2 (versionCode 57), is being prepared so that Play-delivery permissions and update behaviour can differ from the GitHub APK build without changing the standard app experience. The candidate AAB has passed PR CI signature and merged-manifest checks; it is not yet a Play Console submission or public release.

| Package | Intended devices | Download |
| --- | --- | --- |
| **Universal (recommended)** | Most Android 10+ devices | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.1.1/SYMPHONY-v3.1.1-universal.apk) |
| vivo Origin Island | Supported vivo OriginOS devices | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.1.1/SYMPHONY-v3.1.1-vivo-origin.apk) |
| Android 7 legacy | Android 7–9 | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.1.1/SYMPHONY-v3.1.1-android7.apk) |
| Universal uncompressed | Alternative universal package | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.1.1/SYMPHONY-v3.1.1-universal-uncompressed.apk) |
| Checksums | Verify release downloads | [SHA256SUMS.txt](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.1.1/SHA256SUMS.txt) |

**Which APK should I choose?** Most users should install Universal. The vivo Origin Island build is a separate package for supported vivo integrations and does not share app data with Universal. Choose Android 7 legacy only for Android 7–9.

Some Liquid Glass/live-blur effects use a translucent acrylic fallback on older Android versions where the same rendering path is unavailable.

## Experience

### Flow
- Full-screen, artwork-first music discovery with swipe navigation.
- Playback controls, track actions and lyrics access.
- Opt-in Party Torch and Light Studio on compatible hardware.
- Queue-aware auto-advance and live radio continuation discovery.
- Shared playback state when moving between Home, Flow and Settings.

### Home, Statistics and Library
- **Home:** discovery, recommendations and music entry points; content depends on configured sources, network and account state.
- **Statistics:** listening summaries, history, tracks, artists, albums and listening rhythm, based on locally available activity and connected scrobble history.
- **Library:** local songs, downloads, liked tracks, playlists and connected-source collections.

## Features

| Area | Highlights |
| --- | --- |
| Music | YouTube Music search, discovery and playback integration; local music browsing and downloads |
| Stream resolution | InnerTubeX integration with NewPipe/local resolver fallback |
| Library | Queue, history, liked tracks and playlists |
| Lyrics | Lyrics and synchronised lyrics when supported by the source |
| Services | Spotify playlist import and Last.fm scrobbling |
| Connectivity | Google Cast, Android Auto, media notifications and headset/Bluetooth controls |
| Audio | Equalizer, AutoEQ, Automix and native C++/Oboe processing path |
| Personalisation | System/Light/Dark modes, AMOLED and Dynamic Color options |
| Launcher identity | Purple Glass, Desktop, Pure White and Obsidian Black icon editions |
| Visual design | Liquid Glass surfaces with platform-aware fallbacks; Floating Navigation Dock |
| Extras | Home-screen widgets, Android media controls, SYMPHONY Jam and Discord Rich Presence where configured |

Feature availability depends on Android version, device hardware, connected services, account permissions, credentials, network conditions and source-side changes.

**Party Torch safety:** Flash behaviour is opt-in, rate-limited and stops when playback pauses or Flow is left. Do not look directly into a flashing light or direct it at another person.

## What's new in v3.1.1

- Google Sign-In now provides an explicit Credential Manager fallback when the normal account chooser has no credentials available.
- The Vivo Origin Island package was validated on the developer's Vivo device after its Firebase Android OAuth client was registered; Google Sign-In was confirmed working.

## What's new in v3.1

- First-party SYMPHONY account foundation with Firebase email/password, Google and Facebook authentication flows, verification/reset handling and a Profile & account screen.
- Premium login presentation with an aurora outer background, animated audio-spectrum hero, colourful music-note icons and a subtle wordmark shimmer.
- Safer Facebook SDK startup: Facebook objects are created only after explicit initialization from the sign-in action.
- Preserve the Google Web OAuth client resource in optimized release builds.
- Guest access, Restore backup, Offline Downloads and the separate YouTube Music connection remain available.

## What's new in v3.0

- Flow adds cross-market YouTube Music chart recommendations while preserving the existing screen, swipe behavior, controls, queue and Home shelves.
- Playback moves to Media3 1.11.1 and its matching FFmpeg decoder, plus updated InnerTubeX and NewPipe stream extraction.
- FFmpeg remains available on supported 4 KB and 16 KB Android page sizes, with a safe platform-decoder fallback for unsupported sizes.
- Regional retry handling preserves the requested chart market. Regression tests cover that behavior and decoder page-size gating.
- Jam connection attempts now have handshake/room-response timeouts, actionable retryable errors and stale-callback protection; the Go Jam v0.1.1 beta backend and its validation workflow are included in the repository.

See the complete [CHANGELOG](CHANGELOG.md).

## Technology

| Layer | Technology |
| --- | --- |
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Playback | AndroidX Media3 / ExoPlayer |
| Stream extraction | InnerTubeX integration, NewPipe Extractor, local resolver fallback |
| Async and DI | Kotlin Coroutines, Flow, Hilt |
| Persistence | Room, DataStore |
| Networking | OkHttp, Retrofit, Jsoup |
| Native audio | C++, JNI, CMake, Google Oboe |
| Build | Gradle, Android Gradle Plugin, GitHub Actions |

## Build from source

### Requirements
- Android Studio
- JDK 17
- Android SDK Platform 37
- Android NDK and CMake versions required by the project

The standard app configuration uses Android 10 / API 29 as its minimum SDK. A separate legacy Android 7+ build configuration is also maintained.

### Clone
```bash
git clone https://github.com/smrutiranjandev0p/SYMPHONY.git
cd SYMPHONY
```

### Build a debug APK

Windows PowerShell:
```powershell
.\gradlew.bat assembleDebug
```

macOS / Linux:
```bash
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/`

### Run unit tests
```bash
./gradlew testDebugUnitTest
```

Release builds require the project's release signing key. Configure signing through the documented Gradle environment variables or local Gradle properties. Never commit keystores, passwords, API tokens or local secret files.

CI success verifies only the automated tasks that ran; it does not replace installation, upgrade and hardware testing on physical devices.

## Release status and verification

- **Latest published GitHub release:** SYMPHONY v3.1.1, versionName `3.1.1`, versionCode `56`, targetSdk `36`, compileSdk `37`. The [public release](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.1.1) contains Universal, Universal Uncompressed, vivo Origin Island and Android 7 legacy APKs plus SHA-256 checksums.
- **Main-branch build:** The standard GitHub APK build remains v3.1.1 / 56. Its GitHub updater and normal manifest are unchanged by the Play Store-only variant.
- **Play Store candidate:** The dedicated Play Store build is v3.1.2 / versionCode `57`. PR [#48](https://github.com/smrutiranjandev0p/SYMPHONY/pull/48) builds a signed AAB, routes updates to the Play Store listing, and removes `REQUEST_INSTALL_PACKAGES` and Advertising ID permission from the Play Store merged manifest only. PR CI [#51823195653](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51823195653) passed regression tests, APK builds, signer verification, Play Store AAB build and manifest audit. The candidate artifact is uploaded by that workflow; the PR is not yet merged and this is not a Play Console submission.
- **Google Play:** The currently uploaded Internal Testing release is v3.1.1 / 56. A v3.1.2 / 57 candidate must be uploaded as the next release after the PR is merged and the main-branch AAB is rebuilt. No GitHub workflow submits to Google Play or guarantees approval.
- **Device testing:** CI does not establish long-session playback, Bluetooth/headset controls, crossfade, USB DAC routing, background playback, 16 KB-page hardware or in-place upgrade/data retention; these require physical-device validation.
## Project structure

```text
SYMPHONY/
├── app/                    # Android application source and resources
├── audio/                  # USB audio driver module
├── assets/                 # Branding and showcase artwork
├── docs/                   # Design and implementation notes
├── gradle/                 # Gradle wrapper and build configuration
├── .github/workflows/      # CI, APK builds and release automation
├── AGENTS.md
├── CHANGELOG.md
├── DESIGN.md
└── README.md
```

## Project principles

- Keep the listening experience central.
- Keep navigation clear and consistent.
- Prefer reliable playback and honest source/quality reporting.
- Respect third-party service terms and open-source licences.
- Keep release signing material and private credentials out of Git.
- Verify builds before describing a change as shipped.

## Community

SYMPHONY is an independent project maintained by **[Smruti Ranjan Behera](https://github.com/smrutiranjandev0p)**.

- ⭐ [Star the repository](https://github.com/smrutiranjandev0p/SYMPHONY/stargazers)
- 🐛 [Report a bug](https://github.com/smrutiranjandev0p/SYMPHONY/issues/new/choose)
- 💡 [Suggest an improvement](https://github.com/smrutiranjandev0p/SYMPHONY/issues)
- 🤝 Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.
- 🔐 Read [SECURITY.md](SECURITY.md) before reporting a vulnerability.

## Credits and licence

SYMPHONY's Flow interaction takes inspiration from the swipe-led music discovery experience popularised by Resso. Its implementation, identity and broader feature set are independent. SYMPHONY is not affiliated with or endorsed by Resso, vivo, YouTube, Spotify or any other referenced service.

See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for licensing and distribution terms.

---

<div align="center">

**SYMPHONY — Press play. Follow the flow.**

If it adds something to your listening experience, consider leaving a ⭐.

</div>
