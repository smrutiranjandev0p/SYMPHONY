# SYMPHONY 3.0 — Google Play edition

**Package:** `com.symphony.app`  
**Version:** `3.0` (`versionCode 49`)  
**Target SDK:** Android 16 / API 36

## Included in the Play edition

- Local music library playback and queue management.
- Updated Media3 playback stack (1.11.1).
- Matching LGPL-2.1-or-later FFmpeg decoder with 4 KB / 8 KB / 16 KB page-size compatibility checks and platform decoder fallback.
- Updated loudness and stream-alignment handling.
- Migration of legacy `lw_*` preferences into the `symphony_*` namespace, preserving existing settings and backup restores.

## Distribution limitations

The Play edition deliberately remains a local-library music player. Online YouTube extraction/streaming, downloading, global online Flow charts, and Jam room/chat surfaces stay disabled in this Play distribution. Those features remain in the direct GitHub APK distribution and are not represented as features of this Play listing.

This separation is intentional: the Play bundle must not package the APK-only extractor stack or request `REQUEST_INSTALL_PACKAGES`.

## Before uploading to Google Play

1. Confirm the AAB upload certificate matches the registered Play Console upload key and verify the Play App Signing certificate remains compatible with existing installs.
2. Complete the Play Console declarations (Data Safety, content rating, target audience, app access, ads, permissions, developer contact).
3. Upload to Internal testing, then complete the required closed test for this personal developer account before requesting production access.
