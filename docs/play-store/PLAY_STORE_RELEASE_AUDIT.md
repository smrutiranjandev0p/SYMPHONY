# SYMPHONY Play Store release audit

> **Historical audit note:** The code-47 / v2.6.1 evidence below is retained for signing, policy and Play Console history. The active candidate is now **SYMPHONY v3.0 / versionCode 49** on `play-store-v3.0-candidate`, tracked by [PR #35](https://github.com/smrutiranjandev0p/SYMPHONY/pull/35). The current readiness ledger is [PLAY_STORE_V3.0_STATUS_2026-12-22.md](PLAY_STORE_V3.0_STATUS_2026-12-22.md). Do not upload earlier AAB artifacts that predate the backup credential-redaction fix. Latest CI for corrected app source: [#51022961787](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51022961787).


**Branch:** `play-store-release`  
**Base:** `main`  
**Public APK baseline:** v2.6 / versionCode 46  
**Play candidate:** v2.6.1 / versionCode 47  
**Package:** `com.symphony.app`  
**Account:** Personal developer account created after 13 November 2023  
**Status:** The final code-47 Play candidate (`v2.6.1`, `versionCode 47`) completed CI successfully in [workflow #46972456412](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46972456412), source commit `e39928425cdeee66a3556ca0a74af660de97ab10`. APK-source compilation, 1,258 tests/188 suites, dependency boundary, signed AAB, pinned bundletool 1.18.3, manifest/updater, signer and DEX checks passed. Privacy policy v1.2 deployment succeeded in workflow #46972612655. **Not submitted to Google Play.**

The published GitHub APK release and `main` remain unchanged.

**Live Play Console state (3 December 2026):** App record created (Play Console App ID `4972287815695297662`). Store title, short/full descriptions, Music & Audio category and privacy-policy URL are saved. Ads declaration is saved as “No ads”; App access declaration is saved as “No restricted app access”. Data Safety is not started; Content Rating is in progress; target audience remains incomplete. No AAB has been uploaded or rolled out. See [live Console status](PLAY_CONSOLE_STATUS_2026-12-03.md).

The current Manage Play app signing page reports enrollment “In use” with “Quantum-ready (beta)” selected. Fingerprint values are behind copy controls and have **not** been compared with the existing public v2.6 APK certificate. Do not upload or roll out the AAB until this check is completed. The Play-specific listing icon/feature graphic are dimension-checked but still not uploaded; genuine phone screenshots and a monitored support email are outstanding.


**2026 target API gate:** Google's requirement for new mobile apps and updates is API 36 or higher from 31 August 2026. The code-47 candidate targets API 36, so its targetSdkVersion meets the published minimum; this is not Play approval and does not replace the remaining policy, listing or review checks. Source: https://support.google.com/googleplay/android-developer/answer/11926878.

## CI and AAB evidence

- [x] Dedicated `playStore` build type and Play distribution flag.
- [x] APK-only source-set compile check passed in the code-47 candidate.
- [x] Code-47 Play-variant unit tests passed: 1,258 tests across 188 suites; zero failures, errors or skipped tests (verified from downloaded CI XML reports).
- [x] Code-47 runtime dependency boundary check passed: NewPipe Extractor, InnerTubeX and their Ktor runtime engines absent from Play runtime classpath.
- [x] Code-47 merged Play manifest omits `REQUEST_INSTALL_PACKAGES`.
- [x] Confirm `PLAY_STORE_DISTRIBUTION=true` in the Play variant.
- [x] Code-46 AAB signature check passed.
- [x] Code-46 AAB signer fingerprint matched the existing public v2.6 APK certificate.
- [x] Code-46 AAB DEX scan found no NewPipe, InnerTubeX, Rhino or APK-only application extractor classes.
- [x] Finish code-47 candidate workflow and repeat the checks against the exact final AAB.
- [x] Run the updated CI workflow's pinned Google bundletool 1.18.3 validation gate — passed in screenshot workflow [#47115176981](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/47115176981) after the `pass:` password syntax fix.
- [ ] Review the exact AAB in Play Console's App Bundle Explorer.
- [ ] Finish physical-device installation, upgrade and feature tests.
- [ ] Run/review Play-specific lint; the Gradle configuration currently does not fail release builds for lint findings.
- [ ] Inspect all merged permissions, exported components, foreground-service declarations and runtime permission prompts on the final Play build.
- [ ] Compare the signing certificate with the Play App Signing app-signing certificate configured in Play Console.
- [x] The selected release certificate was independently verified against the existing public v2.6 APK; this is not proof of Play Console key enrollment.

### Verified code-46 baseline

- Workflow: https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46802829530
- Commit: `050f9dac6ef1f5e695f6640bacb6a07849d357a9`
- Test report artifact: `15566683834` — 1,258 passed / 188 suites / zero failures, errors or skipped tests
- AAB artifact: `15567652238` (`SYMPHONY-Play-Store-AAB`)
- File: `SYMPHONY-v2.6-Play-Store.aab` (29,685,789 bytes)
- SHA-256: `386e0eb17848a026a0ed167f42816993ea4bb0c425801841e2b20c65e060fb88`
- Signer certificate SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`
- This baseline artifact is **not the final candidate**: it has versionCode 46, same as the installed/public v2.6 APK.

### Code-47 upgrade candidate — built and independently verified

- Version config: `2.6.1 / versionCode 47`; package `com.symphony.app`; target SDK `36`.
- Source commit: `e7178bae41a22438138293128b73f4252f29df0e`.
- Workflow: https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46805008131 — completed successfully; all 15 workflow steps passed.
- Artifact: `15568771632` (`SYMPHONY-Play-Store-AAB`); ZIP size `29,009,215` bytes; contained AAB size `29,685,802` bytes.
- AAB SHA-256: `f25d0bcec7a34c758fdcdef2f3a406fe7b802bdf896ed060969ac294ca5c559e`.
- Independent local checks: ZIP integrity passed; `jarsigner -verify` succeeded; signer SHA-256 `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8` matches the verified code-46 APK certificate; manifest strings show package `com.symphony.app` and version `2.6.1`; both DEX files were scanned with no NewPipe Extractor, InnerTubeX, Rhino or APK-only extractor implementation strings found.
- CI passed source compilation, 1,258 Play-variant unit tests, runtime dependency boundary, merged-manifest removal of `REQUEST_INSTALL_PACKAGES`, updater BuildConfig flag, AAB signature/metadata verification and DEX scan.
- Workflow hardening after run #46805008131: added a pinned Google bundletool 1.18.3 validation step with SHA-256 `a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29`. A new run must execute this added gate before upload.
- Fresh pinned bundletool validation is now complete in run #47115176981. Genuine emulator screenshots are still pending: that run passed AAB build + bundletool, then failed at emulator boot because `adb` was not on PATH. CI setup was hardened in commit `c0535c5aadfde52d9dafc5bc99505e1962162d4a`; follow-up run [#47125029243](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/47125029243) passed Android SDK installation and is rebuilding the Play variant. Still outstanding: emulator boot/capture, Play Console App Bundle Explorer review, physical-device install/upgrade tests, Play App Signing configuration comparison and all policy/listing declarations.

The code-46 AAB independently passed `jarsigner -verify`; its certificate matched the v2.6 APK produced by successful main-branch APK workflow #345. The code-47 workflow additionally compares its AAB certificate with that verified certificate. The app-signing key enrolled in Play Console still must be checked. The upload key and app-signing key are separate concepts; preserve the existing private keystore securely and never regenerate it to clear a mismatch. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) and [Android app signing](https://developer.android.com/studio/publish/app-signing).

## Implemented on this branch

1. Added a dedicated `playStore` build type derived from the existing minified release build.
2. Kept the existing application ID and release signing configuration; prepared code 47 as v2.6.1 to supersede public APK v2.6 / code 46.
3. Added `PLAY_STORE_DISTRIBUTION` BuildConfig flag. The Play variant does not start GitHub release polling and refuses external APK installation.
4. Added `app/src/playStore/AndroidManifest.xml` overlay to remove `android.permission.REQUEST_INSTALL_PACKAGES`.
5. Excluded shared DataStore preferences and WebView profile/cookies from Android cloud backup and device transfer.
6. Hardened manual backup/export and restore paths to redact reusable third-party credentials.
7. Updated AAB workflow to build the selected ref, verify APK source compilation, run Play-variant tests, check runtime dependencies, sign/verify the AAB and scan final DEX files.
8. Added local-library Flow/Search UI, replaced online catalogue/import routes with local-only notices, and removed online-provider controls from Play settings.
9. Added Play-build request guards for YouTube/Googlevideo/YouTubei and Spotify on the main OkHttp transport and InnerTube-specific client.
10. Moved the NewPipe extractor implementation into `app/src/apk/java`; the Play variant compiles only the shared resolver interface. InnerTubeX and NewPipe runtime dependency classes are excluded and checked in the Play DEX.

## Play social-feature boundary

- The account-menu Jam item is now hidden when `PLAY_STORE_DISTRIBUTION=true`, and the Jam sheet has a second Play-build guard.
- The `Screen.Jam` deep-link/navigation destination returns a local-only notice in the Play build.
- `Screen.Friends` and `Screen.FriendProfile` return a local-only notice in the Play build, preventing Last.fm friend/profile screens from fetching remote profiles in this variant.
- The normal direct-download APK retains Jam and friend/profile functionality.
- Source commits: Jam menu/sheet guard `54b732e0c9423e56f4fbfe946ed26639b71fb4fc`; friend/profile route guard `e39928425cdeee66a3556ca0a74af660de97ab10`.
- Final source build and tests are tracked in [workflow #46972456412](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46972456412); do not treat it as passed until the run concludes successfully.

## Extractor and social-feature isolation evidence

The code-46 baseline passed all of the following:
- APK release Kotlin compile (proves the APK-only implementation is still buildable).
- Play-variant tests proving online stream/search/download APIs fail closed and extractor/startup implementation classes are absent.
- Dependency graph gate excluding NewPipe Extractor, InnerTubeX and Ktor runtime engines from the Play classpath.
- Post-build DEX scan excluding NewPipe Extractor, InnerTubeX, Rhino and application extractor implementations.

This supersedes the earlier DEX-based blocker that found NewPipe/InnerTubeX classes in an older Play AAB. The code-47 candidate passed the same CI gates plus an independent DEX-string scan. These checks do not amount to Google Play approval; every user-facing and alternate entry point still requires policy review.

References:
- YouTube Terms of Service: https://www.youtube.com/t/terms
- YouTube API Services Developer Policies: https://developers.google.com/youtube/terms/developer-policies-guide
- Google Play Intellectual Property policy: https://support.google.com/googleplay/android-developer/answer/9888072

## Required remaining verification

- [ ] Re-review the final Play source and dependency graph; verify no prohibited/unlicensed stream extraction or playback path is reachable.
- [ ] Review ListenBrainz, Libre.fm, Last.fm, Discord presence, Cast, lyrics/artwork, recognition and other enabled service data flows and terms.
- [ ] Reconcile the deployed privacy policy with the final Play build, merged permissions, SDKs and all outbound network calls.
- [ ] Open the deployed privacy-policy URL in a signed-out browser and on mobile; confirm HTTPS, global accessibility, no login and in-app access. GitHub Pages workflow #46816104889 completed successfully, but direct browser verification was inconclusive.
- [ ] Complete Data safety, content rating, target audience, ads, app access, account deletion and permission declarations.
- [x] Export and validate the 512 × 512 px Play icon and prepare/dimension-check the 1024 × 500 px RGB feature graphic (owner approval still required). [ ] Capture and approve 2–8 genuine phone screenshots.
- [ ] Confirm support email and public developer contact information.
- [ ] Review GPL-3.0 and FFmpeg GPLv3 notice/source/installation-information obligations.
- [ ] Run bundletool validation and physical-device upgrade/media/notification/permissions tests.

## Google Play testing gate

For qualifying new personal developer accounts, a closed test with at least 12 testers opted in continuously for at least 14 days is required before applying for Production access. Internal testing is optional and recommended as early QA.

Official guidance: https://support.google.com/googleplay/android-developer/answer/14151465

- [ ] Upload final compliant code-47 AAB to Internal testing.
- [ ] Start Closed testing with 12+ real testers and retain opt-in for 14 consecutive days.
- [ ] Collect feedback, verify actual use and resolve reported issues.
- [ ] Apply for Production access and complete readiness questions honestly.
- [ ] Submit Production only after access is granted and policy checks are complete.

## Known review concerns

- The merged manifest still requests microphone, camera, media-library and foreground-service permissions; confirm which are genuinely exposed in Play, remove unused permissions where feasible, and document any retained permission's core purpose.
- Optional scrobbling, presence and receiver integrations may share listening metadata with their selected services; data safety disclosures must reflect final behavior.
- Manual JSON backups can include personal settings and playlist information even though reusable credentials are excluded.
- The Play-specific privacy policy v1.2 is deployed from `main` (GitHub Pages workflow #46972612655); a signed-out/mobile browser reachability check and final code/data-flow reconciliation remain.
- Release lint is not currently enforced.
- GPLv3 and FFmpeg decoder notices/source distribution obligations need review.
- The separate vivo Origin build is not the standard Play package.

## Release boundary

Do not merge this branch into `main`, change the published v2.6 tag, replace the release signing key or upload the code-46 baseline AAB. Submit only the verified code-47 candidate after all applicable policy, listing, privacy, permission, device and Play Console checks are complete. CI success is not Google Play approval.
