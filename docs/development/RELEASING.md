# SYMPHONY release procedure

This guide describes the current release workflow. A published GitHub APK release and a Google Play App Bundle submission are separate deliverables with separate verification and approval states.

## Current release baseline

- Current mainline/GitHub release: **v3.5**, `versionName 3.5`, `versionCode 60`.
- Standard package ID: `com.symphony.app`; targetSdk 36; compileSdk 37.2.
- Standard minSdk: 29. Android 7 legacy packaging uses minSdk 24.
- The signed v3.5 / 60 AAB has been submitted to Play Console Closed Testing. Google review and tester availability must be checked in Play Console; a GitHub release does not prove Play approval.

## Before preparing the next release

1. Confirm the intended source is merged into `main` and the working tree is clean.
2. Increment `versionCode` monotonically and set the intended `versionName` in `app/build.gradle.kts`. Never reuse a version code or overwrite a public tag.
3. Review target/minimum SDKs, signing configuration, package identifiers and distribution-specific manifests.
4. Update the top entry in `CHANGELOG.md`, root `README.md`, and any affected setup or distribution guides.
5. Check workflow defaults and artifact names against the intended version. Keep release notes accurate and distinguish tested behaviour from assumptions.
6. Run the relevant unit tests and build workflows. Record physical-device tests separately from CI.

## GitHub APK release

1. Open **Actions → Publish Selected Release → Run workflow** on the intended mainline commit.
2. Enter a new tag and release title. Never reuse an existing release tag.
3. Confirm the workflow builds Universal, Universal Uncompressed, vivo Origin Island and Android 7 legacy variants, where configured.
4. Confirm signer-certificate verification and SHA-256 checksum generation pass.
5. Confirm the GitHub Release is published (not draft/prerelease) and contains all expected APKs plus `SHA256SUMS.txt`.
6. Verify every download link in the root README against the published asset names and verify at least one checksum locally.

## Google Play App Bundle

The Play Store build uses the dedicated `playStore` build type and must be treated independently from the GitHub APK release.

- Keep the standard APK and Play Store variant on the version intended for the same release. The current v3.5 baseline uses `versionName 3.5` / `versionCode 60` for both.
- The Play Store merged manifest removes sideload-only `REQUEST_INSTALL_PACKAGES` and Advertising ID permission. Verify each final merged manifest rather than relying on source declarations alone.
- The Play Store variant uses the official store listing for updates. The standard GitHub APK retains its GitHub APK updater.
- Keep `mediaPlayback` for user-started background music. The Play Store variant excludes `mediaProjection` and `AudioPlaybackCaptureService`; its Music Recognition path uses the microphone. The standard GitHub APK retains its existing internal-audio recognition path. Google Cast is separate.
- Verify the signed AAB, expected upload certificate, version metadata and merged manifest. Do not put signing credentials or private configuration in Git.
- Submit the verified AAB through Play Console and record the actual track/status. A successful CI build or a published GitHub APK does not mean the AAB has been submitted, reviewed, approved or made public.
- For personal developer accounts subject to the newer closed-testing requirement, verify the current Play Console eligibility checklist. The published Google guidance specifies 12 opted-in testers continuously for 14 days before applying for production access: [Google Play testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en-IN).

## After publication/submission

- Record the GitHub release tag, published assets and successful workflow URLs in `CHANGELOG.md`.
- Verify the root README version badges and all release links.
- Record app installation, in-place upgrade, playback, launcher icon and OEM-specific checks against the exact variant tested.
- Track Play Console review, closed-testing participation, policy declarations and production approval separately from GitHub release status.

## Safety

Never commit keystores, signing credentials, API tokens, Firebase configuration or user data. Do not rerun an old tag workflow to republish an existing version; inspect the existing release and create a new version/tag instead.
