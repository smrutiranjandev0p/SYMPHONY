# SYMPHONY Desktop changelog

This is an engineering changelog for the unreleased Windows companion. It is not a public Desktop release history.

## Unreleased — Android v3.5 parity work

### Added
- Portable validated Desktop backup and restore for profile/preferences, playback settings, library paths, favorites and recent tracks. Audio files and credentials remain excluded.
- Persistent resumable download queue with partial-file retention, Range validation, re-resolved stream URLs and resume/remove actions.
- Lyrics lookup through LRCLIB exact/search and Lyrics.ovh plain-text fallback; LRC offsets/repeated timestamps and secure TTML word timing.
- Local Home shelves for Continue Listening, Favorites and cross-market Charts.
- Reused Android's pure-Kotlin beat/key analyzer for local-file AutoMix cue planning and phrase-aware crossfade.
- Optional Firebase email/password account setup with verification/password reset, DPAPI-protected refresh-token session storage and explicit Firestore upload/restore.
- Windows system tray menu, close-to-tray, playback controls and notifications for playback/download/cloud events.

### Changed
- Desktop branch tracks the latest Android main v3.5 baseline.
- Jam WebSocket lifecycle cleanup and regional chart loading are wired into Flow and Home.

### Still pending
- Google/Facebook desktop OAuth, automatic sync/conflict resolution, full personalized Home, full lyrics provider ecosystem/translation, AutoMix tempo/vocal/bass automation, Windows native SMTC session metadata, startup controls and physical Windows acceptance testing.

No public Desktop installer release is claimed by this engineering changelog.
