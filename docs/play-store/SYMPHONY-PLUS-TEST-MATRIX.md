# SYMPHONY Plus — release test matrix

**Scope:** Play Store distribution only.  
**Owner decision:** No Premium features are approved yet. Do not enable new purchases until the owner supplies the benefit list and explicitly enables the sales flag. These tests validate billing infrastructure; they do not select subscription benefits.

## A. Build-channel isolation

| Test | Standard GitHub APK | Play Store candidate | Expected |
| --- | --- | --- | --- |
| About & System Desktop entry | Inspect | Inspect | Visible only in GitHub APK |
| Profile membership section | Inspect | Inspect | Visible only in Play Store build |
| BillingClient runtime dependency | Resolve runtime classpath | Resolve runtime classpath | Absent from GitHub APK; present only in Play Store |
| Billing permission | Inspect merged manifest | Inspect merged manifest | Absent from GitHub APK; present only if Play Billing contributes it |
| Billing verifier URL | Inspect BuildConfig | Inspect BuildConfig | Empty in GitHub APK; Play-only value |
| Purchase launch flag | Inspect BuildConfig | Inspect BuildConfig | False in GitHub APK; false in Play Store by default |
| Ads SDKs / Advertising ID | Inspect dependency graph and manifest | Inspect dependency graph and manifest | No ad SDK, no AD_ID permission and no ad UI |

## B. Catalog and account

- [ ] Play Console contains one subscription product: `symphony_plus`.
- [ ] It has only the owner-approved auto-renewing `monthly` and `annual` base plans.
- [ ] India reference pricing is ₹49/month and ₹399/year; review every other enabled country/region price.
- [ ] App shows the formatted price and billing period returned by Google Play, not a hard-coded price.
- [ ] A missing product/base plan produces a safe “plans unavailable” state.
- [ ] A Firebase-signed-out user cannot start a purchase.
- [ ] A profile account switch clears the previous account's displayed entitlement before refreshing.
- [ ] A purchase whose obfuscated account identifier does not match the signed-in Firebase UID is rejected.
- [ ] Core local playback, queue, local library, and basic player controls work without sign-in or subscription.

## C. Purchase and lifecycle (Play license testers only)

- [ ] New purchase launch is disabled until owner-approved benefits, Play Console configuration and production backend are ready.
- [x] The Play Store checkout button requires both the Play-only build approval flag and the backend `purchasesEnabled` response.
- [ ] With server sales disabled, a first-time/unlinked purchase token receives a safe 403 response even if the UI is bypassed.
- [x] Backend account deletion endpoint requires recent Firebase authentication and deletes Firebase Auth plus server-side billing records.
- [x] Server-side deletion uses a hashed-UID tombstone to block late billing/RTDN writes and is retryable while the deletion is in progress.
- [x] In-app Delete account confirmation UI calls the recent-authenticated endpoint; an expired session is told to sign out and sign in again.
- [ ] Manually validate in-app deletion for email/password, Google and Facebook accounts on a real device.
- [x] Public account-deletion request page and server email-confirmation endpoints are implemented in the feature branch.
- [ ] Configure Resend API key, verified sender, public account-deletion page URL and exact Pages CORS origin. Until configured, the external request route returns 503 and the in-app delete control stays disabled without the shared HTTPS account API URL.
- [ ] Deploy GitHub Pages and verify request-email, 24-hour one-time confirmation and account deletion end-to-end.
- [ ] Firestore TTL is enabled for `accountDeletionTombstones.expiresAt` (90-day tombstone retention) and `accountDeletionRequests.expiresAt` (24-hour confirmation-token expiry).
- [ ] Account deletion removes the Firebase Auth identity and server-side billing records without exposing Firestore billing collections to the client.
- [ ] The external account-deletion request URL is published in the Play Store listing.
- [ ] The user is told that deleting the SYMPHONY account does not cancel a Google Play subscription; Play cancellation/management instructions are provided.
- [ ] The privacy policy accurately discloses Firebase Authentication, subscription verification data, Google Play payment processing, retention and account deletion.
- [ ] With server sales disabled, only a purchase token already linked to the same Firebase UID can be restored/refreshed; another UID is rejected.
- [ ] Monthly purchase completes with the expected localized Google Play price and correct base plan ID.
- [ ] Annual purchase completes with the expected localized Google Play price and correct base plan ID.
- [ ] User cancels the checkout flow; no entitlement is granted and no false success message appears.
- [ ] Repeated callbacks / retries for the same purchase token are idempotent.
- [ ] Server checks the package name, product ID, allowed base plan, auto-renewing plan type, purchase state and expiry with Google Play Developer API.
- [ ] The backend links the token only to the authenticated Firebase UID and never logs/stores the raw token.
- [ ] The backend persists the verified entitlement before acknowledgement and confirms the acknowledgement state.
- [ ] Acknowledgement retry succeeds after a temporary Google API outage.
- [ ] Cancellation before expiry retains access only until the verified expiry time.
- [ ] Grace-period state retains access only when Google reports it and the verified expiry remains in the future.
- [ ] Account-hold, paused, pending, expired, refunded and revoked states do not grant active access.
- [ ] A linked replacement purchase can replace its previous token; an unrelated active token cannot overwrite an entitlement.
- [ ] A stale cancellation/refund RTDN cannot deactivate a newer replacement token.
- [ ] Duplicate and out-of-order RTDN messages do not corrupt entitlement state.
- [ ] RTDN OIDC audience and service-account email are validated.

## D. Restore and management

- [ ] Restore queries owned Play subscriptions and re-verifies each eligible purchase server-side.
- [ ] Restore never grants access from a local preference or cached “active” flag alone.
- [ ] A valid existing subscription can be restored after reinstall.
- [ ] A user signed into a different Firebase UID cannot claim another account's purchase.
- [ ] Manage opens the official Google Play subscription management page for the current package/product.
- [ ] Restore and Manage remain available for existing subscribers when new purchase launch is owner-disabled.
- [ ] A refunded/revoked subscription loses access after verified reconciliation.

## E. Service failure and privacy

- [ ] With no HTTPS billing URL, new purchase launch is disabled.
- [ ] With billing service unavailable, local playback remains fully usable.
- [ ] With Play Billing unavailable, local playback remains fully usable and the UI offers a retry.
- [ ] Backend returns no-store responses and rate limits entitlement, verify and RTDN endpoints.
- [ ] Firestore client rules deny direct reads/writes to `playPurchaseTokens` and `symphonyEntitlements`.
- [ ] Merge the billing rules fragment into the existing project ruleset without replacing unrelated collection rules.
- [ ] Server credentials exist only in server secret storage, never in APK or repository.
- [ ] Privacy policy, Data Safety and account deletion flow match the deployed SDK/backend behaviour.
- [ ] No advertising SDK, ads UI or Advertising ID is present.

## F. Final release gates

- [ ] Android release regression suite passes.
- [ ] Standard GitHub APK, legacy APK and vivo APK signatures/checksums pass.
- [ ] Play Store APK and signed AAB build from the Play-only variant.
- [ ] Merged Play Store manifest and resolved dependency graph have been inspected.
- [ ] Play Store internal-testing installation, cold launch, profile and billing flows pass on a real device.
- [x] Backend CI uses Node 24 and the Docker image uses Node 24 to satisfy the resolved Firebase utility's declared engine requirement.
- [x] The live server startup and `/healthz` smoke test passes with generated test credentials.
- [ ] Backend is deployed to a reliable HTTPS host with Firestore, restricted service accounts, RTDN and monitoring.
- [ ] The project owner approves the actual Premium benefit list and explicitly enables new sales.
- [ ] Only after the above gates pass may the Play Store candidate be promoted for review.

**No ads. No Billing in the normal GitHub APK. No Desktop download entry in the Play Store build. No Premium feature gates without explicit owner approval.**
