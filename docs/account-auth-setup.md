# SYMPHONY account authentication setup

This branch implements the Android client for first-party SYMPHONY authentication using Firebase Authentication.

## Included client flows

- Email/password account creation with email-verification email.
- Email/password sign-in; unverified email accounts are signed out and cannot pass the launch gate.
- Password-reset email.
- Google Sign-In through Android Credential Manager and Firebase Google credentials.
- Facebook Login through the Facebook Android SDK and Firebase Facebook credentials.
- Firebase auth-state restoration after app restart.
- Account identity in Settings → Your SYMPHONY → Profile & account, with sign-out.
- Existing YouTube Music, Spotify and Last.fm integrations remain separate provider connections.

The client can compile without Firebase configuration. In that state it reports that account services are not configured and does not pretend a sign-in succeeded.

## 1. Create and register the Firebase Android app

1. Open the [Firebase Console](https://console.firebase.google.com/) and create/select the SYMPHONY project.
2. Add an Android app with package name `com.symphony.app`.
3. Add the SHA-1 and SHA-256 certificate fingerprints used by your debug and release builds under the Android app settings. Google Sign-In will not work correctly until the signing fingerprints are registered.
4. In Authentication → Sign-in method, enable **Email/Password** and **Google**.
5. Download the updated `google-services.json` after enabling Google. It must contain the OAuth client information and the `default_web_client_id` resource used by Credential Manager.
6. Place it locally at `app/google-services.json`. This file is ignored by Git; never commit it.

### vivo Origin Island variant

The Vivo Origin Island release uses a separate Android application ID, `com.tencent.qqmusic`, but it must use the same SYMPHONY Firebase project. Register that package as its own Android app in Firebase and add the release signing certificate fingerprints below to **that Vivo app's SHA certificate fingerprints**:

- **SHA-1:** `C9:CB:A7:29:FA:19:FF:A8:A2:11:2E:D7:FF:35:52:DF:32:1D:DE:3A`
- **SHA-256:** `E0:19:03:AD:C2:15:8F:7B:23:A9:BA:EA:9B:6B:B3:4D:DC:FC:C7:84:8F:F1:5B:27:6F:F5:0C:0B:A5:8E:95:A8`

These fingerprints were read from the signed v3.1 release APK; the standard and Vivo release variants share the same Gradle release signing configuration. After adding them, download the updated `google-services.json`. Confirm the Vivo client entry includes an Android OAuth client (`client_type: 1`) for `com.tencent.qqmusic`, then re-encode the file and update `FIREBASE_GOOGLE_SERVICES_JSON_B64`.

## 2. Configure Facebook Login

1. Create/select the SYMPHONY app in [Meta for Developers](https://developers.facebook.com/).
2. Add the Facebook Login product and configure its Android package name as `com.symphony.app`.
3. Add the app's Android key hashes for the debug/release signing certificates.
4. In Firebase Console → Authentication → Sign-in method → Facebook, enable the provider.
5. Enter the Meta **App ID** and **App Secret** into the Firebase Facebook provider configuration. Keep the App Secret in Firebase Console only; never put it in Android resources, the Git repository or a client-side environment variable.
6. Copy the Firebase OAuth redirect URI shown in the Firebase Facebook provider panel (format: `https://<project-id>.firebaseapp.com/__/auth/handler`) into the Valid OAuth Redirect URIs in the Meta Facebook Login settings.
7. Obtain the Facebook **Client Token** from the Meta app settings.

## 3. Configure local builds

Keep `app/google-services.json` in the ignored local app directory.

Provide the Facebook values to Gradle using environment variables or your local ignored `.env` file:

```properties
FACEBOOK_APP_ID=your_meta_app_id
FACEBOOK_CLIENT_TOKEN=your_meta_client_token
```

The app Gradle script creates the Facebook resources from these values. Do not commit real credentials.

## 4. Configure GitHub Actions

Add these repository Actions secrets:

| Secret | Value |
|---|---|
| `FIREBASE_GOOGLE_SERVICES_JSON_B64` | Base64-encoded contents of the Firebase `google-services.json` file |
| `FACEBOOK_APP_ID` | Meta app ID |
| `FACEBOOK_CLIENT_TOKEN` | Meta client token |

Encode the JSON file before adding the secret:

```bash
base64 -w 0 app/google-services.json
```

PowerShell alternative:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("app/google-services.json"))
```

The Android build workflows decode this secret into the ignored `app/google-services.json` path before Gradle runs. When the secret is absent, CI still builds, but Firebase authentication remains unconfigured in the app.

**Never create a GitHub secret for, or expose, the Facebook App Secret in the mobile app.** It belongs only in Firebase Console's Facebook provider configuration.

## 5. Verify before enabling public sign-up

- Test email registration, email delivery, verification, sign-in and password reset.
- Test Google sign-in with both a debug and release-signed app.
- Test Facebook sign-in with a tester account and the Meta app in the correct development/live mode.
- Test sign-out and relaunch to confirm the Firebase session is restored.
- Review Firebase Authentication usage, email templates, authorized domains and account deletion policy before public launch.

## Current scope boundary

Firebase Authentication stores the identity and provider session. The profile screen currently stores editable custom profile fields and selected local avatar URI on the device, while it reads the signed-in Firebase identity and updates the Firebase display name. A cloud profile document, remote avatar storage, server-side subscription entitlements and Google Play Billing are not implemented by this auth client yet; they should be separate steps with Firebase security rules and trusted purchase verification.
