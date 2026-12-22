# SYMPHONY — Google Play launch checklist

> **Current candidate — 22 December 2026:** SYMPHONY v3.0 / `versionCode 49` on `play-store-v3.0-candidate`, tracked by [PR #35](https://github.com/smrutiranjandev0p/SYMPHONY/pull/35). The direct APK release is v3.0 / `versionCode 48`. The Play candidate includes the v3.0-compatible Flow presentation, playback/dependency work, preference migration and backup privacy correction. See [the current v3.0 status and release gates](PLAY_STORE_V3.0_STATUS_2026-12-22.md). The corrected-source CI run is [#51021478281](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51021478281); do not upload any earlier AAB artifact that predates the backup credential-redaction fix.
>
> The older v2.6.1 / `versionCode 47` details below are historical audit evidence, not the current upload candidate. No Play Console upload or publication is claimed.


**Preparation branch:** `play-store-release`  
**Public APK baseline:** v2.6 · `versionCode 46` · package `com.symphony.app`  
**Play candidate:** v2.6.1 · `versionCode 47` · same package and release signing certificate  
**Status (live Console check, 3 December 2026):** The code-47 Play candidate (`v2.6.1`, `versionCode 47`) completed CI successfully in [workflow #46972456412](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46972456412). The SYMPHONY app record now exists in Play Console (App ID `4972287815695297662`). Store title, descriptions, Music & Audio category, privacy-policy URL, “no ads” declaration and “no restricted app access” declaration are saved. The final AAB is SHA-256 `58c5f0941262c3029ada7fd2cc99f7b092edba0b124e3b86006372cc9d5a96b7`; 1,258 tests passed across 188 suites. **No AAB has been uploaded and no release has been rolled out.** Store images and genuine screenshots are still not uploaded. The current Play App Signing page reports “In use” and “Quantum-ready (beta)”; its certificate fingerprint must be copied and compared with the existing v2.6 APK certificate before any AAB upload. See [live Console status](PLAY_CONSOLE_STATUS_2026-12-03.md). The source-based Data Safety evidence and unresolved decisions are documented in [DATA_SAFETY_AUDIT_DRAFT.md](DATA_SAFETY_AUDIT_DRAFT.md).

The GitHub APK release and Google Play edition are separate distribution paths. The published APK release, `main` branch and v2.6 tag remain unchanged.

## Build configuration and CI evidence

- [x] Package ID: `com.symphony.app`
- [x] Target SDK: Android 16 / API 36 (meets the current new-app submission requirement effective 31 August 2026)
- [x] Dedicated `playStore` build type derived from release
- [x] Remove `REQUEST_INSTALL_PACKAGES` from Play manifest
- [x] Disable GitHub APK self-update path for Play distribution
- [x] APK-only NewPipe implementation moved into `app/src/apk/java`; Play compiles only the shared resolver interface
- [x] APK release source-set compile check passed
- [x] Play-variant unit tests: 1,258 passed (188 suites; zero failures, errors or skipped tests)
- [x] Play runtime dependency boundary check passed (NewPipe, InnerTubeX and Ktor extractor runtime dependencies absent)
- [x] Play merged manifest and updater-flag verification passed
- [x] Code-46 baseline AAB signature and signer comparison passed
- [x] Code-46 baseline AAB DEX scan found no NewPipe, InnerTubeX, Rhino or APK-only extractor classes
- [x] Finish the code-47 / v2.6.1 (`versionCode 47`) CI run and independently verify its exact AAB
- [x] Add a pinned Google bundletool validation step (`bundletool 1.18.3`, SHA-256 verified) to the Play AAB workflow
- [ ] Run the updated workflow once so the new bundletool gate validates the final candidate; run #46805008131 predates this added step
- [ ] Validate final AAB with bundletool / Play Console and finish physical-device install/upgrade testing (bundletool was not run in CI)
- [ ] Run and review Play-specific lint; Gradle currently does not fail release builds for lint issues
- [ ] Compare the Play App Signing certificate configured in Play Console with the existing v2.6 APK signing certificate

**Verified code-46 baseline evidence (not the final upload candidate)**

- Workflow: [Play Store AAB build #46802829530](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46802829530)
- Commit: `050f9dac6ef1f5e695f6640bacb6a07849d357a9`
- Test report artifact: `15566683834` — 1,258 tests in 188 suites, zero failures/errors/skips
- AAB artifact: `15567652238` (`SYMPHONY-Play-Store-AAB`)
- File: `SYMPHONY-v2.6-Play-Store.aab` (29,685,789 bytes)
- SHA-256: `386e0eb17848a026a0ed167f42816993ea4bb0c425801841e2b20c65e060fb88`
- ZIP artifact size: 29,009,435 bytes
- Signing certificate SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`

The code-46 baseline independently passed `jarsigner -verify`; its signer fingerprint matched the successful public v2.6 APK produced by main-branch workflow #345. The final Play candidate is `2.6.1 / versionCode 47`, so Google Play can supersede an installed v2.6 / code-46 APK. **The code-47 AAB is built and independently checked:** [workflow run #46805008131](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46805008131), artifact `15568771632` (`SYMPHONY-Play-Store-AAB`), ZIP size 29,009,215 bytes, AAB size 29,685,802 bytes, SHA-256 `f25d0bcec7a34c758fdcdef2f3a406fe7b802bdf896ed060969ac294ca5c559e`. Signer SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`. Local checks confirmed package `com.symphony.app`, version `2.6.1`, valid JAR signature, clean ZIP contents and no NewPipe / InnerTubeX / Rhino / APK-only extractor strings in either DEX file. The pinned bundletool validation gate is now committed in the workflow but still needs a fresh workflow run; Play Console App Bundle Explorer review remains outstanding.

The signature match is evidence that the AAB and the existing APK use the same certificate. It does **not** prove that the corresponding key is enrolled as the app-signing key in Play Console. The Play Console app-signing configuration must be checked before the first release. Never regenerate or replace the existing release keystore to make a mismatch disappear. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) and [Android app signing](https://developer.android.com/studio/publish/app-signing).

## Extractor isolation and Play experience

The code-46 baseline build proved that the Play DEX contains none of the NewPipe extractor, InnerTubeX, Rhino or application extractor implementation classes. The NewPipe implementation is physically in the APK-only source set; the Play variant retains only a common resolver contract. Play-specific API guards reject online stream/search/download calls, online provider navigation is replaced by local-only notices, and CI checks both runtime dependencies and final DEX contents.

The final candidate passed source isolation, dependency-boundary, 1,258 Play tests, merged-manifest, signature, DEX and bundletool 1.18.3 checks in [workflow #46972456412](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46972456412). The Play build hides live Jam and routes Last.fm Friends/friend profiles to local-only notices; the separate APK retains those integrations. This is a technical packaging result, not a statement of Google Play policy approval. The intended Play product is a local-library music player; do not advertise unofficial YouTube stream extraction, audio separation, YouTube background playback or online downloads. The separate direct APK remains governed by the same applicable service terms and copyright law.

Official references:
- [YouTube Terms of Service](https://www.youtube.com/t/terms)
- [YouTube API Services Developer Policies](https://developers.google.com/youtube/terms/developer-policies-guide)
- [Google Play Intellectual Property policy](https://support.google.com/googleplay/android-developer/answer/9888072)

## Developer account

- [x] Developer identity verification (developer-confirmed 1 December 2026)
- [ ] Complete phone number verification
- [ ] Complete developer account contact details
- [ ] Confirm public developer display name and profile

## Store listing assets and text

- [ ] App title and short description finalised
- [ ] Full description checked against the exact code-47 Play build
- [ ] 512 × 512 px 32-bit PNG app icon, max 1 MB
- [x] 1024 × 500 px RGB PNG feature-graphic draft prepared and dimension-checked; owner approval still required before upload.
- [ ] 2–8 real phone screenshots (320–3840 px; no fabricated UI)
- [ ] Public support email/contact
- [ ] Public privacy-policy URL verified worldwide, HTTPS, without login
- [ ] Privacy policy also reachable from inside the app

The 512 × 512 RGBA icon artifact from [run #46653900766](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46653900766) passed size/dimension checks. The final 1024 × 500 RGB feature graphic uses the music/waveform visual rather than duplicating the launcher icon; SHA-256 `84b0722e1c69f55d92bbf5dad7026e9ec513a382df7fce14ef8510c8017ccbd5`. Owner visual approval and genuine phone screenshots remain outstanding.

## App content and policy declarations

- [ ] Complete Data safety form from a code, SDK and network data audit; do not guess
- [ ] Complete content rating questionnaire
- [ ] Set target audience and age group accurately
- [ ] Complete app access instructions and explain any gated feature to reviewers
- [ ] Declare ads accurately, including behaviour of third-party SDKs if present
- [ ] Review every sensitive permission and justify it against core functionality
- [ ] Complete foreground-service / media playback declarations where requested
- [ ] Review user-generated content, social/community features and moderation/reporting duties if applicable
- [ ] Review copyright, music-source, lyrics, recognition, scrobbling, Cast and third-party service terms
- [ ] Confirm GPLv3 and FFmpeg distribution notices/source obligations
- [ ] Provide an account deletion route if any account-creation feature is exposed

### Privacy policy status

The Play-specific policy (`Version 1.2`, effective 3 December 2026) was copied to public `main` and deployed by [GitHub Pages workflow #46972612655](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46972612655). URL: `https://smrutiranjandev0p.github.io/SYMPHONY/privacy-policy/`. The deployment workflow succeeded; an independent signed-out/mobile URL check remains pending because the page could not be fetched by the available web checker. Reconcile the policy with the exact code-47 Play build, merged permissions, SDKs, data flows, optional scrobbling/presence integrations, backup behavior and service connections before submission.

## Testing and rollout

- [ ] Upload the final compliant code-47 AAB to Internal testing
- [ ] Install the Play-distributed app from Google Play and test upgrades, playback, notifications, media controls, audio routes, permissions and supported devices
- [ ] Run Closed testing with at least 12 opted-in testers continuously for 14 days (confirmed requirement for qualifying new personal developer accounts)
- [ ] Collect tester feedback and fix issues
- [ ] Apply for Production access and answer testing/readiness questions honestly
- [ ] Submit Production release for Google review
- [ ] Begin with a staged rollout and monitor Android vitals and feedback

Google requires qualifying new personal developer accounts to run a closed test with at least 12 testers opted in continuously for 14 days before applying for Production access. See [official testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465).

## Branch implementation status

- [x] Isolated `play-store-release` preparation branch created from `main`
- [x] Separate Play build type, same application ID and existing release signing configuration
- [x] Play variant removes `REQUEST_INSTALL_PACKAGES`
- [x] Disable GitHub APK update polling/installation in Play variant
- [x] Exclude shared DataStore preferences file and WebView profile/cookies from Android backup/transfer
- [x] Redact reusable third-party credentials from explicit JSON backup/export
- [x] CI builds the selected branch, not hard-coded `main`
- [x] APK-only extractor code moved out of Play source set
- [x] Play-only fail-closed API tests, APK-source compile check, dependency scan and DEX scan
- [x] Local-library Flow/Search surfaces and local-only notices for online catalogue/import routes
- [x] Complete final code-47 build and verify its AAB checksum, metadata, signer and DEX contents
- [ ] Complete policy, data-safety, listing, privacy, permissions and Play Console signing checks

## Release boundary

Do not merge this branch into `main`, change the published v2.6 tag, replace signing keys or submit the code-46 baseline AAB. Submit only the verified code-47 candidate after all applicable policy and Play Console checks are complete. A successful CI build is not Google Play approval.
