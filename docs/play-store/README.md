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
- [x] Unit tests: 1,269 passed
- [x] Play manifest and updater flag verification passed
- [x] AAB JAR signature and metadata verification passed
- [ ] Compare the upload certificate SHA-256 with the upload key certificate enrolled in Play Console
- [ ] Validate AAB with bundletool / Play Console and finish physical-device install/upgrade testing
- [ ] Run and review Play-specific lint; the current Gradle configuration disables release lint failure, so successful bundle CI is not a clean lint result

**Build evidence**

- Latest workflow: [Play Store AAB build](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46654114299)
- Branch commit: `21e835949797b2d0690cf417ea6d518553b91a96`
- Artifact: `SYMPHONY-Play-Store-AAB` (artifact ID `15490333759`)
- Artifact retention expiry: 31 December 2026
- AAB SHA-256: `5a40486ea93e12ab86b3cbf1365812eb40bc85e33cc8d8c5b82289bb99e67d57`
- AAB signer certificate SHA-256: `E01903ADC2158F7B23A9BAEA9B6BB34DDCFC C7848FF15B276FF50C0BA58E95A8` (remove the space when comparing)

The CI signature check proves the bundle is signed; it does **not** prove that the certificate is registered as the intended upload key in Play Console. Never replace or regenerate the existing release key to make a mismatch disappear.

**Signing-key compatibility:** This AAB is signed with the project's existing `release` signing configuration (certificate SHA-256 above). Before the first Play release, compare it with the signer used by the public v2.6 APK. If users should be able to update an APK installation from Google Play without uninstalling, configure Play App Signing to use that same existing app-signing key rather than accepting a different Google-generated app-signing key. The upload key and app-signing key are distinct concepts; keep the private keystore/passwords out of the repository and back them up securely. See [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756) and [Android app signing](https://developer.android.com/studio/publish/app-signing).


## Critical policy blocker — online YouTube extraction

The current `playStore` build still contains the same InnerTubeX / NewPipe YouTube stream-extraction path as the APK build, including audio/video stream resolution and YouTube-related download/import features. The Play manifest overlay only removes sideload-install permission; it does not make these features compliant.

Before any Play Console submission, create and test a genuine Play-specific experience that does not scrape or extract YouTube media streams, does not separate YouTube audio from video, does not download YouTube content, and does not play YouTube content in the background. A compliant alternative is to open the official YouTube app / official player for YouTube links, or use a separately licensed music catalogue for SYMPHONY's own background playback. Do not hide the feature only during review or use review-only switches.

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
- [ ] Implement and test the Play-specific music-source policy boundary
- [ ] Complete policy, data-safety, listing, privacy and signing-certificate checks

## Release boundary

Do not merge this branch into `main`, change the published v2.6 tag, replace signing keys, or submit the current AAB until the policy blocker and all applicable checks are resolved. A successful CI build is not Google Play approval.
