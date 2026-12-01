# SYMPHONY — Google Play launch checklist

This checklist tracks preparation for the first Google Play publication. The current app version is v2.6 (versionCode 46), but the GitHub APK release is separate from Google Play delivery. This is not a declaration that the app is already policy-compliant or approved.

## Build configuration

- [x] Package ID: `com.symphony.app` (must remain unchanged after first Play upload)
- [x] Version name: `2.6` (current GitHub APK release)
- [x] Version code: `46`
- [x] Target SDK: Android 16 / API 36
- [ ] Build and inspect the dedicated `playStore` signed Android App Bundle (`:app:bundlePlayStore`) — separate from the published GitHub APK release; no Play Store AAB has been built yet
- [ ] Enrol in Play App Signing; securely retain the upload keystore and credentials outside source control
- [ ] Verify signing certificate continuity against the intended Play upload key and inspect the merged Play Store manifest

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

- [ ] **Blocker:** secure explicit backup/export: it currently includes reusable third-party credentials in readable JSON. Add passphrase-based authenticated encryption or exclude credentials and require re-authentication after restore.
- [ ] Complete Data safety form from a code/SDK/network data audit; do not guess answers
- [ ] Complete content rating questionnaire
- [ ] Set target audience and age group accurately
- [ ] Complete app access instructions; provide reviewer access only if gated features require it
- [ ] Declare ads accurately (including third-party SDK behaviour, if any)
- [ ] Review all sensitive permissions and justify core functionality
- [ ] Complete foreground service declarations and media playback use details where requested
- [ ] Review user-generated content/community features and moderation/reporting requirements if applicable
- [ ] Review intellectual-property, music-source, streaming and third-party service terms; only list features and content we are authorised to distribute
- [ ] Provide account deletion path if users can create accounts, and meet applicable deletion policy
- [ ] Test privacy, permissions, crash-free launch, playback, background playback, notifications, media controls, audio routes and device compatibility

## Testing and rollout

- [ ] Upload AAB to Internal testing and install from Play
- [ ] Run closed test with at least 12 opted-in testers continuously for 14 days (new personal developer account requirement; account creation date confirmed by developer)
- [ ] Collect tester feedback and fix issues
- [ ] Apply for production access and answer testing/readiness questions
- [ ] Submit production release for review
- [ ] Start with a staged rollout and monitor Android vitals and feedback

## Current known review risks to investigate

- Main manifest requests `RECORD_AUDIO`, `CAMERA`, `READ_MEDIA_AUDIO`, legacy storage permissions, and foreground service permissions. Confirm each is necessary, runtime-requested appropriately, and accurately explained.
- The dedicated `playStore` build type removes `REQUEST_INSTALL_PACKAGES` through a manifest overlay and disables GitHub APK update checking/installation in `AppUpdateManager`. Verify the merged manifest and runtime behaviour from a built AAB.
- The app integrates external music services/sources and playlist imports. Review their terms, content rights, branding and distribution policies before submission.
- Do not publish the vivo Origin Island package under the normal Play package. It is a separate special-purpose build and is not the Play Store package.

## Branch implementation status (`play-store-release`)

- [x] Create isolated `play-store-release` branch from `main`; do not merge into `main` during preparation.
- [x] Add `playStore` release build type, retaining the same application ID, version code/name and release signing configuration.
- [x] Remove `REQUEST_INSTALL_PACKAGES` from the Play variant manifest and disable the GitHub APK updater in that variant.
- [x] Exclude `files/datastore/symphony_prefs.preferences_pb` from Android cloud backup and device transfer because the shared DataStore contains third-party authentication material. Explicit in-app export/restore is a separate feature and still needs its own contents/security audit.
- [x] Make the AAB workflow build the selected branch instead of hard-coding `main`; name artifacts from the configured version.
- [ ] Run CI on this branch and inspect the merged manifest, AAB metadata and upload certificate.
- [ ] Review release lint policy: current module configuration disables release-build lint failure; establish a Play-specific lint gate before submission.

## Important

Google Play review and production access are controlled by Google. CI success does not mean policy approval. Do not submit until every applicable declaration has been checked against the actual shipped code, SDKs, privacy policy and service contracts.
