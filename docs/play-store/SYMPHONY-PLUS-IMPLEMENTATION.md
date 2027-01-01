# SYMPHONY Plus — Play Store-only implementation plan

**Status:** Billing and account-deletion code is implemented on draft PR #68; Android CI validation is in progress. This is not production-ready.  
**Branch:** `feature/symphony-plus-playstore-only`  
**Base:** `release/v3.6.0-complete-quality-candidate` at `13c903e6075116fb23b02612bdf718206cec6ce6` (PR #60; still a draft at the time this branch was created).  
**Distribution scope:** Google Play `playStore` build only.  
**Explicit exclusions:** Standard GitHub APKs, `release`, `rawRelease`, Android 7 legacy, vivo Origin package, and SYMPHONY Desktop.

This document records the implementation and remaining launch gates. Billing client/server and account-deletion code are present on the isolated draft branch; Play Console products, production service configuration, live subscription tests and publication are not complete. The Premium feature list remains intentionally undecided and must be approved by the project owner before any feature gates are added.

## 1. Product decision

- SYMPHONY has **no advertising**: no banner, interstitial, rewarded-video, or other ad-supported monetization.
- SYMPHONY Plus is funded by Google Play subscriptions only.
- India reference pricing:
  - Monthly: **₹49 / month**.
  - Annual: **₹399 / year**.
- Proposed Google Play subscription product ID: `symphony_plus`.
- Proposed base-plan IDs: `monthly` and `annual`.
- Configure these as auto-renewing subscriptions only after the exact renewal, cancellation, tax, grace-period and account-hold settings are reviewed in Play Console.
- Use Google Play's localized product price and currency at runtime. ₹49 and ₹399 are the India reference prices, not hard-coded worldwide prices.
- Keep core local playback, local library access, queue and essential player controls available to free users. Do not put existing basic playback behind a paywall.
- **Do not decide, advertise, or gate any specific feature as Premium in this implementation.** Smruti will choose the exact subscription benefits separately. Build the subscription purchase, verification, entitlement, restore, renewal and cancellation foundation so that feature entitlements can be configured later without another billing rewrite. Until the owner-approved feature list exists, do not place existing features behind a paywall. The Play Store build must default new purchases off, and the backend must independently reject new/unlinked purchase tokens until the owner enables sales. Restore of an already-linked purchase for the same Firebase UID remains permitted. Keep new purchase launch disabled by default until Smruti has approved the benefits; restore and manage flows for an existing purchase must remain available.

## 2. Hard distribution boundary — do not leak billing into GitHub APKs

The existing Android Gradle configuration already defines a separate `playStore` build type and sets `BuildConfig.PLAY_STORE_DISTRIBUTION=true` there. Standard `release` builds set it to false.

Implementation must preserve and strengthen that boundary:

1. Add Google Play Billing only through the build-type-specific `playStoreImplementation` configuration. Never add it as global `implementation`, `api`, or a dependency of a shared module.
2. Put BillingClient-dependent source in the `playStore` variant source set (for example, `app/src/playStore/`). Shared/main-source code may depend only on a small billing-neutral contract; it must not import BillingClient classes.
3. Keep the current profile screen and replace its Membership & billing placeholder with a working SYMPHONY Plus entry point only when `BuildConfig.PLAY_STORE_DISTRIBUTION` is true.
4. In standard GitHub APK variants, hide the membership card and all purchase/restore/manage-subscription entry points. Do not show a dead placeholder, subscription pricing or a paywall.
5. The standard release, rawRelease, legacy and vivo variants must not package BillingClient classes or request `com.android.vending.BILLING`.
6. The Play Store merged manifest must contain only the billing declarations that the selected Google Play Billing Library contributes and needs. No advertising SDK or Advertising ID permission is to be introduced.
7. Do not add Play Billing to the Windows Desktop companion.

**Mandatory CI boundary tests:** inspect the merged manifests and dependency graphs for every distributable variant. Fail CI if the GitHub APK variants contain BillingClient, the Play Billing dependency, or `com.android.vending.BILLING`. Fail the Play Store candidate if its Billing dependency or required manifest metadata is missing.

## 3. Android client architecture

Keep the current Kotlin + Jetpack Compose + Hilt architecture. Do not add a second profile page.

Suggested package boundary (final names may follow the repository's existing package conventions):

- Billing-neutral domain contract in shared source: subscription state, entitlement snapshot and use cases, with no Google Play SDK types.
- Play Store-only data implementation: BillingClient connection lifecycle, subscription product/base-plan query, purchase launch, purchase updates, owned-purchase query and Play Store subscription-management deep link.
- Play Store-only UI integration: update the existing Profile > Membership & billing section; show plan choices, localized price/period, trial/renewal terms if configured, purchase state, restore, manage subscription, errors and retry.
- Existing free playback and player services must not depend on billing availability. A disconnected Play Billing service must never stop local playback.

Use the current supported Google Play Billing Library release selected at implementation time. The current researched baseline is **9.2.1** (released 8 December 2026); re-check Google's release/deprecation page before implementation and before each Play upload.

Do not hard-code displayed prices. Query product details/base plans and render the localized formatted price returned by Play Billing.

## 4. Secure purchase verification and entitlement source of truth

A successful client callback is not proof of entitlement.

- Send the purchase token, product/base-plan identifiers and authenticated account context to a secure backend over TLS.
- Verify the purchase server-side with the Google Play Developer API (subscription state and line items), package name and expected product/base-plan IDs.
- Store a durable, idempotent purchase record keyed by a safe token representation and linked to the verified account. Do not use email text or order ID as the only purchase key.
- Grant Premium only after the backend confirms a valid active entitlement. A purchase in `PENDING` state must not unlock Premium.
- Acknowledge each new subscription purchase token only after successful verification and entitlement grant. Prefer server-side acknowledgement; otherwise implement a robust client fallback and monitor the acknowledgement window.
- Process Real-time Developer Notifications (RTDN) through Cloud Pub/Sub. Treat a notification as a signal to re-query the Google Play Developer API; it is not the complete subscription state.
- Handle renewals, grace period, account hold, pause if enabled, cancellation, expiration, refund, chargeback/revocation, resubscribe and plan changes. A cancellation that remains in its paid period retains access until the verified expiry.
- Make webhook processing idempotent and safe under duplicate/out-of-order events. Reconcile entitlement state on app start, profile open and restore.
- Never place a Google service-account credential or private key in the APK, public repository, or client configuration.
- Do not assume the existing Jam backend is a suitable billing backend. Reuse it only after a separate authentication, data-isolation, availability, secret-management and operational-security review; otherwise use a small dedicated service.

### Account and restore rules

- Google Play account ownership is the primary purchase recovery mechanism through the Play Billing owned-purchases query.
- Where a SYMPHONY/Firebase account is signed in, associate the verified Play purchase with that stable UID on the backend.
- Do not require sign-in for free local playback.
- Define and test account-switch and duplicate-link behaviour before enabling account linking. Never silently move a subscription between unrelated accounts.
- Restore must refresh the Play purchase state and backend entitlement; it must not blindly set Premium to true from a local preference.

## 5. Membership UX

Reuse the existing Profile screen and its Membership & billing section. The next Google Play update is the priority target for enabling the subscription flow, subject to the verification, Play Console and release gates below. The exact benefits included with SYMPHONY Plus are intentionally undecided and must be supplied by Smruti before any feature gate is enabled.

Required states:
- Free plan with monthly and annual choices; no specific premium-feature list is shown until owner-approved.
- Purchase in progress and pending payment.
- Active Plus membership with plan, renewal/expiry information and manage-subscription action.
- Cancelled-but-still-active membership.
- Expired, refunded or revoked membership.
- Billing unavailable, network failure and verification pending/error.
- Restore result and account mismatch guidance.

The UI must clearly disclose that subscriptions renew automatically when configured as auto-renewing, the billing period, localized price, and where to cancel. Do not claim a purchase succeeded until server verification confirms entitlement.

## 6. Backend and operational tasks

- Create a dedicated subscription-verification API and persistent entitlement store.
- Configure least-privilege Google Play Developer API access and Pub/Sub RTDN.
- Validate package name, product ID, base-plan ID, purchase token, purchase state and subscription line-item expiry.
- Add idempotency keys, audit events, safe logs (never log raw purchase tokens), retry policy and reconciliation.
- Add an owner-only operational view or secure query for active subscribers, renewals, cancellations, refunds, country, gross receipts and estimated net receipts.
- Keep customer PII and purchase data to the minimum required; update privacy policy and account deletion handling.
- Do not grant access solely from cached local state after a refund/revocation. Provide a sensible short offline grace policy only if it cannot outlive a confirmed revoked/expired state.

## 7. Play Console configuration

- Create subscription product `symphony_plus`.
- Create auto-renewing base plans `monthly` and `annual`.
- Configure India prices at ₹49 and ₹399 respectively; set and review country/region prices in Play Console for all other enabled markets.
- Review local tax, payment and subscription disclosures, grace period, account hold and cancellation settings.
- Add license testers and configure RTDN Pub/Sub.
- Keep the Play Store listing, screenshots and privacy policy accurate. No advertising declaration or SDK should imply ad-supported monetization.
- Confirm applicable Google Play billing, subscription, privacy, music/IP and third-party service requirements before production rollout.

## 7A. Account deletion and privacy launch gate

Firebase Authentication supports email/password, Google and Facebook identities. Sign-out is not account deletion. The code-level implementation below is now present in draft PR #68; the remaining deployment and real-device checks are mandatory before enabling new sales or submitting the Play Store build.

**Implemented in the candidate branch**
- [x] In-app Delete account confirmation UI is available for signed-in Firebase accounts. It explains that a recent sign-in is required; the server rejects stale sessions, after which the user must sign out and sign in again.
- [x] Authenticated `DELETE /v1/account/me` deletes the Firebase Authentication identity, the account's purchase-token hash records and entitlement through the server. Firestore billing collections are never exposed to clients.
- [x] The server creates a SHA-256 UID tombstone to stop late purchase/RTDN events recreating billing records. The tombstone is designed for 90-day retention and deletion is retryable while in progress.
- [x] A public email-request endpoint and `docs/play-store/account-deletion.html` page implement one-time email confirmation. Tokens are random, stored only by SHA-256 hash, single-use and expire after 24 hours; responses do not reveal whether an account exists.
- [x] Deletion warns that Google Play subscriptions are not cancelled automatically and provides the official subscription-management route.
- [x] Privacy-policy v1.3 draft discloses Firebase account identity, subscription verification data, Resend email delivery and retention/deletion behaviour.

**Still required before Play Store launch**
- [ ] Configure `SYMPHONY_ACCOUNT_API_URL` as the repository Actions variable and deploy the account/billing service to a reliable HTTPS host.
- [ ] Configure Resend `ACCOUNT_DELETION_EMAIL_API_KEY`, verified `ACCOUNT_DELETION_EMAIL_FROM`, public `ACCOUNT_DELETION_WEB_URL` and exact HTTPS `ACCOUNT_DELETION_ALLOWED_ORIGIN`.
- [ ] Merge all four rules from `billing-server/firestore.rules` into the existing Firebase ruleset without replacing unrelated rules.
- [ ] Enable Firestore TTL for `accountDeletionRequests.expiresAt` (24 hours) and `accountDeletionTombstones.expiresAt` (90 days).
- [ ] Deploy GitHub Pages, verify the request/confirmation flow end-to-end, and publish the external deletion URL in the Play Console account-deletion field.
- [ ] Publish the privacy policy only after the service and deletion page are live and verified.
- [ ] Validate deletion on a real device with email/password, Google and Facebook accounts, including active, cancelled, expired and no-subscription cases.
- [ ] Confirm that account deletion does not cancel Google Play billing and that the in-app warning and external page both explain how to cancel separately.

Follow Google's [app account-deletion requirements](https://support.google.com/googleplay/android-developer/answer/13327111): both an in-app deletion path and a functional external web request resource are required, and associated user data must be deleted.

Do not enable `SYMPHONY_PLUS_PURCHASES_ENABLED` while any mandatory launch gate above is incomplete.

## 8. Test and release gates

### P0 — Distribution safety and foundation
- [x] Confirm v3.6.0 candidate base and keep it isolated from `main`.
- [x] Add Billing library only to `playStoreImplementation`; add CI dependency/manifest isolation tests.
- [x] Add the billing-neutral membership contract and Play Store implementation.
- [x] Create secure server verification and Firestore entitlement persistence.
- [x] Keep standard GitHub, rawRelease, legacy, vivo and Desktop variants free of billing code and UI.
### P1 — Purchase lifecycle
- [x] Query and display actual localized monthly/annual offers from Google Play.
- [x] Launch purchases and process purchase updates in the Play Store source set.
- [x] Verify Play purchases server-side before granting entitlements.
- [x] Acknowledge eligible new purchase tokens.
- [x] Implement owned-purchase restore and Play subscription management.
- [x] Add RTDN handling and subscription-state reconciliation.
- [x] Implement server-derived entitlement plumbing while leaving Premium feature gates disabled until Smruti approves the exact SYMPHONY Plus benefits.
- [x] Require both the Play-only build flag and backend sales flag before checkout; refresh backend approval on app resume and immediately before opening Google Play.

### P2 — Validation and rollout
- [ ] Test monthly and annual purchases with Play license testers.
- [ ] Test pending, approved, cancelled, renewal, grace period, account hold, expiry, refund/revocation, plan change and reinstall/restore.
- [ ] Test sign-out, sign-in to another account, network loss and backend outage.
- [ ] Complete the final v3.6.0 CI run for all APK/AAB variants and inspect actual dependency graphs and merged manifests. Previous candidate runs built the variants, but the run containing the latest checkout-time sales guard is still validating.
- [ ] Confirm normal GitHub APKs contain no BillingClient classes, billing permission, paywall or price UI.
- [ ] Confirm only the Play Store AAB contains the subscription purchase path.
- [ ] Run release minification/R8 tests and install the Play Store candidate from an Internal Testing track.
- [ ] Do not promote until purchase, restoration and revocation flows have passed end-to-end.

## 9. Revenue reporting

Track monthly recurring revenue separately from cash received:

- Monthly subscribers × ₹49 gives the India monthly-plan gross monthly run rate.
- Annual subscribers contribute ₹399 cash at renewal/purchase, equivalent to ₹33.25 per month over a 12-month period for an MRR-style comparison.
- All figures are gross before Google Play fees, applicable taxes, refunds and operating costs. Do not present gross receipts as profit.

## 10. Official technical references

- [Google Play Billing integration guide](https://developer.android.com/google/play/billing/integrate)
- [Google Play Billing release notes](https://developer.android.com/google/play/billing/release-notes)
- [Google Play Billing version deprecation timeline](https://developer.android.com/google/play/billing/deprecation-faq)
- [Subscription lifecycle and pending transactions](https://developer.android.com/google/play/billing/subscriptions)
- [Real-time developer notifications](https://developer.android.com/google/play/billing/rtdn-reference)

---

**Safety rule:** This feature branch is not a release branch. Do not merge into `main`, do not change the normal GitHub APK, and do not publish subscriptions until implementation, backend verification, Play Console configuration and the variant-isolation tests are complete. Do not invent subscription benefits or gate any feature until Smruti explicitly approves the feature list.
