# SYMPHONY account authentication setup

This guide connects the first-party SYMPHONY account flow on the
`feature/account-profile-foundation` branch to a Firebase Authentication
project. The app code uses Firebase Authentication as the identity backend;
it does not use Last.fm, YouTube Music or Spotify sessions as SYMPHONY identity.

## What the app implements

- Email/password account creation.
- Email verification before password sign-in is accepted.
- Email/password sign-in and password-reset email.
- Google ID-token sign-in through Android Credential Manager.
- Facebook Login token exchange through Firebase Authentication.
- Persistent Firebase session state and account profile basics.
- A clear `NotConfigured` state when Firebase app configuration is missing.

The Firebase project and social provider apps must be configured before these
flows can authenticate real users. Do not replace the configuration checks
with mock-success behavior.

## 1. Create/configure the Firebase project

1. Open https://console.firebase.google.com/ and create or select the
   SYMPHONY project.
2. In Project settings → Your apps, add an Android app with package name
   `com.symphony.app`.
3. Add the signing certificate SHA-1 and SHA-256 fingerprints. For Play
   distribution, use the Play App Signing certificate from Play Console →
   App integrity; also add the upload/debug certificates used by your test
   builds where needed.
4. Download the generated `google-services.json` and put it at
   `app/google-services.json` for a local development build. This file is
   intentionally git-ignored.
5. In Firebase Authentication → Sign-in method, enable:
   - Email/Password.
   - Google (set the project support email).
   - Facebook (complete the steps in section 3).
6. In Authentication → Templates, review the email-verification and
   password-reset templates, sender name, support address and action links.

Google sign-in obtains the generated `default_web_client_id` resource from
`google-services.json`. Do not hard-code an OAuth client secret in the app.

## 2. Configure CI without committing credentials

The GitHub Actions workflows can materialize the ignored Firebase config
only for the build that needs it.

In GitHub → repository Settings → Secrets and variables → Actions, create:

| Secret | Value |
|---|---|
| `FIREBASE_GOOGLE_SERVICES_JSON_B64` | Base64 of the exact `google-services.json` file |
| `FACEBOOK_APP_ID` | Facebook app ID |
| `FACEBOOK_CLIENT_TOKEN` | Facebook client token |

On macOS/Linux, encode the config file without line wrapping:

```bash
base64 -w0 app/google-services.json
```

On macOS, where `-w` is unavailable:

```bash
base64 < app/google-services.json | tr -d '\\n'
```

Paste the output into the GitHub secret value. Do not commit the JSON file or
paste a Firebase Admin SDK service-account JSON into the Android app.

## 3. Configure Facebook Login

1. Create/select the SYMPHONY app at https://developers.facebook.com/.
2. Add the Facebook Login product and configure the Android package name
   `com.symphony.app`.
3. Add the Android key hashes for the debug/test signing key and the release
   signing key used for distribution.
4. In Firebase Authentication → Sign-in method → Facebook, enable the
   provider and enter the Facebook App ID and **App Secret**.
5. Copy the OAuth redirect URI shown by Firebase for this provider. Add that
   exact URI to Facebook Login → Valid OAuth Redirect URIs.
6. Save the Facebook App ID and Client Token as the two GitHub Actions secrets
   listed above.

The Facebook **App Secret must remain in Firebase Console**. It must never be
added to the Android app, Gradle properties, GitHub Actions secrets, or a
committed file. The mobile app only receives the App ID and Client Token; the
Facebook access token is exchanged with Firebase Authentication.

## 4. Build and test

1. Run the Android Debug APK workflow on
   `feature/account-profile-foundation`.
2. Confirm the workflow log says Firebase Android configuration was installed
   for the build (not that it is missing).
3. Install the resulting debug APK on a device with Google Play services.
4. Test account creation → email verification → password sign-in → password
   reset → sign-out → sign-in after app restart.
5. Test Google sign-in and Facebook sign-in with accounts allowed by the
   provider apps' development/test settings.
6. Confirm Settings → Your SYMPHONY → Profile & account displays the signed-in
   identity and that sign-out clears the Firebase session.
7. Keep this PR in Draft until the owner has tested the flows and approved
   merging.

## Known boundaries

- Firebase Authentication is the account identity backend. The current
  profile screen stores custom display/avatar fields locally; Firebase
  Authentication syncs identity basics (email, provider, display name and
  provider photo URL), not a user-uploaded avatar file.
- Subscription entitlements and Google Play Billing are not implemented by
  this auth work. They must be verified server-side before a Premium feature
  is unlocked.
- If Firebase config or provider setup is missing, the app must show an
  explicit setup error. A test build without Firebase config can still be
  used for guest/local playback testing, but it is not an account-auth build.
