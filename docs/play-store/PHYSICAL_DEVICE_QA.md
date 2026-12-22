# SYMPHONY v3.0 — Physical-device QA

**Target build:** Play Store edition, versionName `3.0`, versionCode `50`, package `com.symphony.app`.

## Why the screenshot workflow is manual-only

The hosted Android 16 emulator screenshot workflow repeatedly lost its QEMU/ADB device during the SAF music-folder import flow. The latest diagnostics showed the emulator process disappearing and ADB reporting no devices; they did not establish a SYMPHONY application crash. Re-running the same hosted emulator job is not a reliable release gate.

The screenshot workflow is therefore retained for optional manual diagnosis, but no longer starts on every Play-branch push. Do not treat its status as the result of the Play AAB build.

## Automated release gates

The `Build SYMPHONY Play Store AAB` workflow remains push-triggered for Play app/source and build configuration changes. It must pass:

- Play release compilation and Play-variant unit tests.
- Runtime dependency boundary check (no APK-only stream extractor dependencies in the Play variant).
- Signed AAB build and bundletool validation.
- Play manifest/updater checks and upload-certificate fingerprint check.
- Extractor-bytecode exclusion check.
- AAB artifact upload.

The workflow additionally emits `SYMPHONY-v3.0-Physical-Device-QA-APK`, a signed universal APK generated from the same Play AAB. This APK is for installation/QA only; upload the `.aab`, not this APK, to Play Console.

## Install the exact Play variant on a physical phone

1. Open the successful `Build SYMPHONY Play Store AAB` run on GitHub Actions.
2. Download the `SYMPHONY-v3.0-Physical-Device-QA-APK` artifact and extract `universal.apk`.
3. On the Android phone, enable Developer options and USB debugging. Connect it to the laptop and approve the computer's debugging prompt.
4. From a terminal in the extracted folder, run:

   ```bash
   adb devices
   adb install -r universal.apk
   adb shell am start -n com.symphony.app/.MainShellActivity
   ```

   The phone should appear as `device` in `adb devices`. If it shows `unauthorized`, approve the RSA prompt on the phone and run `adb devices` again.

## Physical-device test checklist

- First launch completes and Flow stays open without a crash.
- Grant the requested local-audio access through the Android folder picker; confirm a real local track is visible.
- Play, pause, seek, next/previous, queue changes and audio output work.
- Background playback and lock-screen/notification controls work after leaving the app.
- Home, Library and Statistics open and remain responsive.
- Appearance/theme changes persist after leaving and reopening the app.
- Re-test any device-specific audio, Bluetooth/headphone, battery-optimization or permission behaviour relevant to the phone.
- Test Jam separately when its backend is available; record the exact room/connect result rather than assuming a successful UI launch proves network connectivity.

Capture genuine phone screenshots only after each page is visibly settled. For example:

```bash
adb shell screencap -p /sdcard/Download/symphony-flow.png
adb pull /sdcard/Download/symphony-flow.png .
```

Repeat after navigating to each desired page. Do not use emulator, launcher, splash or diagnostic screens as Play listing screenshots.

## Collect diagnostics if a device test fails

Clear old logs, reproduce once, then save the device log:

```bash
adb logcat -c
# Reproduce the issue on the phone.
adb logcat -d -v threadtime > symphony-device-logcat.txt
```

Keep the log private until reviewed; it may contain device or account details.

## Release decision

A green AAB workflow proves the bundle and automated checks passed. It does **not** prove real-device UX, Play Console declarations, closed testing or production publication. Complete the physical-device checks and the outstanding Play Console requirements before submission.
