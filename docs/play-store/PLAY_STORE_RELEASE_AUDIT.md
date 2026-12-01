# SYMPHONY Play Store release audit

**Branch:** `play-store-release`  
**Base:** `main`  
**Baseline app release:** v2.6 / versionCode 46  
**Package:** `com.symphony.app`  
**Account:** Personal developer account created after 13 November 2023  
**Status:** Signed AAB successfully built and CI-verified. **Submission blocked pending policy remediation and store setup.**

The published GitHub APK release is separate and remains unchanged.

## CI and AAB evidence

- [x] Run `:app:testDebugUnitTest` and `:app:bundlePlayStore` on this branch.
- [x] Unit test suite passed (1,269 tests).
- [x] Inspect merged Play manifest and confirm `REQUEST_INSTALL_PACKAGES` is absent.
- [x] Confirm `PLAY_STORE_DISTRIBUTION=true` in the Play variant.
- [x] Verify Play variant metadata: package `com.symphony.app`, versionCode 46, versionName 2.6, targetSdk 36, compileSdk 37.
- [x] AAB JAR signature and metadata verification passed.
- [ ] Compare AAB signer SHA-256 to the upload key certificate enrolled in Play Console.
- [ ] Validate the final AAB via bundletool and Play Console's App Bundle Explorer.
- [ ] Finish physical-device installation, upgrade and feature tests.
- [ ] Run/review Play-specific lint; current Gradle configuration disables release lint failure, so bundle success must not be treated as clean lint.
- [ ] Inspect every merged permission, exported component, foreground-service declaration and runtime permission prompt on the final Play build.
- [x] Manual native-library review previously found 16 KB-compatible load segment alignment for the inspected arm64-v8a and x86_64 binaries; repeat against the final AAB before submission.

Evidence:
- Latest workflow run: https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46654114299
- Branch commit: `21e835949797b2d0690cf417ea6d518553b91a96`
- Artifact ID: `15490333759` (`SYMPHONY-Play-Store-AAB`; expires 31 December 2026)
- AAB SHA-256: `5a40486ea93e12ab86b3cbf1365812eb40bc85e33cc8d8c5b82289bb99e67d57`
- Signer certificate SHA-256: `E01903ADC2158F7B23A9BAEA9B6BB34DDCFC C7848FF15B276FF50C0BA58E95A8` (remove the space when comparing).

**Signing-key compatibility:** This AAB is signed with the project's existing `release` signing configuration (certificate SHA-256 above). Before the first Play release, compare it with the signer used by the public v2.6 APK. If users should be able to update an APK installation from Google Play without uninstalling, configure Play App Signing to use that same existing app-signing key rather than accepting a different Google-generated app-signing key. The upload key and app-signing key are distinct concepts; keep the private keystore/passwords out of the repository and back them up securely. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) and [Android app signing](https://developer.android.com/studio/publish/app-signing).


## Implemented on this branch

1. Added a dedicated `playStore` build type derived from the existing minified `release` build.
2. Retained the existing application ID, version name/code and release signing configuration.
3. Added `PLAY_STORE_DISTRIBUTION` BuildConfig flag. The Play variant does not start GitHub release polling, and its updater refuses external APK installation.
4. Added `app/src/playStore/AndroidManifest.xml` overlay to remove `android.permission.REQUEST_INSTALL_PACKAGES`.
5. Excluded the shared DataStore preferences file and WebView profile/cookies from Android cloud backup and device transfer.
6. Hardened the manual backup/export and restore paths to redact reusable third-party credentials.
7. Updated the AAB workflow to build the workflow-selected ref and name the artifact from the configured version.

## Critical blocker: YouTube media extraction

The Play variant currently still compiles the same YouTube extraction implementation as the APK variant. The source tree contains InnerTubeX/NewPipe stream resolution for YouTube audio and video, YouTube-related downloads/import and YouTube Music account/session handling. The Play-specific manifest overlay and updater flag do not disable these features.

The Play version must not expose the current unofficial scraping/stream extraction behaviour as a way to play or download YouTube audio/video. Before submission, implement a real Play-specific boundary: remove/disable the extractor, download and audio/video-separation paths from the Play product; route YouTube links to the official YouTube app/player if retained; use independently licensed providers for SYMPHONY background audio. Do not create a review-only switch or hide a still-accessible feature during review.

References:
- YouTube Terms of Service: https://www.youtube.com/t/terms
- YouTube API Services Developer Policies: https://developers.google.com/youtube/terms/developer-policies-guide
- Google Play Intellectual Property policy: https://support.google.com/googleplay/android-developer/answer/9888072

## Required remaining verification

- [ ] Review the final Play-specific source and dependency graph; verify prohibited/unlicensed stream-extraction functionality is not reachable.
- [ ] Review YouTube, Spotify, Last.fm, ListenBrainz/Libre.fm, Shazam, Cast, lyrics, podcast, radio and playlist import terms and data handling.
- [ ] Reconcile the privacy policy with the exact Play variant and all shipped SDKs/network flows.
- [ ] Verify public privacy-policy URL is active, globally accessible, HTTPS and login-free; confirm in-app access.
- [ ] Complete Play Data safety, content rating, target audience, ads, app access, account deletion and permission declarations.
- [ ] Prepare 512 × 512 px Play listing icon, 1024 × 500 px feature graphic, and 2–8 genuine phone screenshots.
- [ ] Confirm support email and public developer contact information.
- [ ] Review GPL-3.0 and FFmpeg GPLv3 distribution/source/notice obligations.

## Google Play testing gate

This account category must complete a closed test with at least 12 testers opted in continuously for at least 14 days before applying for Production access. Internal testing is optional and recommended as an early QA step.

Official guidance: https://support.google.com/googleplay/android-developer/answer/14151465

- [ ] Upload the final compliant AAB to Internal testing.
- [ ] Start Closed testing with 12+ real testers, and keep them opted in for 14 consecutive days.
- [ ] Collect tester feedback, verify actual use, and fix reported issues.
- [ ] Apply for Production access and complete all readiness questions.
- [ ] Submit the Production release only after access is granted and the policy checklist is complete.

## Known review concerns

- Main manifest requests microphone, camera, media-library and foreground-service permissions. Confirm necessity, runtime gating, accurate disclosures and Play declarations.
- Optional third-party integrations may receive account/session metadata, search terms, track metadata, audio fingerprints or other information. Audit the final code and SDKs rather than relying on assumptions.
- Manual JSON backups can include personal settings and playlist information even though reusable credentials are excluded.
- The existing privacy policy is a draft, not proof of compliance; its public URL is not verified.
- Release lint is not currently enforced.
- GPLv3 and FFmpeg decoder notices/source distribution obligations need review.
- The separate vivo Origin build is not the standard Play package.

## Release boundary

Do not merge this branch into `main`, change the published v2.6 tag, replace signing keys, or submit the current AAB until the policy blocker and remaining checks are resolved and approved.
