# SYMPHONY Desktop Preview release process

The manual dispatcher lives in `.github/workflows/desktop-preview-dispatch.yml`.

## Availability

GitHub exposes `workflow_dispatch` only after the workflow file is present on the repository's default branch. This infrastructure-only PR must be reviewed and merged before the workflow appears in Actions. The Desktop app code itself remains on its separate feature branch.

## Prepare a draft

1. Open **Actions → Prepare SYMPHONY Desktop Preview release**.
2. Select an approved Desktop source branch, initially `desktop-sync-v3.5`.
3. Supply a numeric installer version such as `0.1.0`.
4. Run the workflow.

The workflow checks out the selected Desktop branch, records its exact commit SHA, builds the Windows EXE and MSI, verifies the runtime and entry point, generates SHA-256 checksums, and creates a **draft pre-release** tagged against the exact Desktop source commit.

The workflow does not publish the release publicly.

## Mandatory manual release gate

Do not publish the draft until a real Windows 10/11 x64 PC has passed:

- MSI installation and upgrade.
- Local MP3/WAV/AIFF/FLAC playback.
- Online search/playback, seek, previous/next and extended listening.
- Output-device selection, media keys, system tray and sleep/resume.
- Jam Android-to-Windows and Windows-to-Android sync/reconnect.
- The remaining acceptance checks in `DESKTOP-PARITY.md`.

Review release notes, third-party notices and checksums before publishing.

## Android link

The standard GitHub APK's About & System Desktop entry opens the repository's Desktop-filtered Releases page:

`https://github.com/smrutiranjandev0p/SYMPHONY/releases?q=desktop`

That page becomes a real user download only after a tested Desktop Preview is manually published. The Play Store build must not show this entry.
