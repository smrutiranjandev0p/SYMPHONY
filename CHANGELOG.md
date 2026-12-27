# SYMPHONY Changelog

## [3.5] - 2026-12-27 — Published GitHub release; Play Store Closed Testing submission

### Runtime stability and compatibility
- **Startup stability:** Align Navigation Compose with the current Compose runtime to address the Vivo startup `NoSuchMethodError` originating in `SYMPHONYNavHost`.
- **One version across channels:** Standard APK and Play Store build variants use `versionName 3.5` and `versionCode 60`. The standard package ID remains `com.symphony.app`; the dedicated vivo Origin Island build uses its separate allowlisted package.
- **Build toolchain:** Gradle 9.8.1, Android Gradle Plugin 9.4.1, Kotlin 2.5.0, KSP 2.3.16 and R8 9.4.24.
- **AndroidX and Compose:** Compose BOM 2026.12.00, Core KTX 1.20.0, Activity Compose 1.13.1, Lifecycle 2.11.1, Navigation Compose 2.10.2, Palette 1.1.0 and Glance 1.2.0.
- **Dependency alignment:** Dagger Hilt 2.61, AndroidX Hilt 1.4.0, Retrofit 3.0.0, OkHttp 5.5.1, Ktor 3.6.3 and NIO desugaring 2.1.5. Firebase, Room, DataStore, NewPipe Extractor, InnerTubeX and Guava use the versions selected in the v3.5 version catalog.
- **Media decoder compatibility:** Media3 remains at 1.11.1 with its matching `io.put:media3-ffmpeg-decoder:1.11.1+2`. Do not independently upgrade one side of this pair without a matching decoder and validation.

### Distribution and verification
- **GitHub:** v3.5 is published at [GitHub Releases](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.5) with Universal, Universal Uncompressed, Android 7 legacy and vivo Origin Island APKs plus `SHA256SUMS.txt`.
- **Build metadata:** `versionName 3.5`, `versionCode 60`, targetSdk 36 and compileSdk 37.2. The standard configuration uses minSdk 29; the Android 7 legacy build uses minSdk 24.
- **Device/CI evidence:** The v3.5 mainline merge records successful CI for regression tests, APK variants, signing/checksums, the Play Store APK and signed AAB, plus on-device validation of the standard APK and Play Store test APK. Device-specific checks should still be recorded against the exact variant being tested.
- **Google Play:** The signed v3.5 / 60 AAB has been submitted separately to Play Console Closed Testing. Google review and tester availability are pending; this is not a claim of production publication or Google approval.
- **Channel differences:** The standard GitHub APK retains its updater and internal-audio Music Recognition path. The Play Store variant uses the store listing for updates and microphone-based Music Recognition, and excludes the MediaProjection service from its merged manifest.

---

## [3.1.3] - 2026-12-26 — Play Store distribution candidate (not a public release)

### Distribution and policy preparation
- **Play Store-only MediaProjection removal:** Remove the `FOREGROUND_SERVICE_MEDIA_PROJECTION` permission and `AudioPlaybackCaptureService` declaration from the dedicated Play Store merged manifest. The standard GitHub APK retains its existing internal-audio Music Recognition implementation.
- **Recognition behaviour:** Play Store Music Recognition uses the microphone path. Internal playback capture is disabled only when `BuildConfig.PLAY_STORE_DISTRIBUTION` is true; GitHub APK behaviour remains unchanged. On Play Store builds, music heard only through headphones may not be recognisable through the microphone.
- **Cast remains available:** Google Cast continues to use the existing Cast SDK, CastPlayback and local CastStreamServer path. It is not the MediaProjection service and is unchanged.
- **Existing Play Store adjustments retained:** Remove `REQUEST_INSTALL_PACKAGES` and Advertising ID permission from the Play Store merged manifest only. The Play Store update action continues to open the official store listing.

### Build and validation
- **Android metadata:** Play Store variant `versionName 3.1.3`, `versionCode 58`; targetSdk 36; compileSdk 37. VersionCode 58 is required because v3.1.2 / 57 is already uploaded to Internal Testing.
- **Validation:** Added unit coverage for the distribution-specific capture policy. The Play Store AAB workflow must verify that the merged manifest contains `mediaPlayback` but excludes `mediaProjection` and `AudioPlaybackCaptureService`.
- **Status:** This is a new Play Store candidate. It is not a public GitHub release or Google Play approval. Do not upload until the main-branch AAB has passed signing, build and merged-manifest checks.

---

## [3.1.2] - 2026-12-26 — Previous Play Store candidate (superseded; already uploaded to Internal Testing)

### Distribution and policy preparation
- **Separate Play Store variant:** Add a dedicated `playStore` build type for Google Play delivery. The standard GitHub APK builds remain v3.1.1 / versionCode 56.
- **Manifest permissions:** Remove `REQUEST_INSTALL_PACKAGES` and `com.google.android.gms.permission.AD_ID` from the Play Store merged manifest only.
- **Update behaviour:** The Play Store build's update action opens the official Play Store listing rather than downloading and installing a GitHub APK. The GitHub APK updater is unchanged.
- **Foreground services:** The original candidate retained `mediaProjection` for Music Recognition; this was superseded in v3.1.3 by the microphone-only Play Store recognition path.

### Build and validation
- **Android metadata:** Play Store variant `versionName 3.1.2`, `versionCode 57`; targetSdk 36; compileSdk 37.
- **Build:** Main-branch signed AAB build succeeded in [run #51873224288](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51873224288). This candidate is already uploaded to Internal Testing and is superseded by the new v3.1.3 / 58 candidate.
- **Status:** Not a public GitHub release and not a production release.

---
## [3.1.1] - 2026-12-25

### Fixed
- **Google sign-in availability:** Add the dedicated Credential Manager Sign in with Google button flow as a fallback when the credential bottom sheet returns `NoCredentialException`, so users can explicitly choose or add an account instead of seeing an immediate no-credentials failure.
- **Actionable account error:** Show a clear recovery hint if no Google account can be selected on the device.

### Version and validation
- **Android metadata:** `versionName 3.1.1`, `versionCode 56`, `targetSdk 36`, `compileSdk 37`.
- **Firebase requirement:** The Vivo Android app `com.tencent.qqmusic` must have the release-signing SHA-1 registered in the same Firebase project, and the regenerated `google-services.json` must include its Android OAuth client before Google sign-in can be validated.
- **Device validation:** The v3.1.1 Vivo Origin variant was installed on the user's Vivo device and Google Sign-In was confirmed working after registering the Vivo Android OAuth client and updating the Firebase configuration.


---

## [3.1] - 2026-12-25

### Added
- **SYMPHONY account identity:** Add Firebase Authentication flows for email/password registration, email verification, sign-in and password reset, plus Google Credential Manager and Facebook Login token exchange.
- **Profile & account:** Add a SYMPHONY profile surface with account identity, profile basics and sign-out while preserving guest mode, backup restore and offline downloads. YouTube Music remains a separate connection under Settings.
- **Premium login experience:** Add a cinematic aurora background, a contained animated audio-spectrum hero, colour-shifting music-note marks and a subtle SYMPHONY wordmark shimmer. The sign-in card, fields, button layout and navigation remain unchanged.

### Fixed
- **Launch safety:** Defer Facebook SDK access and callback-manager creation until the Facebook sign-in action is tapped and the SDK is explicitly initialized.
- **Google sign-in resource retention:** Keep the dynamically resolved Google Web OAuth client ID in optimized release builds.

### Version and validation
- **Android metadata:** `versionName 3.1`, `versionCode 55`, `targetSdk 36`, `compileSdk 37`.
- **Build delivery:** Main-branch APK and signed AAB are built by separate GitHub Actions workflows. AAB automation uploads a CI artifact only; it does not submit to Google Play.
- **Provider validation:** CI checks build-time Firebase and Facebook configuration presence. Physical-device verification of email, Google and Facebook provider flows remains necessary because build success alone does not validate third-party console settings.
- **vivo Origin Island packaging:** The release workflow includes the separate `com.tencent.qqmusic` package only when `google-services.json` contains a matching Firebase Android client. Otherwise that variant is withheld rather than publishing a build whose Firebase sign-in cannot initialize. The standard `com.symphony.app` package retains the configured account providers.
- **Publication status:** This entry records the v3.1 main-branch source update. A GitHub Release/tag and any Play Store submission are separate, explicit actions.

---

## [3.0] - 2026-12-22

### Added
- **Cross-market Flow recommendations:** Supplement the existing swipe catalogue with current YouTube Music chart tracks from India, the US, UK, Korea, Japan, Brazil, Indonesia and Mexico. The Flow layout, controls, queue and Home shelves remain unchanged.
- **Market-safe retry:** Preserve an explicitly requested chart region when an InnerTube request retries with a clean context.

### SYMPHONY Jam
- **Connection reliability:** Bound WebSocket handshakes to 60 seconds and room acknowledgements to 15 seconds; cancel timers on success, rejection, close, failure or disconnect.
- **Retryable failures:** Check room-request send results, show actionable server/timeout errors, restore Join/Create retry controls, and use connection-attempt generations so stale socket callbacks cannot overwrite a newer session.
- **Backend v0.1.1:** Include the independently maintained Go Jam service, permanent INDIA/WORLD station behavior, station-admin handoff, room/listener limits, per-connection throttles, track/artwork validation, invite page and Go race tests.
- **Beta limitation:** Jam room state remains in-memory. Backend persistence, edge-level per-IP abuse protection, monitoring and physical two-device Android acceptance remain outstanding; Jam is still beta.

### Playback and dependency updates
- **Stop on Recents removal:** New installs stop active playback and tear down the media foreground service when SYMPHONY is swiped away; the existing setting remains available to opt into continued background playback.
- **Media3:** Align ExoPlayer, OkHttp data source, HLS and DASH at 1.11.1, including upstream fixes relevant to secondary-player prewarming and concurrent Opus decoding.
- **FFmpeg:** Replace the previous decoder with Media3-matched `io.put:media3-ffmpeg-decoder:1.11.1+2`; enable it on supported 4 KB and 16 KB page-size devices and fail closed for unknown or unsupported sizes.
- **Stream extraction:** Update InnerTubeX to 0.14.0 and NewPipe Extractor to 0.27.2; adapt to InnerTubeX's five-flag stream-capability API.
- **Runtime/toolchain:** Update Ktor to 3.6.2, Coroutines to 1.11.0, Kotlin serialization to 1.13.0, and use Kotlin 2.4.21 with KSP 2.3.15.
- **Security:** Pin Android Guava to 33.8.0-android, which includes the fix for CVE-2026-102554.
- **Licensing:** Add third-party notices for the replacement FFmpeg decoder (Apache-2.0 Java/JNI wrapper and LGPL-2.1-or-later bundled FFmpeg).

### Version and validation
- **Android metadata:** `versionName 3.0`, `versionCode 48`, `targetSdk 36`, `compileSdk 37`.
- **Automated checks:** The consolidated PR must pass its selected playback/download/scrobbler regression tests and release APK build before merge. CI results are linked from the workflow.
- **Device validation:** CI does not replace real-device checks for long playback, Bluetooth/headset controls, crossfade, USB DAC routing, background playback, 16 KB-page hardware and in-place upgrade/data retention.
- **Google Play:** The signed AAB workflow metadata is updated for v3.0. No Play Console upload or Google Play publication is performed by the GitHub APK release.

---
## [2.7] - 2026-12-07

### Changed
- **Independent SYMPHONY identity:** Replaced the legacy Jam service defaults and invite hosts with the SYMPHONY-owned Jam beta endpoint. User-configured custom Jam servers remain supported.
- **Preference namespace migration:** Renamed app-owned persisted settings from the former `lw_*` namespace to `symphony_*`. A one-time DataStore migration carries existing values forward, including themes, EQ, sessions, scrobbler credentials and Jam settings.
- **Backup compatibility:** Older backup files using `lw_*` preference names are normalized during restore; current `symphony_*` values take precedence if both forms are present.

### Validation and release notes
- **Android metadata:** `versionName 2.7`, `versionCode 47`, `targetSdk 36`, `compileSdk 37`.
- **Automated validation:** [Build SYMPHONY APK #390](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/47853519078) passed against the v2.7 source, including download/playback/scrobbler regression tests, release APK compilation, APK signature verification and artifact upload.
- **Jam status:** The SYMPHONY Jam service remains beta and uses in-memory room state. Two-device acceptance testing is still required before it is described as production-ready.
- **Device validation:** In-place upgrade/data retention and hardware-specific playback should be confirmed on physical devices; CI alone does not establish those behaviours.

---

## [2.6] - 2026-12-01

### Added and changed
- **Preference-matched launch identity:** The in-app startup gate reads the persisted App Icon preference and displays the matching Purple Glass, Desktop, Pure White or Obsidian Black artwork above the `SYMPHONY` wordmark. It waits for the saved preference before rendering, avoiding a brief Purple Glass flash when another icon is selected. The Android OS-owned launch splash remains separate; the in-app `Preparing your music` loader is retained.
- **Extractor dependency updates:** Updated InnerTubeX from `0.11.2` to `0.13.2`, NewPipe Extractor from `v0.26.5` to `v0.27.1`, and jsoup from `1.18.3` to `1.24.1`.
- **InnerTubeX adapter compatibility:** Updated the stream-capability adapter for the four-argument API. HLS and bounded-range audio remain enabled; SABR and progressive/muxed streams remain disabled for SYMPHONY's audio-only playback path.
- **Release-note automation:** The GitHub release workflow extracts the matching version section from this changelog when manual release notes are omitted. Manually supplied notes take precedence; a missing version section stops publication.

### Validation and publication
- **Source merge:** PR [#20](https://github.com/smrutiranjandev0p/SYMPHONY/pull/20) was merged into `main`; merge commit: `d55b9c911aa3482085bd5446ad3889536bc63697`.
- **APK build checks:** [Build SYMPHONY APK #341](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46568083130) completed successfully for the v2.6 source snapshot.
- **Published release:** [SYMPHONY 2.6](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/2.6) was published on 1 December 2026.
- **Release workflow:** [Publish Selected Release #16](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46570500496) completed successfully, including all four APK builds, signature verification, SHA-256 checksum generation and release publication.
- **Published assets:** `SYMPHONY-v2.6-universal.apk`, `SYMPHONY-v2.6-universal-uncompressed.apk`, `SYMPHONY-v2.6-vivo-origin.apk`, `SYMPHONY-v2.6-android7.apk` and `SHA256SUMS.txt`.
- **Android metadata:** `versionName 2.6`, `versionCode 46`, `targetSdk 36`, `compileSdk 37`.
- **Play Store status:** Play Console identity verification is complete. The Play Store AAB build/upload, store listing, Data safety and other policy declarations, testing and Google review are not part of this GitHub APK release.
- **Device testing:** Automated CI and release signature checks passed. Physical-device installation, in-place upgrade, selected-icon splash behaviour, vivo OriginOS integration and hardware-specific playback/audio behaviour should be validated on target devices; CI alone does not establish those results.

---

## [2.5] - 2026-11-28

### Changed
- **Release version:** Updated Android `versionName` to `2.5` and incremented `versionCode` to `45`.
- **Release source:** Packaged the latest committed `main` branch snapshot.
- **Release automation:** Updated the GitHub release workflow and aligned the Play Store AAB workflow's version checks for a separately requested store build.

### Published release
- **GitHub Release:** [SYMPHONY 2.5](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/2.5) is published (not a draft or prerelease).
- **APK build:** [Workflow #246](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46175694241) completed successfully.
- **Release publication:** [Workflow #15](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46175694173) completed successfully, including all four APK builds, signature verification, checksum generation and GitHub Release publication.
- **Debug build:** [Workflow #112](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46175671086) completed successfully.
- **Assets:** Universal, Universal Uncompressed, vivo Origin Island and Android 7 legacy APKs are attached, together with `SHA256SUMS.txt`.
- **Android metadata:** `versionName 2.5`, `versionCode 45`, `targetSdk 36`, `compileSdk 37`.

### Scope and validation
- This is a version refresh/repackaging of the latest `main` source snapshot. No new application features or fixes are claimed in this release.
- CI confirms the automated build, signing and publication steps completed. Physical-device installation, in-place upgrade, launcher icon switching, vivo OriginOS integration and hardware-specific playback/audio behaviour still require device testing.
- The Google Play AAB build and Play Console submission are separate tasks and were not run as part of this GitHub APK release.
---

## [2.3] - 2026-11-28

### Changed
- **Play Store compatibility:** Raised target SDK to Android 16 (API 36) for new Google Play app submission requirements.
- **Version metadata:** Set `versionName` to `2.3` and Android `versionCode` to `43`.
- **Splash identity:** Carries forward the verified current Purple Glass splash artwork reference from the corrected v2.2 test build.

### Release preparation
- GitHub APK release and Play Store Android App Bundle are built as separate deliverables.
- A dedicated Play Store AAB workflow is added for signed `bundleRelease` output.
- Store listing, privacy policy, Data safety, content rating, app access, permission declarations, closed testing and production access remain Play Console tasks and must be completed before public launch.
- **Device validation:** v2.2 corrected splash build was confirmed working by the developer. The v2.3 target-SDK update still requires regression and device testing.

---

## [2.2] - 2026-11-28

### Fixed
- **Android launch splash identity:** Replaced the system splash animated icon reference to the legacy launcher mipmap with the current dedicated SYMPHONY Glass Wave logo drawable, preventing the outdated icon from appearing during the initial launch frame.
- **Flow Heartfall lighting:** Reworked floating hearts with a brighter pink/red gradient, ambient glow, subtle depth shadow and glossy specular highlights to improve visibility and create a dimensional glass-like appearance.

### Changed
- **Heartfall rendering:** Preserved the existing particle movement, density settings, Flow lifecycle gating and Canvas-based rendering while upgrading the heart finish.
- **Version metadata:** Set `versionName` to `2.2` and Android `versionCode` to `42`.

### Validation
- **Release published:** [SYMPHONY 2.2](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/2.2) is live with Universal, Universal Uncompressed, vivo Origin Island and Android 7 legacy APK variants plus SHA-256 checksums.
- **Release workflow:** [#46159199537](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46159199537) completed successfully, including all APK builds, signature verification, checksum generation and GitHub Release publication.
- **Build workflows:** [Build SYMPHONY APK #235](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46159199520) and [Android Debug APK #107](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46159180065) completed successfully.
- CI confirms automated build, signing verification and publication. The updated splash appearance, Heartfall visuals, installation and upgrade behaviour still require physical-device verification.

---

## [2.1] - 2026-11-27

### Added
- **Flow Atmosphere:** Added seven independently selectable Flow visual effects: Heartfall, Audio Reactive Aura, Cinematic Motion, Stardust, Aurora Flow, Light Sweep and Dreamy Bokeh.
- **Atmosphere controls:** Added intensity, particle density and audio-sensitivity controls with persistent preferences.
- **Premium artwork borders:** Added No Border, Titanium, Crystal, Aurora, Obsidian and Prism styles, with the original slim border restored as the baseline treatment.
- **Documentation index:** Organized project documentation into design, architecture and development sections.

### Changed
- **Flow lifecycle:** Atmosphere effects are scoped to the visible Flow screen and pause when Flow is not in the foreground.
- **Audio reactivity:** Audio Reactive Aura uses the existing playback analyser; it does not request microphone permission.
- **Version metadata:** Set `versionName` to `2.1` and Android `versionCode` to `41`.

### Validation
- Merged Flow Atmosphere/artwork-border work and repository documentation organization into `main`.
- **Release published:** [SYMPHONY 2.1](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/2.1) is live with Universal, Universal Uncompressed, vivo Origin Island and Android 7 legacy APK variants plus `SHA256SUMS.txt`.
- **Release workflow:** [#45943681827](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45943681827) completed successfully, including APK builds, signer-certificate verification, checksum generation and GitHub Release publication.
- **Build workflows:** [Build SYMPHONY APK #45943681807](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45943681807) and [Android Debug APK #45943681925](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45943681925) completed successfully.
- CI confirms the automated build and publication steps. Physical-device installation, in-place upgrade, Flow effects, icon switching and hardware-specific playback behaviour still require testing on the target device.

---

## [2.0] - 2026-11-26

<https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/2.0>

### Added
- **Purple Glass launcher identity:** Added the supplied deep-violet glass adaptive launcher icon with the SYMPHONY treble-clef and waveform mark.
- **Monochrome launcher artwork:** Added matching monochrome artwork for supported themed-icon launchers.
- **Launcher editions:** Restored dedicated Desktop, Pure White and Obsidian Black launcher artwork resources.

### Changed
- **Appearance icon selector:** Uses the supplied Purple Glass artwork in the selector and selected-icon header; Desktop, Pure White and Obsidian Black previews each reference their own artwork.
- **Adaptive launcher resources:** Updated adaptive icon foreground/background assets while retaining the existing launcher-alias switching architecture and selectable icon editions.
- **Playback stack:** Aligned AndroidX Media3 ExoPlayer, OkHttp datasource, HLS and DASH modules on 1.9.0, with Jellyfin FFmpeg decoder 1.9.0+1; updated custom audio sink implementations and player callbacks for the Media3 API.
- **Flow live recommendations:** Flow's vertical pager observes the active live playback queue while Flow owns playback, exposing radio-continuation tracks appended in the background to manual swiping. Existing recommendation ordering, deduplication, radio continuation and stream resolution remain intact.
- **Stream resolution:** Retained the InnerTubeX-first stream resolution path and NewPipe fallback architecture.
- **Version metadata:** Set `versionName` to `2.0` and Android `versionCode` to `40`.

### Validation and release
- **Published:** [SYMPHONY 2.0](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/2.0).
- **Release workflow:** [#45819793575](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45819793575) completed successfully.
- The workflow built the Universal, Universal Uncompressed, vivo Origin Island and Android 7 legacy APK variants, verified APK signatures, generated SHA-256 checksums and published the GitHub Release.
- **Android compatibility:** Universal and uncompressed universal builds target Android 10+; the legacy build targets Android 7.0–9.0. The vivo Origin Island build is a separate package for supported vivo OriginOS configurations.
- Android 7–11 devices may use a translucent acrylic fallback instead of platform-dependent live-blur effects.
- CI verifies the automated build and publication steps. Physical-device installation, in-place upgrade, OEM launcher icon switching and device-specific playback/audio behaviour still require testing on the relevant hardware.

### Release assets
- `SYMPHONY-v2.0-universal.apk` — recommended Android 10+ package.
- `SYMPHONY-v2.0-universal-uncompressed.apk` — uncompressed Android 10+ package.
- `SYMPHONY-v2.0-vivo-origin.apk` — separate vivo Origin Island edition.
- `SYMPHONY-v2.0-android7.apk` — Android 7.0–9.0 legacy package.
- `SHA256SUMS.txt` — SHA-256 checksums for release assets.

---
 
## [1.5] - 2026-11-25

### Fixed
- **Home → Flow playback reflection:** Flow now places the currently playing YouTube Music track at the front of its visible track collection so the Flow artwork and track details can reflect playback started from Home.
- **Settings → Flow return reset:** Flow ignores the initial restored pager page as a user selection. Returning from Settings no longer automatically sends a play command for Flow's first recommendation and overwrites the active Home track.

### Changed
- **Shared playback source of truth:** Flow reads the app-wide MusicPlayer state for the active track and playback status rather than assuming its first recommendation is the active song.
- **Version metadata:** User-facing `versionName` is `1.5`; Android `versionCode` is `38`.
- **Release workflow:** Updated the release workflow trigger and manual defaults for tag `1.5`.
- **Documentation:** Updated README download/release references and project metadata for v1.5.

### Validation
- GitHub Actions build and debug workflows are running for the v1.5 source changes. Their results and release asset links will be added after completion.
- Automated CI does not prove physical-device behaviour. Home → Flow track reflection, Settings → Flow return behaviour, playback-position continuity and device-specific audio must still be checked on a real device.
- Flow's current catalogue is YouTube Music-track based; local-only tracks without a YouTube video ID are not represented by this specific synchronization change.

---

## [1.4] - 2026-11-25

### Added
- **InnerTubeX playback integration:** Added the InnerTubeX-based stream extraction path to the playback stack, with the existing NewPipe/local resolver path retained as a fallback.
- **About & System build details:** The About area displays the installed app version and Android build number.
- **Release showcase:** Added the current SYMPHONY v1.4 promotional banner to the repository README.

### Changed
- **Version metadata:** User-facing `versionName` is `1.4`; Android `versionCode` is `37`.
- **Launcher identity:** Refreshed the alternate launcher icon artwork around the Glass Wave treble-clef and waveform identity while preserving the individual Desktop, Pure White and Obsidian Black backgrounds.
- **Appearance selector:** Updated the icon previews so Glass Wave, Desktop, Pure White and Obsidian Black show their corresponding selectable artwork.
- **Documentation:** Reworked the README download guidance, feature overview, audio/streaming architecture, updater behaviour, development instructions and verification notes.

### Fixed
- **Icon consistency:** Aligned the Appearance selector previews with the artwork used by their corresponding launcher aliases.
- **README artwork path:** Corrected the hero image reference to the uploaded v1.4 banner asset.

### Release assets
- `SYMPHONY-v1.4-universal.apk` — recommended Android 10+ release.
- `SYMPHONY-v1.4-vivo-origin.apk` — separate vivo OriginOS-targeted package.
- `SYMPHONY-v1.4-android7.apk` — Android 7–9 legacy package.
- `SYMPHONY-v1.4-universal-uncompressed.apk` — uncompressed universal package.
- `SHA256SUMS.txt` — SHA-256 checksums for published assets.

### Validation
- **Android build workflow:** [#45563020342](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45563020342) completed successfully.
- **Release publication workflow:** [#45563020178](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45563020178) completed successfully.
- The release assets were published to [GitHub Release 1.4](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/1.4).
- Automated CI does not prove physical-device installation, in-place upgrade, OEM launcher refresh, vivo OriginOS integration or hardware-specific audio/torch behaviour. Those checks remain device-dependent.

---

## [1.3] - 2026-11-25

### Added
- **Party Torch Light Studio:** Long-pressing Party Torch opens a dedicated control sheet. Adjustable flash strength is exposed only when the device reports compatible hardware support; otherwise the app retains standard torch behaviour.
- **README showcase refresh:** Replaced the previous logo-led banner with a product showcase reflecting Flow, Appearance, Statistics and Library.

### Changed
- **Unified icon family:** Desktop, Pure White and Obsidian Black icon editions use the Glass Wave treble-clef and waveform artwork while retaining their distinct backgrounds.
- **Version metadata:** User-facing `versionName` is `1.3`; Android `versionCode` is `36`.
- **Documentation:** Updated download links, APK variant guidance, feature descriptions, visual customisation notes, project structure and release verification status.

### Validation
- **Android build:** GitHub Actions build workflow [#45545506080](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45545506080) completed successfully.
- **Release publication:** GitHub Actions release workflow [#45545506015](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45545506015) completed successfully.
- **Published:** [SYMPHONY 1.3](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/1.3) is live with universal, Android 7+, uncompressed universal and vivo Origin APK variants plus `SHA256SUMS.txt`.
- Physical-device installation, in-place upgrade and hardware-specific torch behaviour still require device testing.

---

## [1.2] - 2026-11-25

### Changed
- **Flow controls:** Removed the redundant dashboard shortcut and enlarged the search and settings targets with status-bar-aware top spacing.
- **Playback layout:** Moved the primary play/pause action into a prominent centred glass-style control; kept Like, More and Lyrics actions available below the track details.
- **Flow mini-player:** Suppressed the global bottom mini-player only while the Flow tab is active, avoiding duplicate playback controls without changing the other tabs.
- **Heart animation:** Increased the floating hearts' travel distance and animation duration.
- **Auto-advance sync:** Flow follows the current queue item when playback advances automatically, while manual swipes continue to select and play the chosen recommendation.
- **Party Torch:** Added an opt-in Flow control that uses the active playback audio session to detect waveform peaks and pulse the device flash. Camera and microphone permissions are requested only after enabling it; pulses are rate-limited and the torch is switched off when playback pauses or Flow is left.
- **Launcher identity:** Pointed both adaptive default launcher masks to the Glass Wave foreground artwork so the icon selector's default and installed launcher icon agree.
- **Version metadata:** Set user-facing `versionName` to `1.2` and Android `versionCode` to `35`.

### Validation
- The v1.2 source changes were included in the release line. Refer to the [1.2 release](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/1.2) for the published assets.

---

## [1.1] - 2026-11-25

### Added
- **Glass Wave identity:** A glass-effect treble-clef mark layered over a blue, violet and rose audio waveform, with a midnight-blue glass icon treatment.
- **App icon selector refresh:** A redesigned Appearance icon picker with visual previews, selection state and updated icon descriptions.
- **Repository-owned update flow:** The in-app update checker and release fallback point to the SYMPHONY GitHub repository.

### Changed
- **Fresh version line:** User-facing version name is `1.1`; Android's internal version code is `34` to preserve monotonic upgrade compatibility.
- **Release workflow defaults:** Manual release tag and title defaults use 1.1.
- **Appearance identity:** The default launcher choice is named Glass Wave.
- **Settings integration:** The refreshed icon picker uses the existing icon preference and launcher-alias switching logic.
- **Project documentation:** README and release documentation describe the SYMPHONY project and its current release identity.

### Fixed
- **Settings integration:** Updated the icon selector call site to match the component signature.
- **Updater fallback:** Removed the previous external release-page fallback in favour of this repository's Releases page.

### Release verification
- **Published:** GitHub Release [1.1](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/1.1) is live.
- **CI:** Release workflow run [#45482588828](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/45482588828) completed successfully, including Android APK builds, signing verification and release publication.
- **Assets:** Universal APK, uncompressed universal APK, Android 7 legacy APK, vivo Origin edition APK and SHA-256 checksum file were attached to the release.
- Installation and in-place upgrade behaviour still need validation on physical Android devices.
