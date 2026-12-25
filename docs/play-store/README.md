# SYMPHONY — Google Play launch checklist

This checklist tracks preparation for the first Google Play publication. The latest published GitHub APK release and current standard build are v3.1.1 (versionCode 56). A separate Play Store distribution candidate v3.1.2 (versionCode 57) is implemented on PR #48; its signed AAB and merged-manifest audit passed PR CI, but the PR has not yet been merged and no Play Console submission has been made. GitHub Actions artifacts are not the same as Play Console releases. This is not a declaration that the app is already policy-compliant or approved.

## Build configuration

- [x] Package ID: `com.symphony.app` (must remain unchanged after first Play upload)
- [x] Standard GitHub APK version: `3.1.1` / versionCode `56`
- [x] Play Store candidate version: `3.1.2` / versionCode `57` (separate `playStore` build type)
- [x] Target SDK: Android 16 / API 36; compileSdk 37
- [x] Signed Play Store AAB built and inspected in PR CI: [run #51823195653](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51823195653). Artifact name: `SYMPHONY-v3.1.2-Play-Store-AAB`.
- [ ] Merge PR #48, rebuild the same Play Store AAB from `main`, and confirm the final artifact/signing certificate before uploading; CI artifact upload is not a Play Console submission.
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
- [ ] Complete the Advertising ID declaration based on the final merged manifest and a complete SDK/data-use audit. The v3.1.2 Play Store variant removes `com.google.android.gms.permission.AD_ID`; do not infer every ads/data-safety answer from permission removal alone.
- [x] Remove `REQUEST_INSTALL_PACKAGES` from the Play Store variant. The GitHub APK distribution retains its own updater; the Play Store build opens its official listing for updates.
- [ ] Review all remaining sensitive permissions and justify core functionality
- [ ] Complete foreground service declarations and provide reviewer material:
  - `mediaPlayback`: user-started music playback that continues with the screen off; explain notification/media controls and why interruption harms the user experience.
  - `mediaProjection`: user-initiated, system-consented, short audio capture used by Music Recognition; provide a truthful demonstration of the consent flow and capture session.
  - Both types remain in the Play Store manifest and must not be marked unused.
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
- The AAB artifact is `SYMPHONY-v3.1.2-Play-Store-AAB`. Rebuild it on `main` after merging before the final Play Console upload.
- The user's existing Internal Testing release remains v3.1.1 / versionCode 56 until a v3.1.2 / 57 release is created in Play Console.

## Important

Google Play review and production access are controlled by Google. CI success does not mean policy approval. Do not submit until every applicable declaration has been checked against the actual shipped code, SDKs, privacy policy and service contracts.
