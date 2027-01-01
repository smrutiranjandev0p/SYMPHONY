# SYMPHONY — Google Play launch checklist

This checklist tracks the Google Play distribution separately from the GitHub APK channel. The current published mainline/GitHub release remains SYMPHONY v3.5 (versionCode 60). A v3.6.0 (versionCode 66) candidate is being developed on an isolated draft PR #68; it has not been merged into main, uploaded to Play Console or publicly released. CI artifacts for v3.6.0 are temporary build evidence only. GitHub APK publication does not mean Google Play approval or production availability.

## Build configuration

- [x] Package ID: `com.symphony.app` (must remain unchanged after first Play upload)
- [x] Standard GitHub APK candidate built by CI: `3.5` / versionCode `60`; final Vivo cold-launch test remains pending.
- [x] Play Store candidate built by CI: `3.5` / versionCode `60` (separate `playStore` build type; same release metadata as the standard APK)
- [x] Target SDK: Android 16 / API 36; compileSdk 37.2
- [x] Build and verify the signed v3.5 / 60 AAB; upload certificate and merged manifest checks passed in CI.
- [x] Merge v3.5 into main and publish the GitHub v3.5 release with all four APK variants and SHA-256 checksums. The mainline merge records device validation of the standard APK and Play Store test APK.
- [ ] Enrol in Play App Signing; securely retain the upload keystore and credentials outside source control
- [ ] Verify signing certificate continuity and app bundle contents

## v3.6.0 candidate status

- [x] Play Store APK and signed AAB were built and verified on earlier candidate commits.
- [x] Standard, Android 7 legacy and vivo APK variants were built and signature/checksum verified on earlier candidate commits.
- [ ] Complete the final v3.6.0 CI run containing the latest server-gated checkout and account-deletion changes.
- [ ] Install the Play Store APK on a real device and run purchase, restore and account-deletion acceptance tests.
- [x] In-app Delete account confirmation UI and authenticated server deletion endpoint are implemented on draft PR #68.
- [x] External email-confirmation page and one-time token request endpoints are implemented on draft PR #68.
- [ ] Configure and deploy the billing/account service, Firestore rules/TTL, RTDN and Resend email flow.
- [ ] Complete the v3.6.0 account-deletion and privacy launch gates before any Play submission.

## Developer account

- [x] Complete Google identity verification (developer confirmed verified on 1 December 2026)
- [ ] Complete phone number verification
- [ ] Complete developer account contact details
- [ ] Confirm developer display name and public developer profile

## Store listing

- [ ] App title and short description
- [ ] Full description reviewed for accurate feature claims
- [ ] 512 × 512 PNG app icon
- [ ] 1024 × 500 feature graphic
- [ ] Phone screenshots (at least the required number and dimensions)
- [ ] Support email and public contact details
- [ ] Public privacy policy URL that describes actual app and SDK data practices

## App content and policy declarations

- [ ] Complete Data safety form from a code/SDK/network data audit; do not guess answers
- [ ] Complete content rating questionnaire
- [ ] Set target audience and age group accurately
- [ ] Complete app access instructions; provide reviewer access only if gated features require it
- [ ] Complete the Advertising ID declaration based on the final merged manifest and a complete SDK/data-use audit. The v3.5 Play Store candidate removes `com.google.android.gms.permission.AD_ID`; do not infer every ads/data-safety answer from permission removal alone.
- [x] Remove `REQUEST_INSTALL_PACKAGES` from the Play Store variant. The GitHub APK distribution retains its own updater; the Play Store build opens its official listing for updates.
- [ ] Review all remaining sensitive permissions and justify core functionality
- [ ] Complete foreground service declarations and provide reviewer material:
  - `mediaPlayback`: user-started music playback that continues with the screen off; explain notification/media controls and why interruption harms the user experience.
  - The Play Store variant must contain `mediaPlayback` only. The microphone-based Music Recognition path uses `RECORD_AUDIO` and does not require a MediaProjection foreground service.
  - `mediaProjection` remains part of the standard GitHub APK only; it is intentionally removed from the Play Store merged manifest. Do not declare it for the Play Store variant.
- [ ] Review user-generated content/community features and moderation/reporting requirements if applicable
- [ ] Review intellectual-property, music-source, streaming and third-party service terms; only list features and content we are authorised to distribute
- [ ] Provide account deletion path if users can create accounts, and meet applicable deletion policy
- [ ] Test privacy, permissions, crash-free launch, playback, background playback, notifications, media controls, audio routes and device compatibility

## Testing and rollout

- [x] Submit the signed v3.5 / 60 AAB to Play Console Closed Testing; Google review and tester availability remain pending.
- [ ] Complete the required closed test with at least 12 opted-in testers continuously for 14 days before applying for production access ([Google Play testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en-IN)).
- [ ] Collect tester feedback and fix issues
- [ ] Apply for production access and answer testing/readiness questions
- [ ] Submit production release for review
- [ ] Start with a staged rollout and monitor Android vitals and feedback

## Current known review risks to investigate

- The standard manifest requests `RECORD_AUDIO`, `CAMERA`, `READ_MEDIA_AUDIO`, legacy storage permissions and foreground-service permissions. Review each remaining permission against the Play Store merged manifest, actual runtime requests and feature usage.
- The Play Store variant removes `REQUEST_INSTALL_PACKAGES`; the separate GitHub APK build continues to support its in-app GitHub updater. Confirm this with the merged Play Store manifest on every candidate build.
- The Play Store variant removes the Advertising ID permission. Complete the Console declaration using final SDK behaviour and data practices, not just the manifest.
- The app integrates external music services/sources and playlist imports. Review their terms, content rights, branding and distribution policies before submission.
- Do not publish the vivo Origin Island package under the normal Play package. It is a separate special-purpose build and is not the Play Store package.

## Current build evidence

- **Mainline release commit:** [v3.5 coordinated release commit](https://github.com/smrutiranjandev0p/SYMPHONY/commit/2c71ecea1406258d4a229194c429e1086efd36b5). Its commit record states that regression tests, APK variants, signing/checksums, Play Store APK and signed AAB CI passed, and that the standard APK and Play Store test APK were validated on-device.
- **GitHub APK release:** [SYMPHONY v3.5](https://github.com/smrutiranjandev0p/SYMPHONY/releases/tag/3.5) is public and includes the four APK variants plus `SHA256SUMS.txt`.
- **Google Play:** The signed v3.5 / 60 AAB has been submitted separately to Closed Testing. Google review and tester availability remain outside GitHub Actions and are not represented as approved.
- **Do not treat an Actions artifact or GitHub release as a Play Console publication.** Complete the account, listing, Data safety, content rating, app access and policy checks above before seeking production access.

## Important

Google Play review and production access are controlled by Google. CI success does not mean policy approval. Do not submit until every applicable declaration has been checked against the actual shipped code, SDKs, privacy policy and service contracts.
