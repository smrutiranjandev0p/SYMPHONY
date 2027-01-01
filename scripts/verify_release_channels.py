#!/usr/bin/env python3
"""Static guardrails for SYMPHONY's GitHub APK and Play Store release channels."""

from pathlib import Path
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def read(relative: str) -> str:
    path = ROOT / relative
    if not path.is_file():
        raise SystemExit(f"Required channel file is missing: {relative}")
    return path.read_text(encoding="utf-8")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"Release-channel check failed: {message}")


about = read("app/src/main/java/com/symphony/app/ui/settings/SettingsAboutSection.kt")
profile = read("app/src/main/java/com/symphony/app/ui/profile/ProfileScreen.kt")
account_repository = read("app/src/main/java/com/symphony/app/data/auth/SymphonyAccountRepository.kt")
build = read("app/build.gradle.kts")
billing_server = read("billing-server/src/server.js")
membership_contract = read("app/src/main/java/com/symphony/app/ui/profile/MembershipUiProvider.kt")
play_membership = read(
    "app/src/playStore/java/com/symphony/app/ui/profile/PlayStoreMembershipUiProvider.kt"
)
main_manifest = read("app/src/main/AndroidManifest.xml")
play_manifest = read("app/src/playStore/AndroidManifest.xml")

# The Desktop download action belongs to the normal GitHub APK only.
desktop_guard = "if (!com.symphony.app.BuildConfig.PLAY_STORE_DISTRIBUTION)"
desktop_link = "https://github.com/smrutiranjandev0p/SYMPHONY/releases?q=desktop"
require(desktop_guard in about, "Desktop download action must be guarded out of the Play Store variant.")
require(desktop_link in about, "GitHub APK must point to the official Desktop releases page.")
require(about.index(desktop_guard) < about.index(desktop_link), "Desktop link must remain inside the channel guard.")

# Membership UI belongs to the Play Store build only.
membership_guard = "if (com.symphony.app.BuildConfig.PLAY_STORE_DISTRIBUTION)"
membership_call = "membershipUiProvider?.Content("
require(membership_guard in profile, "Membership UI must be guarded to Play Store builds.")
require(membership_call in profile, "Profile must render the distribution-specific membership provider.")
require(profile.index(membership_guard) < profile.index(membership_call), "Membership provider must be inside the Play Store guard.")

# BillingClient code must live exclusively in the Play Store source set.
require("com.android.billingclient.api.BillingClient" not in membership_contract,
        "Shared membership contract must not import BillingClient.")
require("com.android.billingclient.api.BillingClient" in play_membership,
        "Play Store source set must implement Google Play Billing.")
require("add(\"playStoreImplementation\", libs.billing.client)" in build,
        "Billing dependency must use the Play Store-only implementation configuration.")
require("implementation(libs.billing.client)" not in build,
        "Billing dependency must never be a global app implementation dependency.")
require('buildConfigField("boolean", "PLAY_STORE_DISTRIBUTION", "true")' in build,
        "The playStore build type must set PLAY_STORE_DISTRIBUTION=true.")
require('buildConfigField("String", "SYMPHONY_BILLING_API_URL", "\\\"\\\"")' in build,
        "The standard BuildConfig billing URL must remain empty.")
require(r'buildConfigField("String", "SYMPHONY_BILLING_API_URL", "\"${symphonyBillingApiUrl}\"")' in build,
        "The billing API URL must be injected only in the playStore build type.")
require('buildConfigField("boolean", "SYMPHONY_PLUS_PURCHASES_ENABLED", "false")' in build,
        "New subscription purchases must be disabled in the default/GitHub build.")
require('buildConfigField("boolean", "SYMPHONY_PLUS_PURCHASES_ENABLED", symphonyPlusPurchasesEnabled.toString())' in build,
        "Only the Play Store build may receive the owner-controlled purchase switch.")
require("BuildConfig.SYMPHONY_PLUS_PURCHASES_ENABLED" in play_membership,
        "The Play Store purchase UI must require explicit owner approval.")
require("serverPurchasesEnabled" in play_membership and 'purchasesEnabled: SYMPHONY_PLUS_PURCHASES_ENABLED' in billing_server,
        "New purchase launch must require the backend sales flag as well as the Play-only build flag.")
require("val entitlement = fetchEntitlement(apiBaseUrl, firebaseUser.uid)" in play_membership,
        "The purchase click must re-check backend approval immediately before launching checkout.")
require("event == androidx.lifecycle.Lifecycle.Event.ON_RESUME" in play_membership and "serverPurchasesEnabled = entitlement.purchasesEnabled" in play_membership,
        "The backend purchase switch must be refreshed when the app resumes.")
require("val purchaseEnabled = newPurchasesEnabled &&\n        serverPurchasesEnabled &&" in play_membership,
        "The purchase action must be disabled when the backend sales flag is false.")
require('buildConfigField("String", "SYMPHONY_ACCOUNT_API_URL"' in build,
        "Every Android distribution must have the shared account API URL field.")
require("/v1/account/me" in account_repository,
        "The account repository must call the server-side deletion endpoint.")
require("clearAccountProfile()" in account_repository,
        "Account deletion must clear device-local profile details.")
require("com.android.vending.BILLING" not in main_manifest,
        "Shared manifest must not declare the Google Play Billing permission.")
require("com.google.android.gms.permission.AD_ID" not in main_manifest,
        "Shared manifest must not declare the Advertising ID permission.")

# The Play Store overlay must remove GitHub-only and ad identifier permissions.
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
TOOLS_NS = "{http://schemas.android.com/tools}"
play_root = ET.fromstring(play_manifest)
removed_permissions = {
    element.get(ANDROID_NS + "name")
    for element in play_root.findall("uses-permission")
    if element.get(TOOLS_NS + "node") == "remove"
}
require("android.permission.REQUEST_INSTALL_PACKAGES" in removed_permissions,
        "The Play Store overlay must remove the GitHub self-updater install permission.")
require("com.google.android.gms.permission.AD_ID" in removed_permissions,
        "The Play Store overlay must remove Advertising ID permission.")

main_root = ET.fromstring(main_manifest)
facebook_metadata = {
    element.get(ANDROID_NS + "name"): element.get(ANDROID_NS + "value")
    for element in main_root.findall("./application/meta-data")
}
require(facebook_metadata.get("com.facebook.sdk.AdvertiserIDCollectionEnabled") == "false",
        "Facebook advertiser-ID collection must remain disabled.")
require(facebook_metadata.get("com.facebook.sdk.AutoLogAppEventsEnabled") == "false",
        "Facebook automatic app-event logging must remain disabled.")

# No shared Android source file may import the BillingClient SDK.
main_java = ROOT / "app/src/main/java"
shared_billing_imports = []
for source in main_java.rglob("*.kt"):
    if "com.android.billingclient" in source.read_text(encoding="utf-8"):
        shared_billing_imports.append(str(source.relative_to(ROOT)))
require(not shared_billing_imports,
        "BillingClient imports leaked into shared sources: " + ", ".join(shared_billing_imports))

print("SYMPHONY release-channel source guards passed.")
