# SYMPHONY Google Play v3.0 readiness — 22 December 2026

## Candidate identity

- App: SYMPHONY — Music Player
- Package: `com.symphony.app`
- Play version: `3.0` / `versionCode 49`
- Target SDK: 36; compile SDK: 37
- Candidate branch: `play-store-v3.0-candidate`
- Release-preparation PR: [#35 — SYMPHONY Play Store v3.0](https://github.com/smrutiranjandev0p/SYMPHONY/pull/35) — merged 22 December 2026 into `play-store-release` as commit `4a8696026870c74992c37ffc7fac4e5c8d5da205`.
- Public direct APK release: v3.0 / `versionCode 48`; separate from the Play build.

## Play edition scope

The Play-specific Flow route is `PlayStoreLocalFlowScreen`, not the direct APK's network-backed discovery screen. It now uses only imported local `GeneratedTrack` items and implements:
- Vertical swipe between local tracks, with local queue playback and automatic page sync.
- Full-screen local artwork with the selected border style and saved atmosphere effects.
- Slow cinematic artwork motion from the selected Flow appearance settings.
- Favourite toggle, play/pause, and a local-library management sheet.
- Party Torch, driven by the current local playback audio session and foreground-page state.
- An empty state that directs first-run users to choose a local folder instead of suggesting online catalogue search/account connection.

The route keeps radio continuation disabled and does not use online catalogue APIs, YouTube extraction, Spotify streaming or cross-market charts.

The Play edition carries the v3.0 Flow presentation (artwork-first vertical cards, selectable artwork borders, configurable atmosphere, favourite control and Party Torch UI) and the updated local playback/settings foundation. The Play edition intentionally does not advertise or bundle the direct APK's online extraction/streaming/download workflow, cross-market Flow chart aggregation, or Jam room/chat surfaces. The store listing remains a local-library music-player listing.

Playback and compatibility work includes Media3 1.11.1, the Media3-matched LGPL FFmpeg decoder with API/page-size guards and platform-codec fallback, and updated loudness/stream alignment. Legacy `lw_*` preferences migrate into the `symphony_*` namespace.

## Backup privacy correction

The in-app Backup & Restore text says login credentials and session tokens are excluded. The v3.0 candidate briefly diverged from that promise by including them in plain JSON exports. The candidate has now been corrected:

- JSON backup exports redact reusable Last.fm, ListenBrainz, Libre.fm, YouTube Music and Spotify credentials/cookies.
- Restore also discards sensitive keys from older `lw_*` backups.
- The optional keep-current-session path only retains credentials already on the device.
- Failed restore rollback uses an in-memory snapshot, so restoring a file does not log the user out if rollback is needed.
- Regression tests cover export redaction, normal import, legacy import and keep-current-session behavior.

## CI and artifact state

- Earlier corrected navigation-preference CI: [run #51018509527](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51018509527) passed its 1,257 Play unit tests, runtime dependency boundary, signed AAB build, bundletool validation, manifest, signature and DEX checks.
- That run produced artifact `17531101095`, but it predates the backup privacy correction and is **superseded — do not upload it**.
- Backup fix commit: `97a448246a72c1f01342f67dda6a6d56967dc1eb`.
- Backup regression-test commits: `982c34c1278ecf9213a21efb021679079f61030d` and `22275d6b4751a0e60ae59829ac58049fcf212449`, plus `0f63ae823fedfb02eebe57977c85b64f95dd6310` for failed-restore rollback preserving existing credentials.
- Backup-regression workflows [#51021478281](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51021478281) and [#51022569720](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51022569720) were automatically cancelled as further regression coverage was added.
- Workflow [#51022961787](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51022961787), commit `0f63ae823fedfb02eebe57977c85b64f95dd6310`, passed the APK source compile and 1,257/1,258 unit tests. The new backup redaction and rollback tests passed; the sole failure was the non-YouTube range fallback test.
- The range-transfer race was fixed in commit `f2cd1cca94d79e8ad61e0adfe272dd89021a7699`; regression tests for providers with and without range support were added in commit `6189960602159577c57204736d93dd0b13936387`.
- Latest corrected-source workflow: [#51025362543](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51025362543), head commit `6189960602159577c57204736d93dd0b13936387`. It must pass the expanded Play unit test suite and all bundle/signature/manifest/DEX gates before merge or upload.

## Corrected v3.0 AAB artifact — passed

- Final corrected-source workflow [#51026201203](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51026201203) completed successfully on app source commit `a909b0e086daa3b4b762e4c856ee71018866ef3c`.
- All gates passed: APK-source compilation, all Play unit tests, runtime dependency boundary, signed Play AAB build, pinned Google bundletool validation, merged manifest/updater flag, AAB signature/metadata and DEX scan.
- GitHub Actions artifact: `SYMPHONY-v3.0-Play-Store-AAB`, artifact ID `17534236447`.
- AAB filename: `SYMPHONY-v3.0-Play-Store.aab`; package `com.symphony.app`; versionName `3.0`; versionCode `49`; size `30,648,932` bytes.
- AAB SHA-256: `b0737cda1127262e62e432d5f0a7a69ae8aa61a67343d8f0149f9cdb83e13950`.
- Independent archive check passed; JAR signature verification passed. Upload-key signer SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`, matching the existing public v2.6 APK certificate. This does not prove the Google-held Play App Signing certificate; inspect that separately in Play Console.

## Genuine Play screenshot validation

- The screenshot workflow runs on both `play-store-v3.0-candidate` and `play-store-release`.
- It stages a synthetic demo MP3, imports `Music/SYMPHONY` through Android's real Storage Access Framework folder picker, waits for the demo track to appear in Flow, then captures genuine UI screenshots.
- First capture attempt [#51026789902](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51026789902) successfully installed and validated the exact signed Play AAB, but the Android emulator/QEMU process exited immediately after the real SAF folder-picker button was tapped. No screenshot PNGs were produced; diagnostics artifact `17533303897` records `no devices/emulators found` and no QEMU process.
- Recovery changes: commits `4d95315e1f34ea9dec72ff82b42372d9a0f753c6` and `269316106f475956a12c050401af368fcf15a85f` add one automatic relaunch of the existing AVD without wiping its app data, relaunch the app, retry the complete SAF import flow once, and avoid restarting the ADB server during QEMU recovery.
- Candidate screenshot retry: [#51029843501](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51029843501), still in progress after its build stage.
- Release-branch screenshot workflow: [#51030287397](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51030287397), in progress after emulator setup.
- Only validated PNGs from a successful run may be used in the Play listing.

## Public privacy policy

- The Party Torch disclosure was corrected in a separate, documentation-only PR [#36](https://github.com/smrutiranjandev0p/SYMPHONY/pull/36) and merged to `main` as `f7bf41444a657b09a7d7bf5278ef05c266d2b59d`.
- GitHub Pages deployment workflow [#51023561674](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51023561674) completed successfully.
- Public URL: https://smrutiranjandev0p.github.io/SYMPHONY/privacy-policy/
- The public text now explains that `RECORD_AUDIO` is used for user-initiated recognition and to read the app's own playback waveform locally for Party Torch; it states that Party Torch does not record microphone audio or transmit waveform data.

## Current Google Play policy gates (checked 22 December 2026)

- New apps and app updates must target Android 16 / API 36 or higher as of 31 August 2026. The candidate is configured with `targetSdk 36` and `compileSdk 37`; the target-API threshold is met. Official policy: https://support.google.com/googleplay/android-developer/answer/11926878
- For personal developer accounts created after 13 November 2023, production access requires a closed test with at least 12 testers opted in continuously for 14 days, then an application for production access. Internal testing remains available as an earlier testing track. Confirm whether the account already has production access or has completed this requirement. Official guidance: https://support.google.com/googleplay/android-developer/answer/14151465
- Play App Signing uses separate upload and app-signing keys. The local AAB must be signed with the registered upload key; the Google-held app-signing certificate must be checked in Play Console separately. Do not infer the Google app-signing certificate from the local keystore. Official guidance: https://support.google.com/googleplay/android-developer/answer/9842756

## Latest corrected v3.0 CI status

- Candidate AAB workflow [#51026201203](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51026201203), app source commit `a909b0e086daa3b4b762e4c856ee71018866ef3c`, completed successfully. All 18 workflow steps passed: APK-source compilation, all Play unit tests, runtime dependency boundary, signed AAB build, pinned Google bundletool validation, merged manifest/updater flag, signer metadata and DEX exclusion scan.
- AAB artifact: `SYMPHONY-v3.0-Play-Store-AAB`, GitHub artifact ID `17534236447`, 30,648,932 bytes.
- AAB SHA-256: `b0737cda1127262e62e432d5f0a7a69ae8aa61a67343d8f0149f9cdb83e13950`.
- Local archive/checksum verification succeeded; `jarsigner -verify` succeeded. Signer SHA-256 is `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`, matching the existing public v2.6 APK certificate and verified code-46 baseline. The Google-held Play App Signing certificate still needs its separate Console check.
- The app source in the passed AAB is unchanged by later screenshot/documentation commits. PR #35 is merged into `play-store-release` as `4a8696026870c74992c37ffc7fac4e5c8d5da205`; `main` and the public direct APK release remain unchanged.
- Fresh release-branch AAB CI [#51030296199](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51030296199) is running on the merge commit. Fresh release-branch screenshot CI [#51030287397](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51030287397) is also running.
- No AAB has been uploaded to Google Play and no testing-track or production rollout has been started.

## Release-branch rerun and screenshot recovery — 22 December 2026

- The merged release-branch AAB workflow [#51030296199](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51030296199), on merge commit `4a8696026870c74992c37ffc7fac4e5c8d5da205`, completed successfully with all 18 workflow steps passing.
- Exact release-branch artifact: `SYMPHONY-v3.0-Play-Store-AAB`, GitHub artifact ID `17535387015`; AAB size `30,648,936` bytes. SHA-256: `e4a7a213254e3a4fdb3b2260243a8bf1ec9efaa357f29171f19d2d81d6810a68`.
- Independently downloaded archive/checksum verification and `jarsigner -verify` succeeded. Upload-key signer SHA-256 remains `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`, matching the prior public release signer.
- The exact release-branch unit-test report artifact `17535217135` contains 188 XML suites and 1,259 tests: zero failures, zero errors and zero skipped.
- Candidate screenshot retry [#51029843501](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51029843501) failed after the emulator/QEMU process exited during Android Storage Access Framework folder import; no screenshot PNGs were produced. Diagnostics showed the ADB recovery path could restart the ADB server while an emulator recovery was already underway.
- Fix commit `cbb5ec1c453d6c82a1c45eef18566699564efc7c` adds a guard against restarting ADB during the one allowed emulator recovery. Fresh release-branch screenshot run [#51033187070](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51033187070) is running with that fix. The prior release screenshot run [#51030287397](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51030287397) was superseded by the corrected push.
- No screenshot assets have been accepted for the Play listing yet. No Google Play Console AAB upload, testing rollout or production submission has occurred.


## Local Flow refresh correction — 22 December 2026

- Android 16 screenshot run [#51033187070](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51033187070) kept the emulator alive and completed SAF folder selection, then displayed the import report `1 added • 0 updated • 0 unchanged`. However, Play Store Flow remained on its empty state and the harness timed out waiting for the imported track title. No PNG screenshots were produced.
- Root cause addressed: `PlaylistRepository.playlists` first performed a Room read and only then subscribed to a no-replay `MutableSharedFlow`. A playlist update during the initial read could be lost, leaving the UI on a stale snapshot. The change stream now replays its most recent invalidation.
- Regression test `playlistsFlowReplaysMutationThatArrivesDuringInitialRead` simulates an update while the first Room read is suspended and asserts the collector receives the refreshed snapshot.
- Fix PR [#37](https://github.com/smrutiranjandev0p/SYMPHONY/pull/37) was squash-merged into `play-store-release` as `eace54ad16fd322a590725d85ed785cb637adb2b`. `main` and the public direct APK line remain unchanged.
- Fresh Play AAB/test workflow [#51036154272](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51036154272) is queued; screenshot workflow [#51036154181](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51036154181) is running on the corrected release commit.
- Treat screenshot assets as outstanding until a successful artifact is uploaded and its PNGs inspected. Google Play Console upload, testing rollout and production submission remain not performed.

## Google Play Console gates

The last documented Console audit (3 December 2026) recorded the app record and basic listing fields as created, but Data Safety, content rating, target audience, real device screenshots and some contact/listing details still incomplete. Play App Signing enrollment was shown as “In use”, but the actual Classical app-signing fingerprint had not been copied and compared with the existing direct APK certificate.

Before any AAB upload:
1. Read the registered Play App Signing certificate in Play Console and compare it with the verified upload/build certificate and existing APK update path.
2. Complete Data Safety, content rating, target audience, app access, permissions and other required declarations from the exact Play build and its data flows; do not guess.
3. Upload genuine screenshots and complete the listing/support contact details.
4. Review the exact replacement AAB in Play Console App Bundle Explorer and test it through Internal testing before any closed or production release.

No Google Play AAB upload, testing-track rollout, production submission or publication is claimed by this status note.


## Final Play branch verification — 22 December 2026 (latest)

- Latest Play release source commit: `4a3271b7185bd48b7bf37acf7467adb177b21077`.
- Release AAB workflow [#51038939390](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51038939390) completed successfully.
- Exact artifact: `SYMPHONY-v3.0-Play-Store-AAB`, artifact ID `17538727894`; size 30,648,956 bytes.
- Independently downloaded AAB SHA-256: `9dbab4959e0a88c4a49ca7960cdf8df47b25cf5f5a67459b18655ea7e2483fd6`. The downloaded AAB matches the archive's embedded SHA-256 manifest byte-for-byte; `jarsigner -verify` exits 0.
- Unit-test report artifact `17540025198`: 188 XML suites, 1,260 tests, zero failures, zero errors, zero skipped.
- CI passed bundletool validation, manifest/version checks, pinned upload-signing certificate fingerprint match, signed bundle metadata, and Play variant DEX exclusion scan.
- Latest app source remains `play-store-release`; `main` and the public direct APK distribution path were not modified by this Play-only release build.
- Emulator screenshot workflow [#51038939463](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51038939463) failed after Android 16 reported ADB device state `device` but repeatedly returned empty shell probes. QEMU remained alive and boot logs reported boot completion; this is an ADB shell transport failure, not evidence of an app crash.
- Screenshot harness fix commit `5478221a3bc9ffbb9040a958626326a6c14fcb89` disables PTY allocation for non-interactive `adb shell` commands. Retest [#51047341579](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51047341579) is the current screenshot attempt. Accept no screenshots until the run succeeds and the captured PNGs are inspected.
- No Google Play Console AAB upload, internal/closed-test rollout, production access application, review submission, or public publication has been performed.
- The Play Console audit dated 3 December 2026 remains the last verified Console state. It records incomplete listing graphics/screenshots, support contact, Data Safety, IARC rating, target audience, policy declarations, registered Play App Signing certificate comparison, and testing-track setup. Recheck the Console before treating any of these as complete.
- For the personal developer account created after 13 November 2023, Google requires at least 12 closed testers opted in continuously for 14 days before applying for production access. See [Google Play's official testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465).


## Selective mainline integration — 22 December 2026 (latest)

- CI review confirms the main branch v3.0 direct APK release is published: [GitHub Release 3.0](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.0). This is the direct-download distribution, not Google Play publication.
- Mainline Android release build [#51005334288](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51005334288), debug build [#51005334346](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51005334346), and Jam backend CI [#50995903306](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/50995903306) passed. Jam backend CI includes live HTTP/WebSocket smoke checks.
- A safe client-side Jam update was selectively ported from main into the Play branch in commit `90bb99c3f1affa66cd91328d74fce73a2b465e57`. It adds bounded WebSocket handshake and room-confirmation timeouts, checked room-request sends, connection-generation guards against stale callbacks, cancellation of stale timers/sockets, and actionable retry errors. The Play branch's existing Jam screen, ViewModel and protocol are identical to main; no blind branch merge was performed.
- Play bundle metadata now remains `versionName 3.0` and increments to `versionCode 50` (commit `80b53d42d66b36bc9c5c9dd20d15baaf72e88255`). The Play AAB workflow guard was aligned to code 50 in commit `cbca3fb66e92b746872d06f621ceef06aa57dc46`.
- New code-50 Play AAB workflow [#51052148084](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51052148084) is running; latest step observed: Play release source compilation. Previous code-49 AAB [artifact 17538727894](https://github.com/actions/runs/51038939390) is superseded for upload and must not be used as the current release candidate.
- Genuine Android 16 screenshot workflow [#51051983032](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51051983032) is running. Android SDK installation passed; signed Play variant build is in progress. The workflow includes the non-PTY ADB shell fix from commit `5478221a3bc9ffbb9040a958626326a6c14fcb89`.
- Main's cross-market YouTube Music chart supplement was deliberately not copied into the Play Store edition. Main's chart discovery relies on undocumented/private InnerTube endpoints and stream extraction; YouTube's published developer policies prohibit reverse-engineering undocumented services and restrict aggregating API data. Google Play separately prohibits apps that facilitate copyright-infringing streaming/downloads. The Play edition continues to fail closed for online YouTube Music access and plays user-owned local audio. See [YouTube API developer policies](https://developers.google.com/youtube/terms/developer-policies/) and [Google Play Intellectual Property policy](https://support.google.com/googleplay/android-developer/answer/9888072).
- Play-specific backup redaction, bounded range-download fallback, 16 KB FFmpeg compatibility, third-party license notices, local-only playback gates, and extractor exclusion checks were preserved.
- No main branch files were changed by this selective integration. No Google Play Console upload, internal/closed testing rollout, production access application, review submission, or publication has occurred.


## Code-50 Play AAB — final CI passed (22 December 2026)

- Updated Play build commit: `cbca3fb66e92b746872d06f621ceef06aa57dc46`.
- Final workflow [#51052148084](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51052148084) completed successfully, including Play source compile, all unit tests, dependency boundary, signed AAB, pinned bundletool validation, manifest/updater checks, signature/metadata verification, APK-extractor DEX exclusion, and artifact upload.
- Final artifact: `SYMPHONY-v3.0-Play-Store-AAB`, artifact ID `17544819668`; ZIP size 29,975,056 bytes.
- Extracted AAB: `SYMPHONY-v3.0-Play-Store.aab`, size 30,652,366 bytes; package `com.symphony.app`; `versionName 3.0`; `versionCode 50`; `targetSdk 36`.
- Independently downloaded AAB SHA-256: `99ee2e3d75a5e0931488585a53b1304f2bc327dbf67d95d0c1e4c890b7503da0`. Artifact checksum manifest matched the independently calculated AAB digest. `jarsigner -verify` succeeded and `keytool -printcert -jarfile` confirmed upload-key certificate SHA-256 `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`, matching the previously verified direct-release/upload certificate.
- Unit-test report artifact `17544048363` was independently parsed: 188 suites, 1,260 tests, zero failures, zero errors, zero skipped.
- Downloaded diagnostic artifact from screenshot run [#51051983032](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51051983032) confirmed the Play app built, signed and installed successfully; screenshot capture failed because the Android 16 emulator transport went offline while QEMU restarted. No app crash was observed and no PNG screenshots were produced.
- Screenshot retry [#51055093188](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51055093188) contains the revised repeated-offline reconnect logic and a longer shell-ready window. At this status update it has passed SDK installation and is building the signed Play variant; screenshot capture is not yet validated.
- The code-50 AAB is now the current verified Play candidate; all earlier code-49 Play bundles are superseded. This does not mean it has been uploaded to Play Console.


## Build 51 Play candidate — playback fix verified in CI (22 December 2026)

- Play source branch: `play-store-release`, commit `576f84d3a3e4af65574b067d6a9771477c6f8d3c`.
- Version metadata: `versionName 3.0`, `versionCode 51`, package `com.symphony.app`, `targetSdk 36`, `compileSdk 37`. This increments above the owner-provided installed Build 50 and keeps the visible version name at 3.0.
- Flow Pause fix was selectively ported to the Play edition: an active player/USB transport is paused before a recovery retry is considered. Regression tests cover active playback during buffering/recovery, stopped recovery retry, USB, cancellable play request, normal resume and Cast.
- Play AAB workflow [#51087491392](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51087491392) completed successfully. Source compilation, Play unit tests, dependency boundary, signed AAB build, bundletool validation, merged manifest/updater flag, signing metadata and APK-only extractor DEX exclusion all passed.
- Exact artifact: `SYMPHONY-v3.0-Play-Store-AAB`, artifact ID `17560986019`; contained AAB size 30,652,744 bytes.
- Independently downloaded AAB SHA-256: `61ce470d5476c878908c75299e7fba768ef35d0721bc0143e1ed175dfb68698c`. Embedded checksum matched. `jarsigner -verify` succeeded. Upload-key signer SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`, matching the prior verified release/upload certificate. The separate Play App Signing certificate still needs Console verification.
- Play test report artifact `17560402789`: 1,266 tests, zero failures, zero errors and zero skipped; 189 XML report files.
- Physical-device QA artifact `17560781343`: `universal.apk`, generated and signed from the same Build 51 Play AAB. QA APK SHA-256: `e49bd51efab92e0a514a3752363e628c919ffb3cd6fa7b56b8f1ae5467edbe3c`. This APK is for device testing only, not Play Console upload.
- About & System remains in the Play source. `SettingsScreen.kt` renders the shared `AboutCard`, which reads the actual `BuildConfig.VERSION_CODE`; Build 51 therefore appears in the About card without a hard-coded label. The separate Privacy & Legal entry is also retained.
- Mainline pause fix PR [#38](https://github.com/smrutiranjandev0p/SYMPHONY/pull/38) was merged as `f6ebea144732aff210142ed8de7133b9abe6c118` after its release APK CI passed. Mainline APK/debug CI for the merge commit is running separately; Play Store Build 51 does not depend on it.
- No AAB has been uploaded to Google Play, no testing track has been created, and no production rollout/review has started. A live Play Console state check was attempted through the connected browser but did not start because the metered browser wallet balance was insufficient. Recheck Console prerequisites, existing version/track history, Play App Signing certificate, listing declarations and account testing eligibility before uploading.
