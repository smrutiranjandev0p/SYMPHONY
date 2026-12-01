# SYMPHONY — Google Play launch checklist

**Preparation branch:** `play-store-release`  
**Baseline:** v2.6 · `versionCode 46` · package `com.symphony.app`  
**Status:** Signed AAB built and CI-verified. **Not yet cleared for Play Console submission.**

The GitHub APK release and Google Play edition are separate distribution paths. The published APK release remains unchanged.

## Build configuration and CI evidence

- [x] Package ID: `com.symphony.app`
- [x] Version name/code: `2.6` / `46`
- [x] Target SDK: Android 16 / API 36 (meets the current new-app submission requirement effective 31 August 2026)
- [x] Dedicated `playStore` build type derived from release
- [x] Remove `REQUEST_INSTALL_PACKAGES` from Play manifest
- [x] Disable GitHub APK self-update path for Play distribution
- [x] Signed AAB built successfully by GitHub Actions
- [x] Play-variant unit tests: 1,256 passed (187 suites; zero failures, errors or skipped tests)
- [x] Play manifest and updater flag verification passed
- [x] AAB JAR signature verification passed; source version configuration, merged manifest and Play updater flag checks passed
- [ ] Compare the upload certificate SHA-256 with the upload key certificate enrolled in Play Console
- [ ] Validate AAB with bundletool / Play Console and finish physical-device install/upgrade testing (bundletool was not run in CI)
- [ ] Run and review Play-specific lint; the current Gradle configuration disables release lint failure, so successful bundle CI is not a clean lint result

**Build evidence**

- Latest verified workflow: [Play Store AAB build #73](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46707708207)
- Branch commit: `47840083f2ceafeb2001ea2159ccc3f64322cd2a`
- Artifact: `SYMPHONY-Play-Store-AAB` (artifact ID `15521260426`; ZIP SHA-256 `696507c6ab662f677adc508bcbede3927a80d24b0654e145c1f38295314ae5ad`)
- Artifact retention expiry: 31 December 2026
- AAB: `SYMPHONY-v2.6-Play-Store.aab` (32,976,357 bytes)
- AAB SHA-256: `7853901731db1d229b23795dbef61f40bd78e4e4502109291be2aa771402f279`
- Signer certificate SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`.

The downloaded AAB independently passed `jarsigner -verify`; the test-report artifact contained 1,256 Play-variant tests across 187 suites, with zero failures, errors or skipped tests. The signer certificate is self-signed. Its match with the upload key currently enrolled in Play Console and with the public APK signer remains unverified. CI did not run bundletool validation.

The CI signature check proves the bundle is signed; it does **not** prove that the certificate is registered as the intended upload key in Play Console. Never replace or regenerate the existing release key to make a mismatch disappear.

**Signing-key compatibility:** This AAB is signed with the project's existing `release` signing configuration (certificate SHA-256 above). Before the first Play release, compare it with the signer used by the public v2.6 APK. If users should be able to update an APK installation from Google Play without uninstalling, configure Play App Signing to use that same existing app-signing key rather than accepting a different Google-generated app-signing key. The upload key and app-signing key are distinct concepts; keep the private keystore/passwords out of the repository and back them up securely. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) and [Android app signing](https://developer.android.com/studio/publish/app-signing).


## Critical policy blocker — online YouTube extraction

The Play variant now has a meaningful local-first boundary: Flow and Search use the on-device library; navigation replaces online discovery, creator/catalogue, mood, podcast, download, playlist-import, streaming add-on, Spotify and listening-session surfaces with local-only notices; the Settings screen removes online-provider controls; and the main OkHttp transport plus the dedicated InnerTube client reject YouTube/Googlevideo/YouTubei and Spotify requests in the Play build.

**Remaining concern:** the Play AAB still compiles the InnerTubeX / NewPipe extraction implementation and its dependencies. UI routing and request interceptors are defense in depth, not proof that every background, deep-link, restored-queue, alternate HTTP-client or reflection path is unreachable. Before submission, finish an exhaustive call-path and dependency audit, add Play-variant tests proving that no YouTube media extraction/download/background playback can be invoked, and remove the extractor/dependencies from the Play variant where technically feasible. Do not treat a successful bundle build or hidden UI as policy approval.

The intended Play experience is a genuine local-library music player. YouTube links, if retained at all, must open the official YouTube app/player; SYMPHONY background playback must use local files or separately licensed sources. Do not use review-only switches or hide a still-accessible feature during review.

Official references:
- [YouTube Terms of Service](https://www.youtube.com/t/terms) — automated access/scraping and downloading/reuse restrictions.
- [YouTube API Services Developer Policies](https://developers.google.com/youtube/terms/developer-policies-guide) — restrictions on blocking ads, separating audio/video, downloads and background playback for API clients.
- [Google Play Intellectual Property policy](https://support.google.com/googleplay/android-developer/answer/9888072).

This is a release blocker, not a cosmetic checklist item. The direct APK remains a separate product channel, but it is not an exemption from YouTube's Terms of Service or copyright law.

## Developer account

- [x] Developer identity verification (developer-confirmed 1 December 2026)
- [ ] Complete phone number verification
- [ ] Complete developer account contact details
- [ ] Confirm public developer display name and profile

## Store listing assets and text

- [ ] App title and short description finalised
- [ ] Full description checked against the actual Play-specific build
- [ ] 512 × 512 px 32-bit PNG app icon, max 1 MB
- [ ] 1024 × 500 px feature graphic (JPEG or 24-bit PNG, no alpha)
- [ ] 2–8 real phone screenshots (320–3840 px; no fabricated UI)
- [ ] Public support email/contact
- [ ] Public privacy-policy URL verified worldwide, HTTPS, without login
- [ ] Privacy policy also reachable from inside the app

The Play Store icon and first feature-graphic draft are prepared as separate assets. The icon export workflow is [run #46653900766](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46653900766); real phone screenshots and final asset review remain outstanding.

## App content and policy declarations

- [ ] Complete Data safety form from a code, SDK and network data audit; do not guess
- [ ] Complete content rating questionnaire
- [ ] Set target audience and age group accurately
- [ ] Complete app access instructions and explain any gated feature to reviewers
- [ ] Declare ads accurately, including behaviour of third-party SDKs if present
- [ ] Review every sensitive permission and justify it against core functionality
- [ ] Complete foreground-service / media playback declarations where requested
- [ ] Review user-generated content, social/community features and moderation/reporting duties if applicable
- [ ] Review copyright, music-source, lyrics, recognition, import and third-party service terms
- [ ] Confirm GPLv3 and FFmpeg distribution notices/source obligations
- [ ] Provide an account deletion route if any account-creation feature is exposed

### Privacy policy status

A draft exists at `docs/play-store/privacy-policy.html`. The public GitHub Pages URL has not yet been verified as reachable, and the policy must be reconciled with the exact final Play build, its SDKs, data flows, credentials, permissions and service integrations before submission.

## Testing and rollout

- [ ] Upload the final compliant AAB to Internal testing
- [ ] Install the Play-distributed app from Google Play and test upgrades, playback, notifications, media controls, audio routes, permissions and supported devices
- [ ] Run Closed testing with at least 12 opted-in testers continuously for 14 days (confirmed new personal-account requirement)
- [ ] Collect real feedback and fix issues
- [ ] Apply for Production access and answer testing/readiness questions honestly
- [ ] Submit Production release for Google review
- [ ] Begin with a staged rollout and monitor Android vitals and feedback

Google requires qualifying new personal developer accounts to run a closed test with at least 12 testers opted in continuously for 14 days before applying for Production access. See [official testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465).

## Branch implementation status

- [x] Isolated `play-store-release` preparation branch created from `main`
- [x] Separate Play build type, same app ID and release signing config
- [x] Remove `REQUEST_INSTALL_PACKAGES` from Play variant manifest
- [x] Disable GitHub APK update polling/installation in Play variant
- [x] Exclude shared DataStore/WebView authentication material from Android cloud backup and device transfer
- [x] Harden explicit JSON backup export/restore to remove reusable third-party credentials
- [x] CI builds the selected branch, not hard-coded `main`
- [x] AAB workflow and unit tests pass
- [x] Add local-library Flow/Search surfaces, hide online-provider controls and replace online catalogue/import routes with local-only notices
- [x] Add Play-build network guards for YouTube/Googlevideo/YouTubei and Spotify on the primary OkHttp and InnerTube transports
- [ ] Complete the exhaustive alternate-client/background/deep-link audit and prove extraction/download paths are unreachable; remove Play-variant extractor code/dependencies where feasible
- [ ] Complete policy, data-safety, listing, privacy and signing-certificate checks

## Release boundary

Do not merge this branch into `main`, change the published v2.6 tag, replace signing keys, or submit the current AAB until the policy blocker and all applicable checks are resolved. A successful CI build is not Google Play approval.
