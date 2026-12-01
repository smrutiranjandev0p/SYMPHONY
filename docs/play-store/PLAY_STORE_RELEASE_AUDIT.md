# SYMPHONY Play Store release audit

**Branch:** `play-store-release`  
**Base:** `main`  
**Baseline app release:** v2.6 / versionCode 46  
**Package:** `com.symphony.app`  
**Account:** Personal developer account created after 13 November 2023  
**Status:** Signed AAB successfully built and CI-verified. **Submission blocked pending policy remediation and store setup.**

The published GitHub APK release is separate and remains unchanged.

## CI and AAB evidence

- [x] Run `:app:testPlayStoreUnitTest` and `:app:bundlePlayStore` on this branch.
- [x] Play-variant unit test suite passed (1,256 tests across 187 suites; zero failures, errors or skipped tests).
- [x] Inspect merged Play manifest and confirm `REQUEST_INSTALL_PACKAGES` is absent.
- [x] Confirm `PLAY_STORE_DISTRIBUTION=true` in the Play variant.
- [x] Verify Play variant metadata: package `com.symphony.app`, versionCode 46, versionName 2.6, targetSdk 36, compileSdk 37.
- [x] AAB JAR signature verification passed; source version configuration, merged Play manifest and Play updater flag checks passed.
- [ ] Compare AAB signer SHA-256 to the upload key certificate enrolled in Play Console.
- [ ] Validate the AAB via bundletool and Play Console's App Bundle Explorer; CI did not run bundletool.
- [ ] Finish physical-device installation, upgrade and feature tests.
- [ ] Run/review Play-specific lint; current Gradle configuration disables release lint failure, so bundle success must not be treated as clean lint.
- [ ] Inspect every merged permission, exported component, foreground-service declaration and runtime permission prompt on the final Play build.
- [x] Manual native-library review previously found 16 KB-compatible load segment alignment for the inspected arm64-v8a and x86_64 binaries; repeat against the final AAB before submission.

Evidence:
- Latest verified workflow run: https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46707708207 (run #73)
- Source branch: `play-store-release`
- Source commit: `47840083f2ceafeb2001ea2159ccc3f64322cd2a`
- Artifact ID: `15521260426` (`SYMPHONY-Play-Store-AAB`; expires 31 December 2026)
- Artifact ZIP SHA-256: `696507c6ab662f677adc508bcbede3927a80d24b0654e145c1f38295314ae5ad`
- AAB file: `SYMPHONY-v2.6-Play-Store.aab` (32,976,357 bytes)
- AAB SHA-256: `7853901731db1d229b23795dbef61f40bd78e4e4502109291be2aa771402f279`
- Signer certificate SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`
- Unit test report artifact: `15519442780`; 1,256 tests across 187 suites, zero failures, errors or skipped tests.
- Local verification: `jarsigner -verify` reported `jar verified`. The certificate is self-signed; Play Console upload-key enrollment and parity with the public APK signer remain unverified.
- Workflow checks source config for package `com.symphony.app`, versionCode 46, versionName 2.6 and targetSdk 36; confirms the Play merged manifest omits `REQUEST_INSTALL_PACKAGES` and `PLAY_STORE_DISTRIBUTION=true`.

**Signing-key compatibility:** This AAB is signed with the project's existing `release` signing configuration (certificate SHA-256 above). Before the first Play release, compare it with the signer used by the public v2.6 APK. If users should be able to update an APK installation from Google Play without uninstalling, configure Play App Signing to use that same existing app-signing key rather than accepting a different Google-generated app-signing key. The upload key and app-signing key are distinct concepts; keep the private keystore/passwords out of the repository and back them up securely. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) and [Android app signing](https://developer.android.com/studio/publish/app-signing).


## Implemented on this branch

1. Added a dedicated `playStore` build type derived from the existing minified `release` build.
2. Retained the existing application ID, version name/code and release signing configuration.
3. Added `PLAY_STORE_DISTRIBUTION` BuildConfig flag. The Play variant does not start GitHub release polling, and its updater refuses external APK installation.
4. Added `app/src/playStore/AndroidManifest.xml` overlay to remove `android.permission.REQUEST_INSTALL_PACKAGES`.
5. Excluded the shared DataStore preferences file and WebView profile/cookies from Android cloud backup and device transfer.
6. Hardened the manual backup/export and restore paths to redact reusable third-party credentials.
7. Updated the AAB workflow to build the workflow-selected ref and name the artifact from the configured version.
8. Added local-library Flow/Search UI, gated the online-provider/import/catalogue routes and removed online-provider controls from Play settings.
9. Added Play-build network guards for YouTube/Googlevideo/YouTubei and Spotify on the main OkHttp transport and InnerTube-specific client.

## Critical blocker: YouTube media extraction

The Play variant now uses local-library Flow/Search screens, replaces the online catalogue/import/download/social routes with local-only notices, hides online-provider settings, and installs request guards on the primary OkHttp transport and InnerTube-specific client. These are meaningful safeguards, but the Play variant still compiles the InnerTubeX/NewPipe extraction implementation and related dependencies.

The remaining release blocker is to prove that no extraction, audio/video separation, download or background-play path can be invoked through alternate HTTP clients, background startup/sync, deep links, restored queues, reflection or other non-UI entry points. Add tests against the Play variant and remove extractor code/dependencies from that variant where feasible. Until that audit is complete, do not claim that the policy boundary is fully enforced or submit the AAB.

**Binary evidence from the latest AAB (artifact `15521260426`):** a post-build scan of `base/dex/classes.dex`, `classes2.dex` and `classes3.dex` found NewPipe package identifiers and InnerTubeX / `YouTubeStreamExtractor` identifiers in the executable DEX payload. This confirms extractor-related code/strings are retained in the Play bundle; it is not merely a dependency declaration. The call-path audit and variant-specific removal/isolation are therefore still release blockers.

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
