# SYMPHONY Billing Server

A separate backend for Google Play subscription verification, entitlement state and SYMPHONY account deletion. It is intentionally isolated from the Jam server and the Android APK build.

## Runtime

- Node.js 24.12+
- Express 5
- Firebase Admin SDK for Firebase ID-token verification and Cloud Firestore persistence
- Google Play Developer API for subscription verification and acknowledgement

The service does not grant entitlements from client claims or local preferences. The app sends a purchase token over HTTPS; the server verifies it with Google Play, binds it to the authenticated Firebase UID, acknowledges it when needed, and only then records an active entitlement.

The API applies per-IP limits to entitlement reads, purchase verification and Pub/Sub delivery. The in-process limiter is a first-line abuse control, not a substitute for provider-level edge protection or a shared distributed rate-limit store when running multiple instances. The trusted proxy hop count must match the selected host; the default of one is set for the current Render deployment topology.

## Endpoints

| Method | Path | Authentication | Purpose |
| --- | --- | --- | --- |
| GET | /healthz | None | Liveness |
| GET | /v1/entitlements/me | Firebase ID token | Read the authenticated user's entitlement |
| POST | /v1/subscriptions/verify | Firebase ID token | Verify a purchase token and acknowledge a valid subscription |
| POST | /v1/notifications/play | Google Pub/Sub OIDC token | Re-fetch subscription state after RTDN |
| DELETE | /v1/account/me | Recent Firebase ID token | Delete the authenticated account and server-side billing records |
| POST | /v1/account/deletion-requests | None (rate-limited) | Send a one-time email confirmation link without revealing whether an account exists |
| POST | /v1/account/deletion-confirmations | One-time email token | Confirm external account deletion |

## Required environment variables

- `PORT` — service port (defaults to 10000)
- `FIREBASE_PROJECT_ID` — Firebase project ID already used by SYMPHONY Authentication
- `FIREBASE_SERVICE_ACCOUNT_JSON` — JSON for a server-side Firebase service account with Firebase Auth token verification and Firestore access
- `PLAY_API_SERVICE_ACCOUNT_JSON` — JSON for a service account granted the required Google Play Developer API access for this app
- `ANDROID_PACKAGE_NAME` — must be `com.symphony.app`
- `PLAY_SUBSCRIPTION_PRODUCT_ID` — must match the Play Console product ID; currently specified as `symphony_plus`
- `PLAY_ALLOWED_BASE_PLAN_IDS` — comma-separated allowed plan IDs; currently `monthly,annual`
- `SYMPHONY_PLUS_PURCHASES_ENABLED` — must remain `false` until Smruti has approved the Plus benefits and confirmed the launch gate; defaults to false
- `RTDN_AUDIENCE` — exact audience configured for authenticated Pub/Sub push delivery
- `RTDN_SERVICE_ACCOUNT_EMAIL` — exact Pub/Sub push service-account email expected in the verified OIDC token
- `TRUST_PROXY_HOPS` — number of trusted reverse-proxy hops; defaults to `1` for Render
- `ACCOUNT_DELETION_EMAIL_API_KEY` — Resend API key for external deletion email delivery
- `ACCOUNT_DELETION_EMAIL_FROM` — verified Resend sender identity/domain
- `ACCOUNT_DELETION_WEB_URL` — public HTTPS account-deletion page URL (no query string)
- `ACCOUNT_DELETION_ALLOWED_ORIGIN` — exact public Pages origin allowed by CORS (scheme + host only; no wildcard)

The same service account may be used for Firebase and Play only when it has both sets of permissions. Separate credentials are recommended. Never put either service-account JSON in Git, the APK, or a public build log.

## Firestore security rules

`firestore.rules` is a **billing/account-deletion rules fragment**. Merge all four collection match blocks (`playPurchaseTokens`, `symphonyEntitlements`, `accountDeletionTombstones`, and `accountDeletionRequests`) into the Firebase project's existing deployed Firestore ruleset; do not blindly replace an existing ruleset with this fragment, because unmatched collections would become inaccessible. If the Firebase project is intentionally dedicated only to these four collections, the fragment can be deployed as the complete ruleset. All four collections are denied to direct client reads and writes. The verifier uses the Firebase Admin SDK and is authorized separately through IAM. Do not broaden the client rules to make the Android app read entitlement documents directly; the app must use the authenticated HTTPS endpoints.

## Account deletion

The authenticated endpoint `DELETE /v1/account/me` requires a Firebase ID token whose `auth_time` is no more than five minutes old. The server then:

1. Creates a tombstone document keyed by SHA-256 of the Firebase UID (never the raw UID).
2. Blocks new entitlement reads, purchase verification and concurrent RTDN writes for that account.
3. Deletes all `playPurchaseTokens` documents owned by the UID and its `symphonyEntitlements` document.
4. Deletes the Firebase Authentication user.
5. Marks the tombstone deleted and sets `expiresAt` to 90 days for Firestore TTL cleanup.

The Firebase Auth delete is intentionally last. If billing-record deletion fails, the Firebase identity remains available for a fresh, recent-auth retry. The process is idempotent while the tombstone is in `DELETING` state. Configure Firestore TTL on `accountDeletionTombstones.expiresAt` when deploying the rules.

## External account-deletion request page

The public request route is `POST /v1/account/deletion-requests` with a JSON body containing `email`. It returns the same 202 response whether an account exists or not, avoiding account enumeration. When a matching account exists, the server sends a one-time email confirmation link through Resend. The link expires after 24 hours and opens the public account-deletion page; that page submits the token to `POST /v1/account/deletion-confirmations`. The confirmation token is random, stored only as a SHA-256 hash, single-use and rate-limited. CORS allows only the configured `ACCOUNT_DELETION_ALLOWED_ORIGIN` to call the public endpoints; native Android requests do not depend on CORS.

Required optional environment variables:
- `ACCOUNT_DELETION_EMAIL_API_KEY` — Resend API key.
- `ACCOUNT_DELETION_EMAIL_FROM` — verified sender identity/domain configured in Resend.
- `ACCOUNT_DELETION_WEB_URL` — public HTTPS URL of the GitHub Pages account-deletion page, without a query string.
- `ACCOUNT_DELETION_ALLOWED_ORIGIN` — exact GitHub Pages HTTPS origin (scheme + host only) allowed to call the external deletion endpoints; no wildcard is used.

Until the Resend key, verified sender, public page URL and exact allowed origin are configured and the page is deployed, the external request route returns 503 and the Play Store deletion requirement remains incomplete. Merge the Firestore rules for `accountDeletionTombstones` and `accountDeletionRequests` into the project's existing ruleset, and configure TTL for `expiresAt` on both collections. Configure `SYMPHONY_ACCOUNT_API_URL` as a public repository Actions variable for Android builds and GitHub Pages; the server CORS origin must match the deployed Pages origin exactly.

Deleting a SYMPHONY account does **not** cancel a Google Play subscription. The endpoint returns the Google Play subscription-management URL and the app must clearly tell the user to cancel there to prevent future charges. Account deletion must remain unavailable in the Play Store release until the in-app flow and the external account-deletion request page are published and tested.

## Firestore records

- `playPurchaseTokens/{sha256(purchaseToken)}` stores the authenticated UID, validated product/base plan, current subscription state, expiry and acknowledgement state. The raw purchase token is not stored.
- `symphonyEntitlements/{uid}` stores the current server-derived entitlement snapshot.

A purchase token already linked to another UID is rejected. Firestore writes use transactions for token ownership checks. Raw purchase tokens are never logged.

## Local development

1. Create or select the Firebase project already used by SYMPHONY Authentication.
2. Enable Cloud Firestore and create its database.
3. Enable the Google Play Android Developer API and grant the Play service account the required access to the SYMPHONY app in Play Console.
4. Create `FIREBASE_SERVICE_ACCOUNT_JSON` and `PLAY_API_SERVICE_ACCOUNT_JSON` secrets outside the repository.
5. Configure the subscription product and base plans in Play Console before testing product queries.
6. Configure RTDN to send authenticated Pub/Sub push messages to `/v1/notifications/play`.

Then run:

```sh
npm install
npm test
npm start
```

## Deployment warning

Do not deploy the billing verifier on a sleeping/free service as the production purchase backend. Google requires initial subscription purchases to be acknowledged within three days. A backend that is unavailable for extended periods can leave valid purchases unacknowledged. Use an always-available or reliably autoscaling host, persistent Firestore storage, monitoring and alerting before enabling live purchases.

The existing SYMPHONY Jam service is not reused: it is a separate free beta service, has in-memory room state, and does not have the Firebase/Play credentials or purchase persistence required for billing.

## Rollout safety

- The Android client purchase buttons remain disabled unless `SYMPHONY_PLUS_PURCHASES_ENABLED=true` is explicitly configured for the Play Store variant and an HTTPS verifier URL is configured in `SYMPHONY_BILLING_API_URL`. The server independently rejects first-time purchase tokens while sales are disabled, but continues to verify an already-linked token for restore/refresh.
- The server grants access only for the configured product and allowed base plans in an entitled Google subscription state with a future expiry.
- Pending, on-hold, paused, expired, refunded or revoked subscriptions do not grant active entitlement.
- No Premium feature gates are implemented here. The project owner will select the Premium feature list separately.
