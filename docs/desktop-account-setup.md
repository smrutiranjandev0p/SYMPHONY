# SYMPHONY Desktop — Firebase account and cloud setup

This guide configures the optional Windows Desktop email/password account and explicit settings backup/restore. It is separate from Android Firebase setup.

## 1. Firebase project

1. Open Firebase Console and select the same SYMPHONY Firebase project used by Android.
2. In Authentication → Sign-in method, enable Email/Password.
3. In Authentication → Templates, configure email verification and password-reset templates and sender details.
4. Create/enable the Cloud Firestore database in production mode.
5. Copy the Firebase project's Web API key and Project ID. The Web API key identifies the Firebase project; it is not a user password or refresh token.

The current Windows Desktop implementation supports email/password sign-up, verification email, verified sign-in, password-reset request, secure token refresh/restore, explicit Firestore upload and explicit Firestore restore. Google and Facebook desktop OAuth flows are not enabled yet.

## 2. Configure the Windows Desktop build

Create a local .env file in the repository root (it is ignored by Git) or ~/.symphony/desktop.properties and add:

~~~properties
SYMPHONY_FIREBASE_API_KEY=your_firebase_web_api_key
SYMPHONY_FIREBASE_PROJECT_ID=your_firebase_project_id
~~~

Do not commit .env, Firebase service-account JSON, OAuth client secrets, passwords, ID tokens or refresh tokens.

The public Firebase Web API key is used by Firebase Identity Toolkit. Do not substitute a service-account key or Admin SDK credential in a desktop client.

## 3. Firestore security rules

The Desktop client stores one document at:

users/{uid}/desktopState

Use rules that restrict every read/write to the authenticated owner. Add this match inside your existing Firestore ruleset; do not replace unrelated rules without reviewing them:

~~~text
match /users/{userId}/desktopState {
  allow read, write: if request.auth != null && request.auth.uid == userId;
}
~~~

Keep broader parent rules restrictive. A permissive parent allow read, write: if true would override this protection.

## 4. What cloud sync contains

The user explicitly presses Upload to cloud or Restore from cloud. The Desktop preview does not silently perform last-write-wins syncing.

The portable snapshot includes local profile fields, Jam connection preferences, Flow/appearance settings, equalizer and playback preferences, recent-track metadata, favorites, play counters and library file references. It does not upload audio files, OAuth refresh tokens, passwords or local avatar images. Absolute Windows library paths may differ between PCs and must be re-linked after restore.

Cloud restore replaces the corresponding local preferences after the user explicitly starts it. Keep an offline .symphony-backup file before restoring if you need a rollback point.

## 5. Windows security boundary

Firebase refresh-token sessions are stored under the current Windows user's roaming application data using Windows DPAPI (CryptProtectData). The app intentionally refuses a plaintext fallback when DPAPI is unavailable. Portable backups never include the DPAPI session file.

DPAPI protects secrets at rest for the current Windows user profile; it does not protect against malware running as that same user, nor does it replace Firebase security rules.

## 6. Validation checklist

- [ ] Configure Firebase Web API key and project ID locally.
- [ ] Verify email/password sign-up delivers the verification email.
- [ ] Verify an unverified account cannot sign in.
- [ ] Verify the email/password sign-in succeeds after verification.
- [ ] Restart Desktop and verify DPAPI token restore/refresh.
- [ ] Verify password-reset email delivery.
- [ ] Apply owner-only Firestore rules.
- [ ] Upload settings and verify the document is under the signed-in user's UID.
- [ ] Sign in as a different user and verify they cannot read/write the first user's document.
- [ ] Restore into a second Windows profile and confirm local media paths are re-linked rather than treated as uploaded audio.

This client code cannot prove your Firebase project configuration or Firestore rules until these steps are completed against the actual project.
