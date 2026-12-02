# SYMPHONY — Google Play launch checklist

**Preparation branch:** `play-store-release`  
**Public APK baseline:** v2.6 · `versionCode 46` · package `com.symphony.app`  
**Play candidate:** v2.6.1 · `versionCode 47` · same package and release signing certificate  
**Status:** The code-46 Play build passed its complete CI isolation and bundle checks. The code-47 upgrade candidate is being rebuilt; **do not upload the code-46 AAB**, because it does not supersede the already-published APK's version code.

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
- [ ] Finish the code-47 / v2.6.1 (`versionCode 47`) CI run and independently verify its exact AAB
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

The downloaded code-46 AAB independently passed `jarsigner -verify`; its signer fingerprint matched the successful public v2.6 APK produced by main-branch workflow #345. The final Play candidate is now `2.6.1 / versionCode 47` so Google Play can supersede an installed v2.6 / code-46 APK. The code-47 build is tracked by [workflow run #46805008131](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46805008131). Its AAB must be downloaded and checked before distribution.

The signature match is evidence that the AAB and the existing APK use the same certificate. It does **not** prove that the corresponding key is enrolled as the app-signing key in Play Console. The Play Console app-signing configuration must be checked before the first release. Never regenerate or replace the existing release keystore to make a mismatch disappear. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) and [Android app signing](https://developer.android.com/studio/publish/app-signing).

## Extractor isolation and Play experience

The code-46 baseline build proved that the Play DEX contains none of the NewPipe extractor, InnerTubeX, Rhino or application extractor implementation classes. The NewPipe implementation is physically in the APK-only source set; the Play variant retains only a common resolver contract. Play-specific API guards reject online stream/search/download calls, online provider navigation is replaced by local-only notices, and CI checks both runtime dependencies and final DEX contents.

The same source isolation and checks are present in the code-47 candidate. Its fresh build must pass before the Play bundle is treated as the release candidate. This is a technical packaging check, not a statement of Google Play policy approval. The intended Play product is a local-library music player; do not advertise unofficial YouTube stream extraction, audio separation, YouTube background playback or online downloads. The separate direct APK remains governed by the same applicable service terms and copyright law.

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
- [ ] 1024 × 500 px feature graphic (JPEG or 24-bit PNG, no alpha)
- [ ] 2–8 real phone screenshots (320–3840 px; no fabricated UI)
- [ ] Public support email/contact
- [ ] Public privacy-policy URL verified worldwide, HTTPS, without login
- [ ] Privacy policy also reachable from inside the app

The Play Store icon and feature-graphic drafts are prepared as separate assets. The icon export workflow is [run #46653900766](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46653900766); genuine phone screenshots and final asset review remain outstanding.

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

A draft exists at `docs/play-store/privacy-policy.html`. The public GitHub Pages URL is not verified as reachable. The policy must be reconciled with the exact code-47 Play build, its merged permissions, SDKs, data flows, optional scrobbling/presence integrations, backup behavior and service connections before submission.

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
- [ ] Complete final code-47 build and verify its AAB checksum, metadata, signer and DEX contents
- [ ] Complete policy, data-safety, listing, privacy, permissions and Play Console signing checks

## Release boundary

Do not merge this branch into `main`, change the published v2.6 tag, replace signing keys or submit the code-46 baseline AAB. Submit only the verified code-47 candidate after all applicable policy and Play Console checks are complete. A successful CI build is not Google Play approval.
