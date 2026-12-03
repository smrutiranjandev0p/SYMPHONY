# SYMPHONY Google Play Console status — 3 December 2026

**App:** SYMPHONY – Music Player  
**Package:** `com.symphony.app`  
**Play Console app ID:** `4972287815695297662`  
**Developer account:** Personal account; Play Console account is active  
**Preparation branch:** `play-store-release`  
**Play candidate:** v2.6.1 / versionCode 47  
**AAB source commit:** `e39928425cdeee66a3556ca0a74af660de97ab10`  
**Successful CI:** [Build #46972456412](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46972456412)

## Target API compliance

Google Play's published 2026 requirement for new mobile apps and updates is Android 16 (API level 36) or higher from 31 August 2026. The v2.6.1 candidate targets API 36 and meets this minimum target requirement; this does not imply approval or satisfy the other policy/review checks. Official policy: https://support.google.com/googleplay/android-developer/answer/11926878

## Latest CI screenshot verification

- [x] Fresh code-47 Play variant build passed in screenshot workflow [#47115176981](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/47115176981).
- [x] Pinned Google bundletool 1.18.3 AAB validation passed in the same run.
- [ ] Android 16 emulator boot and genuine screen capture remain unverified; that run stopped at emulator boot because the runner could not find `adb`.
- [ ] The PATH and emulator startup/timeout diagnostics were hardened in commit `c0535c5aadfde52d9dafc5bc99505e1962162d4a`; follow-up workflow [#47125029243](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/47125029243) is running. It has passed SDK installation and is rebuilding the signed Play variant; emulator capture has not yet run.

## Confirmed in Play Console

- [x] App record created; initial app dashboard exists.
- [x] App type: App (not Game).
- [x] Pricing: Free.
- [x] Default language: English (United States).
- [x] Store title saved: `SYMPHONY – Music Player`.
- [x] Short description saved: `A personal music player for your library, playlists and audio controls.`
- [x] Full conservative local-music-player description saved.
- [x] Store category set to Music & Audio.
- [x] Privacy policy URL saved under App content → Privacy policy: https://smrutiranjandev0p.github.io/SYMPHONY/privacy-policy/
- [x] Ads declaration saved: “No, my app does not contain ads”.
- [x] App access / Sign in details declaration saved: “No” restricted sections; reviewer credentials not required for core functionality.
- [x] Developer Program Policies, Play App Signing Terms of Service and US export declarations were accepted during app creation.

## Not completed

- [ ] App icon and feature graphic upload. Assets are validated locally but the Play Console Asset Library opened a Google Drive picker; the connected browser could not attach the local files.
- [ ] At least two genuine phone screenshots from the exact Play build.
- [ ] Public support email and contact details.
- [ ] Data Safety declaration.
- [ ] IARC content rating questionnaire.
- [ ] Target audience and content declaration.
- [ ] Advertising ID, government apps, financial features, health apps and trader-status declarations where applicable.
- [ ] Final permissions / foreground-service and app-content checks.
- [ ] Internal testing release upload and rollout.
- [ ] Closed testing with the required opted-in testers and duration for this qualifying personal account.
- [ ] Production access and Google review.

No AAB has been uploaded, no testing track has been rolled out, and the app has not been submitted for review or published.

## Signing compatibility — critical open check

The signed v2.6.1 AAB has SHA-256:

`58c5f0941262c3029ada7fd2cc99f7b092edba0b124e3b86006372cc9d5a96b7`

Its JAR signing certificate SHA-256 is:

`E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`

The project's CI verification records this certificate as matching the existing public v2.6 APK. This is the certificate used by the existing direct-download APK line.

The current Play Console “Manage Play app signing” page reports enrollment **In use** and the selected key mode **Quantum-ready (beta)**. Classical and post-quantum SHA-256/SHA-1 fingerprints are exposed through copy-to-clipboard controls and were not successfully read. A Digital Asset Links JSON fingerprint visible elsewhere on the page is not sufficient evidence of the actual Classical app-signing fingerprint; do not compare it as though it were the certificate.

**Do not upload the AAB or roll out a release until the Classical Play app-signing fingerprint is read and compared with the existing v2.6 certificate.** If it differs, existing sideloaded v2.6 installs cannot be assumed to update in place from Play. Google's current guidance allows a new app to use a copy of its own existing signing key, or to let Google manage a generated key. Preserve the existing private key; never regenerate or replace it casually. The secure “Export and upload a key from Java keystore” path requires the Play Console's PEPK encryption key and the private keystore secret. Neither the private key nor passwords should be copied into chat or committed to GitHub.

Official guides:
- https://support.google.com/googleplay/android-developer/answer/9842756
- https://developer.android.com/studio/publish/app-signing
- https://support.google.com/googleplay/android-developer/answer/9859348

## Android developer verification / package-name registration

The Play Console Manage Account page displayed a prompt to start Android developer verification. Keep this distinct from the Play app record and Play App Signing.

Google's current Android developer verification guidance says new apps created in Play Console automatically register their package name to the developer account. Therefore, do not assume that `com.symphony.app` still needs a separate manual package-name registration merely because the Android developer verification prompt exists. Identity-verification state still needs confirmation in the account UI.

Official guidance:
- https://developer.android.com/developer-verification/guides/google-play-console
- https://support.google.com/android-developer-console/answer/16640821

## Release files

- AAB: `SYMPHONY-v2.6.1-Play-Store.aab`
- AAB SHA-256: `58c5f0941262c3029ada7fd2cc99f7b092edba0b124e3b86006372cc9d5a96b7`
- Icon: 512 × 512 PNG, RGBA with all alpha values fully opaque.
- Feature graphic: 1024 × 500 RGB PNG.
- CI test reports: 1,258 tests across 188 suites; zero failures, errors or skipped tests.
- Bundletool 1.18.3 validation, signature/metadata, dependency boundary, manifest and DEX checks passed in the recorded successful workflow.

## Distribution boundary

Keep the Play candidate on `play-store-release`. Do not merge this preparation branch into `main`, alter the public v2.6 tag, or replace the direct-download signing key. The direct APK and Play distribution are separate product paths.
