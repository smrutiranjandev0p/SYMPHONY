# SYMPHONY — Google Play launch checklist

This checklist tracks Google Play publication. The current coordinated release candidate is SYMPHONY v3.5 with versionCode 60 for both the standard APK and the Play Store variant. The existing Play Store candidates v3.1.2 / 57 and v3.1.3 / 58 are superseded. The v3.5 candidate includes the Compose Navigation startup fix and current stable dependency/toolchain updates. GitHub Actions artifacts are not Play Console releases or submissions. The v3.5 signed AAB has now been uploaded to Closed Testing and is in Google review; approval and tester availability are not yet confirmed. This is not a declaration that the app is already policy-compliant or approved.

## Build configuration

- [x] Package ID: `com.symphony.app` (must remain unchanged after first Play upload)
- [x] Standard GitHub APK candidate built by CI: `3.5` / versionCode `60`; final Vivo cold-launch test remains pending.
- [x] Play Store candidate built by CI: `3.5` / versionCode `60` (separate `playStore` build type; same release metadata as the standard APK)
- [x] Target SDK: Android 16 / API 36; compileSdk 37.2
- [x] Build and verify the signed v3.5 / 60 AAB; upload certificate and merged manifest checks passed in CI.
- [ ] Merge the validated v3.5 release candidate only after the exact APK candidates pass cold-launch/device checks; the Play Store AAB is uploaded to Closed Testing and currently in review.
- [ ] Enrol in Play App Signing; securely retain the upload keystore and credentials outside source control
- [ ] Verify signing certificate continuity and app bundle contents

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

- [ ] Upload AAB to Internal testing and install from Play
- [ ] Run closed test with at least 12 opted-in testers continuously for 14 days (new personal developer account requirement)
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

- PR #48: [policy-compliant distribution build](https://github.com/smrutiranjandev0p/SYMPHONY/pull/48).
- PR CI: [#51823195653 — success](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51823195653). The run passed playback/download/scrobbler regression tests, all standard APK builds, signer verification, Play Store AAB build and merged-manifest checks.
- The v3.5 AAB should be built from the validated v3.5 source with the existing upload certificate; confirm the artifact and manifest before uploading to Internal Testing.
- Existing v3.1.2 / 57 is already in Internal Testing; v3.5 / 60 is the next candidate. Upload it only after the exact Play Store variant passes CI and Vivo cold-launch testing.

## Important

Google Play review and production access are controlled by Google. CI success does not mean policy approval. Do not submit until every applicable declaration has been checked against the actual shipped code, SDKs, privacy policy and service contracts.
