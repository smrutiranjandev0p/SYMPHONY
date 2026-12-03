# SYMPHONY Play Edition — Data Safety audit draft

**App:** `com.symphony.app` · **Play build:** v2.6.1 / versionCode 47  
**Source branch:** `play-store-release` · **Audit date:** 3 December 2026  
**Status:** Evidence draft only. No Data Safety answers have been entered or attested in Play Console.

Google defines collection as transmitting user data off-device, including transmissions directly to third-party SDKs/services. It also treats some transfers to another app on the device as sharing. On-device-only processing is not collected. Ephemeral processing still has to be disclosed in the form even if it is not displayed on the Play listing. See [Google's Data Safety guidance](https://support.google.com/googleplay/android-developer/answer/10787469).

## High-confidence facts from the Play source

- SYMPHONY does not operate its own user account database or cloud-storage service.
- Local library references, local playlists, preferences, listening statistics, local diagnostics and backup files are stored on-device. The crash recorder writes local files; the policy says diagnostic/crash reports are not automatically uploaded.
- The Play-specific source excludes unofficial YouTube/Spotify stream-extraction and account-sync routes; Jam and Last.fm Friends/friend-profile browsing are gated to local-only notices. The separate direct APK retains additional integrations.
- No ad SDK or app-operated analytics collection service appears in the inspected Play source/dependency configuration. The Play Console Ads declaration was saved as “No, my app does not contain ads”.
- Last.fm scrobbling, ListenBrainz, Libre.fm, lyrics/artwork lookups, user-initiated music recognition and Google Cast are present as optional integrations in the Play code path. They must not be described as absent.
- There is no SYMPHONY account creation or sign-in requirement for core local playback. The App access declaration was saved as “No” (no restricted areas / no reviewer sign-in details required).

## Candidate data flows and Google Data Safety categories

| Flow | Data transmitted | Candidate Data Safety type | Recipient / purpose | Required? |
|---|---|---|---|---|
| Last.fm scrobbling / now playing | Track artist, title, optional album, listening timestamp; Last.fm username/session/auth material for account connection | User IDs; App interactions (listening activity) | Last.fm; authentication and optional scrobbling | Optional, user configured |
| ListenBrainz | Track artist, title, optional album, listened-at timestamp; ListenBrainz token and returned username | User IDs; App interactions (listening activity) | ListenBrainz or configured compatible server; authentication and optional scrobbling | Optional, user configured |
| Libre.fm | Username/password-derived auth token during connection; session key; track artist/title/album/timestamp | User IDs; App interactions (listening activity) | Libre.fm or configured compatible server; authentication and optional scrobbling | Optional, user configured |
| Lyrics/artwork lookup | Track title, artist, album, duration and provider track identifiers, depending on selected provider | App interactions or other app activity; exact category should be checked against the current Google data-type definitions | Selected metadata/lyrics provider; return lyrics/artwork | Optional, user initiated |
| Music recognition | A short audio sample is captured and fingerprinted locally; the recognition request sends a fingerprint/signature, sample duration, timestamp, time-zone ID and fixed placeholder coordinates (not GPS location) | Audio files → voice/sound recording or other audio data is a **classification question**; do not claim raw audio is uploaded | Shazam recognition endpoint; identify track | Optional, user initiated |
| Google Cast | Track metadata and local playback URL; local audio stream served by the app to the selected receiver | Music/audio and/or app interactions; sharing classification needs review | Selected Cast receiver/device; play the selected track | Optional, user initiated |

### Important distinctions

- The recognition implementation does **not** intentionally send the raw microphone/internal-playback sample. It builds a fingerprint locally and sends the signature payload. The exact Google category for a derived audio fingerprint needs a deliberate policy decision; do not claim raw audio upload.
- Local music files, local playlists, playback history, settings, cached artwork, and crash reports are processed/stored locally unless a separate optional integration sends a limited portion of the information elsewhere.
- The published privacy policy v1.2 is consistent with the broad flows above, but final declarations must match the exact Play build, not the direct APK.

## Security / encryption finding

External default endpoints use HTTPS, but the source contains two exceptions that prevent a blanket “all user data is encrypted in transit” declaration without further review:

1. `CastStreamServer.kt` constructs a local receiver URL using `http://` and serves the selected audio stream over the local network.
2. `ExtraScrobblers.kt` accepts a user-supplied server address with an explicit scheme. `normalizeServer` validates the URL but does not require HTTPS, so a user can configure an HTTP endpoint and send a token/listening metadata without TLS.

**Conservative current answer:** do not select “Yes” for “Is all user data collected by your app encrypted in transit?” until the Cast transfer is classified under Google's guidance and custom server behavior is reviewed or restricted. A “Yes” answer would not be supported by the source as it currently stands.

Relevant source:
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
- Verify exactly which optional providers and controls remain visible in the final Play AAB.
- Check whether ListenBrainz / Libre.fm custom servers are exposed to Play users and whether HTTP must be blocked.
- Confirm deletion expectations for third-party service data.
- Review every SDK's privacy/data disclosures and the final merged manifest.
- Complete all five Data Safety steps and review the preview in Play Console before attesting.

**Do not import guesses or submit this document as a completed Data Safety form.** The draft intentionally separates local-only processing from data sent to external services and flags the unresolved security/category decisions.
