# Google Play Store listing — SYMPHONY

> **Draft only — Play candidate v3.0 / versionCode 51.** This copy describes the Play-compatible local-music-player experience. Use it only after the exact corrected v3.0 AAB, merged manifest, optional integration routes and store declarations have been reviewed. Do not advertise online chart streaming, unofficial YouTube extraction, background YouTube audio, online downloads or Jam rooms in this Play edition.

## Store identity

- **App title:** SYMPHONY – Music Player
- **Category:** Music & Audio
- **Short description (under 80 characters):** A personal music player for your library, playlists and audio controls.
- **Developer display name:** Confirm in Play Console before submission.
- **Support email:** Add a monitored public support address before submission.
- **Privacy policy URL:** `https://smrutiranjandev0p.github.io/SYMPHONY/privacy-policy/` — latest Party Torch permission disclosure deployed successfully in workflow [#51023561674](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/51023561674). Confirm it opens in a signed-out browser and mobile browser before submission.

## Full description — conservative draft

SYMPHONY is a native Android music player designed to make your personal music library feel at home.

Play audio files stored on your device, organise your collection, shape your queue and tune your listening experience with a clean, artwork-first interface. This Google Play edition focuses on your local music library; it does not offer online catalogue streaming or unofficial music downloads.

**YOUR MUSIC, YOUR WAY**
- Browse and play supported local audio files.
- Discover your collection in Flow, an artwork-first vertical player with selectable artwork borders and configurable visual atmosphere.
- Organise favourites, playlists, queue and playback history.
- Adjust sound with the built-in equalizer and supported audio effects.
- Use Party Torch on supported devices: optional music-reactive flashlight pulses while your music plays.
- Start music recognition when you choose to identify a song; a locally generated audio fingerprint is sent to the recognition provider, not the raw recording.
- Use Android media notifications and compatible headset/Bluetooth controls.
- Personalise the app with appearance themes and launcher icon styles.
- Review listening statistics based on your activity in the app.
- Add compatible home-screen music widgets.

**PRIVACY & CONTROL**
SYMPHONY does not require a SYMPHONY account for local music playback. You choose which files and optional permissions to use. Music recognition, scrobbling, lyrics lookup and Cast can send the limited information needed for a feature you initiate to the selected provider or receiver. Party Torch reads the app's playback waveform locally and controls the camera flash; it does not record microphone audio or send waveform data. Review the privacy policy and each provider's terms before enabling optional integrations. Backup exports exclude reusable login credentials and session tokens.

**PLEASE NOTE**
Feature availability depends on your device, Android version, selected permissions, supported audio formats and compatible hardware. Use the app settings to manage optional audio and visual features.

## Store assets required

- [x] 512 × 512 px RGBA PNG icon candidate, max 1 MB — exported from the existing 256 px Purple Glass launcher asset by upscaling; workflow [run #46653900766](https://github.com/smrutiranjandev0p/SYMPHONY/actions/runs/46653900766); SHA-256 `36753ac81fbd802c0c2d23bcb81054d65f64dfcf977b04fa184346da5e127d45`. Final high-fidelity review is still required.
- [x] 1024 × 500 px RGB PNG feature-graphic draft — `SYMPHONY-Play-Store-Feature-Graphic-1024x500.png`; SHA-256 `84b0722e1c69f55d92bbf5dad7026e9ec513a382df7fce14ef8510c8017ccbd5`; check the supplied asset package and approve design before uploading.
- [ ] 2–8 genuine phone screenshots, 320–3840 px on each side, max 8 MB each
- [ ] Screenshot sequence should show real screens from the exact Play build (Library, local playback, queue, audio controls, appearance/settings and statistics where functional)
- [ ] No fabricated screenshots, unsupported feature claims, third-party copyrighted artwork or misleading badges/text
- [ ] Optional promo video only if it shows the real Play build and meets Play preview-asset rules

## Play Console declarations — do not guess

- **App access:** Core local playback should be accessible without a SYMPHONY account; verify this against the final build. Document any gated integration for reviewers.
- **Ads:** Confirm from the final merged dependency graph and app behaviour; do not select an answer based on the APK edition.
- **Data safety:** Complete only after auditing the final Play variant's network calls, SDKs, permissions, identifiers, audio recognition, crash/diagnostic and backup behaviour.
- **Content rating:** Complete the official questionnaire based on actual features and content.
- **Target audience:** Select the real intended audience; do not target children unless the app is designed for them and all applicable requirements are met.
- **Account deletion:** Determine whether the submitted build allows creation of any account and implement the required deletion route if applicable.
- **Permissions and foreground services:** Explain each permission only where necessary and accurately describe media playback, microphone/audio recognition, camera/flash and media-library use.

## Release gating

The v3.0 / versionCode 49 candidate is being rebuilt after a backup-privacy correction. Earlier AAB artifacts are superseded and must not be uploaded. Use only the artifact from the final successful corrected-source workflow after Play unit tests, runtime-dependency, manifest, signer, bundletool and DEX gates pass. This is technical evidence only; the listing remains a draft until policy declarations, Play Console signing, App Bundle Explorer review, physical-device checks and genuine screenshots are complete. The public GitHub APK remains a separate distribution line with a different feature set.

Google's official preview-asset requirements: https://support.google.com/googleplay/android-developer/answer/9866151  
Google's app-review preparation guidance: https://support.google.com/googleplay/android-developer/answer/9859455
