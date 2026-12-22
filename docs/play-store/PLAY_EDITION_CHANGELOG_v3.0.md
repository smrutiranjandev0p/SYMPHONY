# SYMPHONY 3.0 — Google Play edition

**Package:** `com.symphony.app`  
**Version:** `3.0` (`versionCode 51`)  
**Target SDK:** Android 16 / API 36

## Included in the Play edition

- Local music library playback and queue management.
- The v3.0 artwork-first Flow presentation: vertical artwork cards, selectable artwork borders, configurable atmosphere effects, the favourite control and Party Torch UI. Flow uses only playback sources supported by the Play edition.
- Updated Media3 playback stack (1.11.1).
- Matching LGPL-2.1-or-later FFmpeg decoder with 4 KB / 8 KB / 16 KB page-size compatibility checks and platform decoder fallback.
- Updated loudness and stream-alignment handling.
- Migration of legacy `lw_*` preferences into the `symphony_*` namespace, preserving existing settings and compatible backup imports.
- Backup/export keeps playlists and preferences but excludes reusable login credentials and session tokens, in line with the in-app Backup & Restore notice.

## Distribution limitations

The Play edition deliberately remains a local-library music player. Online YouTube extraction/streaming, downloads, global cross-market Flow chart aggregation, and Jam room/chat surfaces stay disabled in this Play distribution. Those features are not represented as features of this Play listing. The Flow visuals do not imply that unsupported online tracks can be streamed in the Play edition.

This separation is intentional: the Play bundle must not package the APK-only extractor stack or request `REQUEST_INSTALL_PACKAGES`.

## Before uploading to Google Play

1. Confirm the AAB upload certificate matches the registered Play Console upload key and verify the Play App Signing certificate remains compatible with existing installs.
2. Complete the Play Console declarations (Data Safety, content rating, target audience, app access, ads, permissions, developer contact).
3. Upload to Internal testing, then complete the required closed test for this personal developer account before requesting production access.


## Playback control correction — Build 51

- Give a live playback transport priority over the background recovery retry when the user taps Pause.
- Add regression coverage for buffering/recovery, USB playback, Cast and ordinary resume behavior.
