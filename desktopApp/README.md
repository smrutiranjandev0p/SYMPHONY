# SYMPHONY Desktop

The desktop companion for SYMPHONY. This is an early Windows-first preview built separately from the Android application.

## Current preview

- Native desktop window and SYMPHONY dark / violet visual direction.
- Flow, Home, Statistics and Library navigation shell.
- Import multiple local audio files and display them in the library.
- No online YouTube extraction is included in this desktop preview.
- Playback engine, metadata scanning, playlists, audio effects and packaging verification are future milestones.

## Build

Requires JDK 17 or newer.

```powershell
.\gradlew.bat :desktopApp:run
.\gradlew.bat :desktopApp:packageExe
.\gradlew.bat :desktopApp:packageMsi
```

The desktop module is isolated from the Android app module. Android v2.5 remains unchanged on `main`.
