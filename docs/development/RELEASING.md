# SYMPHONY release procedure

This guide describes the current GitHub release process. A GitHub APK release and a Google Play AAB build are separate deliverables.

## Before release

1. Confirm the intended source is merged into `main` and the working tree is clean.
2. Update `versionName` and increment `versionCode` in `app/build.gradle.kts`. Never reuse a version code.
3. Review the target SDK, minimum SDK variants, signing configuration and package identifiers.
4. Update the top entry in `CHANGELOG.md` and the current-version section and download links in `README.md`.
5. Check workflow defaults and artifact naming against the intended version. Keep the release notes honest about what actually changed.

## GitHub APK release

1. Open **Actions → Publish Selected Release → Run workflow**.
2. Enter the tag (for example, `2.6`), release title and concise release notes.
3. Review the run. It must complete APK builds for Universal, Universal Uncompressed, vivo Origin Island and Android 7 legacy variants.
4. Confirm signer-certificate verification and SHA-256 checksum generation pass.
5. Confirm the GitHub Release is published, not a draft or prerelease, and contains all expected APK files plus `SHA256SUMS.txt`.
6. Verify the download links from the README against the published asset names.

## Google Play App Bundle

The Play Store build is separate from the GitHub APK build. The next candidate uses the dedicated `playStore` build type, versionName `3.1.3` and versionCode `58`; the standard GitHub APK remains `3.1.1` / `56`. v3.1.2 / 57 is already uploaded to Internal Testing.

- The Play Store variant removes the sideload-only `REQUEST_INSTALL_PACKAGES` permission and Advertising ID permission from the merged Play Store manifest. Do not remove these from the GitHub APK manifest as part of this isolated distribution change.
- The Play Store variant routes app update actions to the official Play Store listing; standard GitHub APKs retain the GitHub APK updater.
- Keep `mediaPlayback` in the Play Store manifest for background music. Remove `mediaProjection` and the `AudioPlaybackCaptureService` from the Play Store merged manifest; Play Store Music Recognition uses microphone input. The standard GitHub APK retains its existing MediaProjection audio-capture path. Google Cast is separate and remains unchanged.
- Verify the signed AAB, expected upload certificate, version metadata and merged manifest. Confirm `mediaPlayback` remains and `mediaProjection` / `AudioPlaybackCaptureService` are absent from the Play Store variant.
- After merging a tested candidate to `main`, rebuild the AAB from `main` and verify the uploaded artifact again before uploading to Play Console. An Actions artifact is not a Play Console submission or Google approval.

## After publication

- Record the release tag and successful workflow URLs in `CHANGELOG.md`.
- Verify the root README shows the published version and correct downloads.
- Do not claim device testing from CI results alone. Record physical-device installation, in-place upgrade, playback, launcher icon and OEM-specific checks separately.
- Keep Play Console review, policy declarations and store approval status separate from GitHub release status.

## Safety

Never commit keystores, signing credentials, API tokens, private configuration or user data. Do not run an old release tag workflow to publish an existing version again; inspect the existing release before any replacement or re-run.
