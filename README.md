<div align="center">

  <img src="assets/symphony-v1.4-banner.jpg.png" alt="SYMPHONY — artwork-first music player showcase" width="100%" />

  # SYMPHONY

  **Your music. In motion.**

  An independent Android music player built around immersive Flow discovery, flexible playback and a personal listening library.

  [![Latest GitHub Release](https://img.shields.io/badge/Latest%20GitHub%20Release-v3.5-8b7cf6?style=for-the-badge)](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.5)
  [![Main Version](https://img.shields.io/badge/Main%20Version-v3.5-64748b?style=for-the-badge)](https://github.com/smrutiranjandev0p/SYMPHONY/tree/main)
  [![Stars](https://img.shields.io/github/stars/smrutiranjandev0p/SYMPHONY?style=for-the-badge&color=F5C451)](https://github.com/smrutiranjandev0p/SYMPHONY/stargazers)
  [![Forks](https://img.shields.io/github/forks/smrutiranjandev0p/SYMPHONY?style=for-the-badge&color=64748B)](https://github.com/smrutiranjandev0p/SYMPHONY/network/members)
  [![Issues](https://img.shields.io/github/issues/smrutiranjandev0p/SYMPHONY?style=for-the-badge&color=38BDF8)](https://github.com/smrutiranjandev0p/SYMPHONY/issues)

  [**Get SYMPHONY v3.5**](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.5) · [What's New](CHANGELOG.md) · [Documentation](docs/README.md) · [Build from source](#build-from-source)

</div>

---

## About

**SYMPHONY v3.5** is the current mainline version and latest published GitHub release of this independent Android music player. Its primary destinations are **Flow, Home, Statistics and Library**.

Flow is a swipe-led, artwork-first discovery experience. The app combines online music discovery (where the configured source and account allow it) with a local music library, playback tools and personal listening features. SYMPHONY is not affiliated with or endorsed by Resso.

## Download v3.5

The public [v3.5 GitHub release](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.5) contains four APK variants and SHA-256 checksums.

| Package | Recommended devices | Download |
| --- | --- | --- |
| **Universal (recommended)** | Android 10+ | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.5/SYMPHONY-v3.5-universal.apk) |
| Universal Uncompressed | Android 10+; alternative package | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.5/SYMPHONY-v3.5-universal-uncompressed.apk) |
| Android 7 legacy | Android 7–9 | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.5/SYMPHONY-v3.5-android7.apk) |
| vivo Origin Island | Supported vivo OriginOS devices | [Download APK](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.5/SYMPHONY-v3.5-vivo-origin.apk) |
| SHA-256 checksums | Verify downloaded release assets | [SHA256SUMS.txt](https://github.com/smrutiranjandev0p/SYMPHONY/releases/download/3.5/SHA256SUMS.txt) |

**Which build should I install?** Most users should choose Universal. The vivo Origin Island build uses the separate package ID `com.tencent.qqmusic`, installs as a separate app and does not share data with Universal. It may conflict with the real QQ Music app on devices where that package is already installed. Use Android 7 legacy only on Android 7–9.

The v3.5 release uses `versionName 3.5` and `versionCode 60`. The standard application ID is `com.symphony.app`.

## Experience

### Flow
- Full-screen, artwork-first music discovery with swipe navigation.
- Cross-market chart recommendations alongside the existing discovery experience.
- Playback controls, queue actions, track actions and lyrics access.
- Opt-in Party Torch and Light Studio on compatible hardware.
- Queue-aware continuation and shared playback state across the app.

### Home, Statistics and Library
- **Home:** discovery shelves and music entry points; available content depends on network, source and account state.
- **Statistics:** listening summaries and history based on locally available activity and supported connected services.
- **Library:** local songs, downloads, liked tracks, playlists and connected-source collections.

### Music, playback and connected services
| Area | Highlights |
| --- | --- |
| Music discovery | YouTube Music search and chart-backed discovery where source access is available |
| Stream resolution | InnerTubeX with NewPipe Extractor and local resolver fallback |
| Local library | Device audio browsing, queue, favourites and downloads |
| Lyrics | Lyrics and synchronised lyrics where a compatible provider/source supplies them |
| Audio | Equalizer, AutoEQ and the app's audio-processing features, subject to device support |
| Connections | Google Cast, Android Auto, media notifications and headset/Bluetooth controls |
| Personalisation | System, Light, Dark and AMOLED appearance options, plus launcher icon choices |
| Social listening | SYMPHONY Jam rooms, participant/chat UI and shared playback events where the Jam service is reachable |
| Other services | Spotify playlist import, Last.fm scrobbling, Discord Rich Presence and widgets where configured/supported |

Feature availability depends on Android version, device hardware, installed build variant, connected accounts, credentials, network conditions and changes to third-party services. Online catalogue entries and playback availability are controlled partly by their respective source services.

**Party Torch safety:** Flash behaviour is opt-in, rate-limited and stops when playback pauses or Flow is left. Do not look directly into a flashing light or direct it at another person.

## What's new in v3.5

- **Startup stability:** Navigation Compose is aligned with the current Compose runtime to address the Vivo startup crash around `SYMPHONYNavHost`.
- **Updated Android build stack:** Gradle 9.8.1, AGP 9.4.1, Kotlin 2.5.0, KSP 2.3.16, Compose BOM 2026.12.00 and refreshed AndroidX/networking dependencies.
- **Coordinated version metadata:** Standard and Play Store build variants now use v3.5 / versionCode 60.
- **Legacy compatibility:** The Android 7 legacy variant is built with minSdk 24; see the release assets for the correct package.
- **Earlier feature milestones:** See the [full changelog](CHANGELOG.md) for Flow chart discovery, SYMPHONY Jam, account sign-in, profile foundation, playback and distribution changes from previous releases.

## Google Play status

The signed **v3.5 / versionCode 60 AAB** has been submitted to Google Play Console Closed Testing. Google review and tester availability are separate from the public GitHub APK release and are not confirmed as approved or publicly available here. Check the [Play Store release checklist](docs/play-store/README.md) for the current submission and testing gates.

## Windows Desktop companion

The Windows Desktop branch now includes an optional Firebase email/password account screen and explicit Firestore settings upload/restore when configured locally. Google/Facebook OAuth, Windows SMTC session metadata/transport and startup controls remain incomplete; the system tray includes Open/Play-Pause/Next/Exit and Windows notifications for playback/download/cloud events. See [Windows Desktop Firebase account and cloud setup](docs/desktop-account-setup.md).

A Windows Desktop companion is being developed in [draft PR #53](https://github.com/smrutiranjandev0p/SYMPHONY/pull/53). It is not included in the Android v3.5 APK release and is not yet a public stable Desktop release. The draft's [parity matrix](https://github.com/smrutiranjandev0p/SYMPHONY/blob/desktop-sync-v3.5/DESKTOP-PARITY.md) tracks platform gaps and Windows validation work.

## Technology

| Layer | Technology |
| --- | --- |
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Playback | AndroidX Media3 / ExoPlayer |
| Stream extraction | InnerTubeX, NewPipe Extractor and local resolver fallback |
| Async and dependency injection | Kotlin Coroutines, Flow and Hilt |
| Persistence | Room and DataStore |
| Networking | OkHttp, Retrofit, Ktor and Jsoup |
| Native audio | C++, JNI, CMake and Google Oboe |
| Build and automation | Gradle, Android Gradle Plugin and GitHub Actions |

## Build from source

### Requirements
- Android Studio with a compatible Android Gradle Plugin 9.4.1 installation.
- JDK 17.
- Android SDK with compile API 37, minor API level 2 (37.2).
- Android NDK and CMake versions required by the native audio modules.
- Git.

The standard configuration uses minSdk 29 (Android 10). The separate Android 7 legacy build uses minSdk 24. Check the Gradle configuration before changing SDK targets or supported devices.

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

Release builds require the project's release signing key. Configure signing through the documented Gradle environment variables or local Gradle properties. Never commit keystores, passwords, API tokens, Firebase configuration or other private secrets.

CI success verifies only the automated tasks that ran; it does not replace installation, upgrade, long-session playback or hardware testing on physical devices.

## Project structure

```text
SYMPHONY/
├── app/                    # Android application source and resources
├── audio/                  # Native / USB audio module
├── jam-server/             # SYMPHONY Jam backend
├── assets/                 # Branding and showcase artwork
├── docs/                   # Architecture, release and setup guides
├── gradle/                 # Version catalog and Gradle wrapper
├── .github/workflows/      # CI, APK builds and release automation
├── AGENTS.md
├── CHANGELOG.md
├── DESIGN.md
└── README.md
```

## Project principles

- Keep the listening experience central.
- Prefer reliable playback and honest source/quality reporting.
- Respect third-party service terms and open-source licences.
- Keep release signing material and private credentials out of Git.
- Verify builds and device behaviour before describing a change as shipped.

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
