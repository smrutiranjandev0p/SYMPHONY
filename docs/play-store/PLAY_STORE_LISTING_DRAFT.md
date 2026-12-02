# Google Play Store listing — SYMPHONY

> **Draft only — Play candidate v2.6.1 / versionCode 47.** This copy describes the conservative local-music-player experience. Use it only after the exact code-47 AAB, merged manifest, optional integration routes and store declarations have been reviewed. Do not advertise YouTube stream extraction, background YouTube audio, ad removal or YouTube downloads.

## Store identity

- **App title:** SYMPHONY – Music Player
- **Category:** Music & Audio
- **Short description (under 80 characters):** A personal music player for your library, playlists and audio controls.
- **Developer display name:** Confirm in Play Console before submission.
- **Support email:** Add a monitored public support address before submission.
- **Privacy policy URL:** `https://smrutiranjandev0p.github.io/SYMPHONY/privacy-policy/` — GitHub Pages deployment completed successfully in workflow #46816104889. Still open it in a signed-out browser and mobile browser before submission.

## Full description — conservative draft

SYMPHONY is a native Android music player designed to make your personal music library feel at home.

Play audio files stored on your device, organise your collection, shape your queue and tune your listening experience with a clean, artwork-first interface.

**YOUR MUSIC, YOUR WAY**
- Browse and play supported local audio files.
- Organise favourites, playlists, queue and playback history.
- Adjust sound with the built-in equalizer and supported audio effects.
- Use Android media notifications and compatible headset/Bluetooth controls.
- Personalise the app with appearance themes and launcher icon styles.
- Review listening statistics based on your activity in the app.
- Add compatible home-screen music widgets.

**PRIVACY & CONTROL**
SYMPHONY does not require a SYMPHONY account for local music playback. You choose which files and Android permissions to use. Optional third-party integrations, if included in the final Play release, may connect to their respective providers and are subject to those providers' terms and privacy policies.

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

The code-47 / v2.6.1 Play candidate has completed CI and passed the compile, 1,258 Play-variant unit tests, runtime-dependency, merged-manifest, signer and DEX gates. The actual AAB was independently checked for SHA-256, ZIP integrity, JAR signature, signing-certificate continuity and prohibited extractor strings. This is technical evidence only; the listing remains a draft until policy declarations, privacy, Play Console signing, bundletool/device checks and genuine screenshots are complete. Keep online catalogue, unofficial stream extraction, audio separation, YouTube downloads and YouTube background playback out of the Play product. The public GitHub APK remains a separate distribution line.

Google's official preview-asset requirements: https://support.google.com/googleplay/android-developer/answer/9866151  
Google's app-review preparation guidance: https://support.google.com/googleplay/android-developer/answer/9859455
