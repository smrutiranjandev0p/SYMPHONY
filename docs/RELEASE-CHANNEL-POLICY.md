# SYMPHONY distribution-channel policy

**Owner decision recorded:** 1 January 2027  
**Applies to:** Android GitHub APKs, Google Play builds and SYMPHONY Desktop.

SYMPHONY's GitHub APK and Google Play build are intentionally different distribution products. Do not assume feature parity or copy every screen/permission/dependency between them.

## Channel matrix

| Capability | Standard GitHub APK | Google Play build | Windows Desktop |
| --- | --- | --- | --- |
| Core music player and free local playback | Yes | Yes | Desktop implementation |
| Desktop download entry on About & System | **Yes — next GitHub APK version** | **No — remove completely in the next Play Store update** | N/A |
| Desktop download destination | Official SYMPHONY Desktop GitHub Release page with current EXE/MSI installers and checksums; never a temporary Actions artifact | No entry point | Publish separately as a versioned Desktop preview/release |
| SYMPHONY Plus subscription UI and purchase flow | **No** | **Yes — target the next Play Store update** | **No** |
| Google Play Billing dependency / permission | **No** | **Yes, only as required by Play Billing** | **No** |
| Ads | No | No | No |
| Premium feature selection | Not applicable | **Owner will decide later; do not invent or gate benefits** | Not applicable |

## Standard GitHub APK — next version

- Keep the About & System **Download Desktop App** entry.
- Turn it into a real, tested download action. It must open the official Desktop release/download page and offer a compatible Windows installer (EXE/MSI), release notes and SHA-256 checksums.
- Do not send users to an expiring GitHub Actions artifact URL. Publish a separate, versioned Desktop release or preview first, then point the Android action to its stable release page.
- Keep the normal GitHub APK free of Google Play Billing SDK classes, billing permissions, subscription UI, paywalls and purchase/restore flows.
- Keep the normal release, rawRelease, Android 7 legacy and vivo builds aligned with this policy unless the owner explicitly changes it.

## Google Play build — next update

- Remove the entire **Download Desktop App** card/button/entry from the Play Store About & System UI. It must not remain as a disabled placeholder or a hidden clickable element.
- Enable SYMPHONY Plus subscription purchase, restore, account entitlement and subscription-management flows only in the Play Store distribution variant.
- Use the existing `playStore` build type and `PLAY_STORE_DISTRIBUTION` boundary. Billing must not become a global Android dependency.
- No ads and no advertising monetization.
- The exact benefits included in SYMPHONY Plus are intentionally undecided. Do not select, label, describe, or enforce any premium-feature gates until Smruti provides the approved list. Keep new purchase launch disabled by default until the approved benefits are implemented; restore and manage for an existing purchase must remain available.
- Do not block free local playback or basic library/player functionality as part of subscription setup.
- The next Play Store update is not ready to submit until purchase verification, renewal/cancellation/refund/expiry handling, restore, account linking, privacy disclosures and variant-isolation tests have passed.

## Desktop release policy

- Desktop remains a separately versioned Windows product and is not merged into the Android APK release as an Android module feature.
- Finish the Desktop v3.6 parity work, Windows CI, installer validation, playback/Jam testing and real Windows 10/11 testing before announcing it as ready.
- Publish a versioned Desktop preview/release with EXE and MSI, release notes, known limitations, licence notices and checksums.
- Only after an actual release exists should the GitHub APK's Desktop download action be considered complete.

## Required CI / review checks

1. Standard GitHub APK variants: no BillingClient classes, no Play Billing dependency, no `com.android.vending.BILLING` permission, and no subscription entry points.
2. Play Store AAB: no Desktop download UI or click action; subscription path present; no advertising SDK/ID usage added.
3. About & System UI must be checked in both distribution variants, not just a shared source screenshot.
4. Inspect merged manifests and resolved dependency graphs for every distributable variant.
5. Run install and smoke tests on the exact APK/AAB artifacts intended for release.
6. Do not claim the Desktop download action is live until the official Desktop release page has installers that can actually be downloaded.

## Work sequencing

**Priority 1 — next Google Play update:** finish SYMPHONY Plus billing and secure server-side verification; remove Desktop download entry from the Play Store variant; validate the Play Store build independently.

**Priority 2 — next standard GitHub APK:** complete the Desktop Windows release candidate and make the existing About & System Desktop download entry lead to the real, published installers. No subscription functionality in the GitHub APK.

These are separate deliverables. A shared Android source file may be used only where distribution-specific code is guarded and tested; use variant source sets/build configuration where needed to guarantee the split.
