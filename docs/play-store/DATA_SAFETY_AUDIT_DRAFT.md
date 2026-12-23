# SYMPHONY Play Edition — Data Safety audit draft

**App:** `com.symphony.app` · **Play build:** v3.0 / versionCode 52  
**Source branch:** `play-store-v3.0-build52-remove-unused-projection` · **Audit date:** 23 December 2026  
**Status:** Evidence draft only. No Data Safety answers have been entered or attested in Play Console. The Play v3.0 UI does not expose Music Recognition; Build 52 removes the unused MediaProjection service and permission from the Play merged manifest.

Google defines collection as transmitting user data off-device, including transmissions directly to third-party SDKs/services. It also treats some transfers to another app on the device as sharing. On-device-only processing is not collected. Ephemeral processing still has to be disclosed in the form even if it is not displayed on the Play listing. See [Google's Data Safety guidance](https://support.google.com/googleplay/android-developer/answer/10787469).

## High-confidence facts from the Play source

- SYMPHONY does not operate its own user account database or cloud-storage service.
- Local library references, local playlists, preferences, listening statistics, local diagnostics and backup files are stored on-device. The crash recorder writes local files; the policy says diagnostic/crash reports are not automatically uploaded.
- The Play-specific source excludes unofficial YouTube/Spotify stream-extraction, online music catalogue charts, Jam room/chat and Last.fm Friends/friend-profile browsing. Play Flow keeps its artwork-first local playback UI and does not advertise cross-market online charts. The separate direct APK retains additional integrations.
- No ad SDK or app-operated analytics collection service appears in the inspected Play source/dependency configuration. The Play Console Ads declaration was saved as “No, my app does not contain ads”.
- Last.fm scrobbling, ListenBrainz, Libre.fm, lyrics/artwork lookups and Google Cast are present as optional integrations in the Play code path. The Music Recognition composable is not mounted by any Play screen and is not part of the Play v3.0 feature set.
- There is no SYMPHONY account creation or sign-in requirement for core local playback. The App access declaration was saved as “No” (no restricted areas / no reviewer sign-in details required).

## Candidate data flows and Google Data Safety categories

| Flow | Data transmitted | Candidate Data Safety type | Recipient / purpose | Required? |
|---|---|---|---|---|
| Last.fm scrobbling / now playing | Track artist, title, optional album, listening timestamp; Last.fm username/session/auth material for account connection | User IDs; App interactions (listening activity) | Last.fm; authentication and optional scrobbling | Optional, user configured |
| ListenBrainz | Track artist, title, optional album, listened-at timestamp; ListenBrainz token and returned username | User IDs; App interactions (listening activity) | ListenBrainz or configured compatible server; authentication and optional scrobbling | Optional, user configured |
| Libre.fm | Username/password-derived auth token during connection; session key; track artist/title/album/timestamp | User IDs; App interactions (listening activity) | Libre.fm or configured compatible server; authentication and optional scrobbling | Optional, user configured |
| Lyrics/artwork lookup | Track title, artist, album, duration and provider track identifiers, depending on selected provider | App interactions or other app activity; exact category should be checked against the current Google data-type definitions | Selected metadata/lyrics provider; return lyrics/artwork | Optional, user initiated |
| Music recognition | A short audio sample is captured and fingerprinted locally; the recognition request sends a fingerprint/signature, sample duration, timestamp, time-zone ID and fixed placeholder coordinates (not GPS location) | Audio files → voice/sound recording or other audio data is a **classification question**; do not claim raw audio is uploaded | Shazam recognition endpoint; identify track | Optional, user initiated |
| Google Cast | Track metadata, a local playback URL and the selected audio stream served by the app to the chosen receiver | Candidate data type: **Music files** for the actual music stream; track metadata may also constitute app activity depending on the form's definitions | Selected Cast receiver/device; play the selected track | Optional, user initiated |

### Important distinctions

Google's Data Safety guidance says a transfer to a third party based on a specific action the user initiates, where the user reasonably expects that transfer, may be excluded from the **sharing** declaration. Cast is initiated when the user chooses a receiver, so assess the actual consent/receiver-selection UI against that exception. Do not automatically mark the Cast flow as exempt: verify the disclosure shown immediately before/at the transfer, and separately assess any data collection and encryption-in-transit answers. Official guidance: https://support.google.com/googleplay/android-developer/answer/10787469.

- The recognition implementation does **not** intentionally send the raw microphone/internal-playback sample. It builds a fingerprint locally and sends the signature payload. The exact Google category for a derived audio fingerprint needs a deliberate policy decision; do not claim raw audio upload.
- Local music files, local playlists, playback history, settings, cached artwork, Party Torch's playback-session visualizer values and crash reports are processed/stored locally unless a separate optional integration sends a limited portion of the information elsewhere.
- The v3.0 Backup & Restore implementation now excludes reusable login credentials and session tokens from JSON exports (YouTube Music cookies/channel delegation/page tokens, Spotify session cookies/tokens, Last.fm API/session credentials, ListenBrainz tokens and Libre.fm session keys). Restore also drops such credentials from older `lw_*` backups. A failed restore uses an in-memory rollback snapshot to preserve credentials already present on the device.
- The published privacy policy v1.2 is consistent with the broad flows above, but final declarations must match the exact Play build, not the direct APK.

## Security / encryption finding

External default service endpoints use HTTPS. Two implementation details need separate treatment before answering the Play questionnaire:

1. `CastStreamServer.kt` constructs a `http://` receiver URL and serves the selected audio stream over the local network. This is a local device-to-device transfer, not a normal remote HTTPS API call; determine whether the Cast receiver handoff is within the Play form's collection/sharing scope before attesting.
2. `ExtraScrobblers.kt` accepts a user-supplied URL scheme in `normalizeServer`, but `app/src/main/res/xml/network_security_config.xml` sets `base-config cleartextTrafficPermitted="false"` and permits cleartext only to `127.0.0.1` and `localhost`. Therefore, an arbitrary remote HTTP scrobbling endpoint should be blocked by Android's network security policy; acceptance by the URL parser alone does **not** prove that credentials/listens can be transmitted to a remote server over plaintext. Loopback HTTP is a separate local-only exception. Verify the final merged network security configuration and test the behavior on the Play build before closing this item.

**Conservative current answer:** do not select “Yes” for “Is all user data collected by your app encrypted in transit?” until the Cast transfer is classified under Google's guidance and the final Play build's outbound network-security behavior is verified. A “Yes” answer is not yet fully evidenced by the current source review.

Relevant source:
- `app/src/main/java/com/symphony/app/ui/feed/FlowPartyTorch.kt` (camera flash control and on-device playback visualizer)
- `app/src/main/java/com/symphony/app/ui/recognition/MusicRecognitionViewModel.kt` and `app/src/main/java/com/symphony/app/data/recognition/MicCapture.kt` (user-initiated audio capture and local fingerprinting)
- `app/src/main/java/com/symphony/app/data/backup/BackupRepository.kt` (credential redaction in manual JSON backup/restore)
- `app/src/main/java/com/symphony/app/playback/cast/CastStreamServer.kt` (local HTTP stream)
- `app/src/main/java/com/symphony/app/data/scrobbler/ExtraScrobblers.kt` (`normalizeServer`, provider writes)
- `app/src/main/java/com/symphony/app/data/repository/ScrobbleRepository.kt` (Last.fm listening payloads)
- `app/src/main/java/com/symphony/app/data/recognition/RecognitionClient.kt` (Shazam fingerprint payload)
- `app/src/main/java/com/symphony/app/diagnostics/CrashRecorder.kt` (local-only crash reports)
- `app/src/main/AndroidManifest.xml` (permissions and services)

## Data Safety questionnaire — draft answers / review items

1. **Does the app collect or share required user data types?** Candidate: **Yes**, because user identifiers and listening activity are sent to optional third-party integrations. The precise data types above need to be selected.
2. **Is all collected user data encrypted in transit?** **Do not answer Yes yet.** The Cast local stream uses HTTP and custom scrobbling servers can be configured with HTTP.
3. **Does the app allow users to create an account?** **No SYMPHONY account creation.**
4. **Can users log in with accounts created outside the app?** Candidate: **Yes** for optional third-party scrobbling providers (Last.fm, ListenBrainz, Libre.fm). The form's exact “how are these accounts created?” selections need to be aligned with its current options.
5. **Account deletion URL:** No SYMPHONY-operated account exists. Third-party accounts are governed/deleted through their respective providers. Do not invent a SYMPHONY account-deletion endpoint.
6. **Can users request deletion of some/all data without deleting an account?** No central SYMPHONY server/account data exists; local data can be removed through Android app storage controls. Third-party scrobbles and service account data require the provider's own deletion controls. Confirm the correct console selection and whether a public data-deletion information page is required.
7. **SDK/library data:** Recheck Google Cast SDK and all selected metadata providers for their own collection/disclosure. No ad or app analytics SDK was found in the inspected Play dependency configuration.

## Still needs final confirmation before submission

- Reconcile Cast's local HTTP transfer with Google's collection/sharing and encryption definitions.
- Decide the correct category for Shazam's derived audio fingerprint.
- Verify exactly which optional providers and controls remain visible in the final Play AAB, including Cast, optional scrobbling, lyrics and Party Torch.
- Confirm Party Torch's `CAMERA` and `RECORD_AUDIO` permission disclosures match the user-facing flow; the implementation uses audio-session visualizer data locally and only controls the physical flash.
- Confirm the Shazam recognition feature is clearly user initiated and that the correct Google data type is selected for the derived fingerprint; do not claim the raw sample is sent.
- Check whether ListenBrainz / Libre.fm custom servers are exposed to Play users and whether HTTP must be blocked.
- Confirm deletion expectations for third-party service data.
- Review every SDK's privacy/data disclosures and the final merged manifest.
- Complete all five Data Safety steps and review the preview in Play Console before attesting.

**Do not import guesses or submit this document as a completed Data Safety form.** The draft intentionally separates local-only processing from data sent to external services and flags the unresolved security/category decisions.
