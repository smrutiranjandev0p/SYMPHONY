# SYMPHONY Play Store release audit

**Branch:** `play-store-release`  
**Base:** `main`  
**Baseline app release:** v2.6 / versionCode 46  
**Package:** `com.symphony.app`  
**Account:** Personal developer account; created after 13 November 2023  
**Status:** Preparation branch only. Not merged, not uploaded to Play Console, and not approved for production.

## Google Play testing gate

Google requires this account category to complete a closed test with at least 12 testers opted in continuously for at least 14 days before applying for production access. Internal testing is optional and recommended as an early QA step. After the closed-test period, the developer must apply for production access and answer questions about tester recruitment, engagement, feedback, the app and production readiness.

Official guidance: https://support.google.com/googleplay/android-developer/answer/14151465

## Changes made on this branch

1. Added a dedicated `playStore` Android build type derived from the existing minified `release` build. It retains the existing application ID, version name/code and release signing configuration.
2. Added `PLAY_STORE_DISTRIBUTION` BuildConfig flag. The Play variant does not start GitHub release polling, and its updater refuses external APK installation; Google Play is the update channel for this build.
3. Added `app/src/playStore/AndroidManifest.xml` overlay to remove `android.permission.REQUEST_INSTALL_PACKAGES` from the Play variant. The GitHub APK variants retain their existing installer functionality.
4. Excluded `files/datastore/symphony_prefs.preferences_pb` and the `app_webview/` profile (including WebView cookies) from Android cloud backup and device transfer. The shared Preferences DataStore contains YouTube Music cookies, Spotify credentials/tokens and Last.fm session material. The explicit in-app backup/export path was separately hardened to redact reusable credentials.
5. Updated `.github/workflows/play-store-aab.yml` to check out the workflow-selected ref (rather than hard-coded `main`), build `:app:bundlePlayStore`, and use the configured version name for the artifact.

## Required verification before merge

- [ ] Run `:app:testDebugUnitTest` and `:app:bundlePlayStore` in GitHub Actions on this branch.
- [ ] Inspect the merged manifest from the AAB and confirm `REQUEST_INSTALL_PACKAGES` is absent.
- [ ] Confirm `PLAY_STORE_DISTRIBUTION=true` in the Play variant and verify no GitHub APK download/install path is exposed in the Play build.
- [ ] Verify package ID `com.symphony.app`, versionCode/versionName, minSdk/targetSdk, native libraries and 16 KB page-size compatibility.
- [ ] Verify AAB signer certificate fingerprint against the intended upload key and the key enrolled in Play App Signing. A generic `jarsigner -verify` success alone does not establish key continuity.
- [ ] Inspect all merged permissions, exported components, foreground-service declarations and runtime permission prompts.
- [ ] Review DataStore and WebView backup exclusions in both legacy full-backup and Android 12+ data-extraction rules. Test backup/restore behaviour on supported Android versions.
- [x] Explicit in-app backup exports exclude YouTube Music cookies, Spotify session credentials/tokens, Last.fm API/session credentials, ListenBrainz tokens and Libre.fm session keys. Restore sanitizes older plaintext backups too; users reconnect integrations after restore. Unit tests cover export redaction and legacy import sanitization.
- [ ] Run release lint and resolve policy-relevant findings. Current `app/build.gradle.kts` disables release-build lint failure; do not treat a successful bundle build as a clean lint result.
- [ ] Complete Data safety, content rating, target audience, ads, app access and account-deletion declarations based on shipped code and SDK behaviour.
- [ ] Review music streaming, downloads, lyrics, recognition, third-party service terms, copyright and GPLv3 distribution obligations.
- [ ] Verify public privacy policy accuracy and support contact availability.
- [ ] Prepare Play Store icon, feature graphic, screenshots, short/full descriptions and support contact.
- [ ] Upload first AAB to Internal testing; then Closed testing with 12 real testers for 14 continuous days.
- [ ] Collect and act on tester feedback; apply for production access only after the criteria are met.

## Known review concerns

- Main manifest still contains microphone, camera, media-library and foreground-service permissions. Their necessity, runtime gating and Play Console declarations need a complete review.
- The app has optional YouTube/YouTube Music, Spotify, Last.fm, ListenBrainz/Libre.fm, Shazam recognition, Cast, Discord presence, lyrics and download/source features. Each feature and third-party SDK/service needs a terms, data handling and rights review.
- Backups remain readable JSON and can include personal settings/playlists; they no longer include the enumerated reusable authentication credentials. Android automatic backup exclusions are separate from manual export protection.
- The current privacy policy is a starting point, not proof of compliance. Reconcile every statement with the exact Play variant and every shipped dependency.
- The repository's GPL-3.0 licensing and GPLv3 FFmpeg decoder distribution notices must be reviewed for the distributed binary and source-offer obligations.
- The separate vivo Origin build must not be submitted as the standard Play package.

## Safety boundary

This branch is isolated. Do not merge it into `main`, change the published v2.6 tag, replace signing keys, or submit an AAB until the verification checklist is complete and the developer approves the release.
