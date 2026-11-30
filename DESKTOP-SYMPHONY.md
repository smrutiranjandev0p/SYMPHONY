# SYMPHONY Desktop — Windows Port

Active development branch: `Desktop-SYMPHONY`

The desktop app follows the Android SYMPHONY product direction and visual identity. Android-only APIs are replaced with Windows/JVM equivalents; the Android `main` branch is not modified by desktop development.

## Working in the current desktop preview

- Compose Desktop Windows application shell with Flow, Home, Statistics, Library, Favorites, Sound Lab and Settings navigation.
- Local audio import for MP3, WAV and AIFF files.
- Local playback with play/pause, previous/next, seek and volume.
- Shuffle and repeat modes, including automatic next-track behavior at end of playback.
- Favorites and imported library paths persisted in the current Windows user profile.
- Local play-count statistics.
- Keyboard shortcuts: Space for play/pause, Left/Right for 5-second seek, Up/Down for volume.
- Windows EXE packaging through GitHub Actions.

## Port still required before calling it Android feature parity

- Replace the Java Sound preview backend with a robust Windows streaming/audio backend.
- Complete the real InnerTubeX JVM adapter and connect provider resolution to playback; the current NewPipe/InnerTubeX layer is only the resolver foundation/adapter contract.
- Port the Android DSP chain to a desktop real-time audio pipeline: 5-band/parametric EQ, bass enhancement, peak protection, loudness normalization, crossfade and AutoMix.
- Recreate Android's artwork-first vertical Flow using real artwork metadata, animated atmosphere, border effects and audio-reactive visualization.
- Add persistent playlists, metadata/tag editing, library folder monitoring and search.
- Add Windows system media keys, media-session integration, notifications, system tray and startup settings.
- Add desktop equivalents for lyrics, motion artwork, sharing/sync and supported external-device integrations.
- Complete Windows device testing for audio output, long playback sessions, suspend/resume, mixed formats and installer upgrade/uninstall.

## Release gate

A green CI build proves the code compiles and packages. It does not by itself prove audio output, provider resolution, DSP quality or feature parity. Keep this branch in preview until those checks pass on a real Windows machine.
