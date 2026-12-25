# SYMPHONY — Google Play launch checklist

This checklist tracks preparation for the first Google Play publication. The current main-branch app version is v3.1 (versionCode 55); the latest published GitHub APK release remains v3.0. GitHub build artifacts are separate from Google Play delivery. This is not a declaration that the app is already policy-compliant or approved.

## Build configuration

- [x] Package ID: `com.symphony.app` (must remain unchanged after first Play upload)
- [x] Version name: `3.1` (current main-branch build; latest published GitHub APK release remains v3.0)
- [x] Version code: `55`
- [x] Target SDK: Android 16 / API 36
- [ ] Build and inspect the v3.1 signed Android App Bundle (`.aab`) from the main-branch AAB workflow; CI artifact upload is not a Play Console submission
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
- [ ] Declare ads accurately (including third-party SDK behaviour, if any)
- [ ] Review all sensitive permissions and justify core functionality
- [ ] Complete foreground service declarations and media playback use details where requested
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

- Manifest requests `RECORD_AUDIO`, `CAMERA`, `READ_MEDIA_AUDIO`, legacy storage permissions, and foreground service permissions. Confirm each is necessary, runtime-requested appropriately, and accurately explained.
- `REQUEST_INSTALL_PACKAGES` is used for GitHub APK in-app updates. Verify whether this permission/use is permitted for the Play-distributed variant; consider disabling the external APK installer/update flow in the Play build.
- The app integrates external music services/sources and playlist imports. Review their terms, content rights, branding and distribution policies before submission.
- Do not publish the vivo Origin Island package under the normal Play package. It is a separate special-purpose build and is not the Play Store package.

## Important

Google Play review and production access are controlled by Google. CI success does not mean policy approval. Do not submit until every applicable declaration has been checked against the actual shipped code, SDKs, privacy policy and service contracts.
