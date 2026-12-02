# SYMPHONY Play Edition — v2.6.1 change summary

**Candidate:** v2.6.1 · Android version code 47 · package `com.symphony.app` · target SDK 36  
**Source branch:** `play-store-release`  
**Status:** Build and CI verified; not uploaded to Google Play and not approved by Google.

## Play edition changes

- Added a dedicated `playStore` build variant that remains separate from the direct-download APK release.
- Focused the Play edition on playback of the user's local music library and local playlists.
- Removed `REQUEST_INSTALL_PACKAGES` from the Play merged manifest and disabled GitHub APK update polling/installation for this variant.
- Moved NewPipe extractor implementation into the APK-only source set; the Play variant excludes NewPipe Extractor, InnerTubeX, Rhino and their APK-only extraction implementation.
- Added fail-closed Play guards and local-only screens/notices for online catalogue, streaming, download and remote import entry points.
- Hid live Jam rooms and disabled Last.fm Friends/friend-profile screens in the Play edition; direct-download APK builds retain these optional integrations.
- Kept the same application ID and release signing configuration; version code 47 is higher than the public APK's version code 46 so it can be submitted as a newer Play version if the Play App Signing certificate is configured to preserve install continuity.

## Verification recorded

- GitHub Actions run [#46805008131](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46805008131) completed successfully.
- APK release source compilation passed.
- Play variant unit tests: 1,258 passed across 188 suites; zero failures, errors or skipped tests.
- Play runtime dependency boundary check passed.
- Merged Play manifest and updater-flag checks passed.
- Signed AAB metadata/signature checks and DEX exclusion scan passed.
- Added a pinned Google bundletool 1.18.3 validation gate to the CI workflow; its first run is still pending.
- Independently downloaded AAB SHA-256: `f25d0bcec7a34c758fdcdef2f3a406fe7b802bdf896ed060969ac294ca5c559e`.
- Signing certificate SHA-256: `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`.

## Still required before submission

- Confirm the matching app-signing certificate in Play Console.
- Run the newly added pinned bundletool 1.18.3 validation gate and inspect the exact AAB in Play Console App Bundle Explorer.
- Reconcile the privacy policy, Data safety answers, permission declarations, SDKs and outbound network calls with the exact final Play build.
- Open the published privacy policy from a signed-out browser and mobile browser.
- Add a monitored support email and complete developer contact details.
- Capture 2–8 genuine phone screenshots from the final Play build and approve the icon/feature graphic.
- Run internal/closed testing and satisfy any account-specific production-access requirements.

The public APK remains the separate v2.6 / versionCode 46 release on `main`. This Play edition change summary does not claim a Play Store upload, approval or publication.
