import { createHash } from "node:crypto";
import express from "express";
import { cert, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { google } from "googleapis";
import { rateLimit } from "express-rate-limit";
import { evaluateSubscription } from "./subscription-state.js";
import { matchesObfuscatedAccountId } from "./account-binding.js";
import { canReplaceEntitlement } from "./entitlement-ownership.js";
import { canVerifyPurchase } from "./purchase-sales-gate.js";
import { accountDeletionTombstoneId, createDeletionRequestToken, deletionRequestDocumentId, isExactHttpsOrigin, isHttpsPageUrl, isRecentlyAuthenticated, isValidPendingDeletionRequest } from "./account-deletion.js";

function requiredEnv(name) {
  const value = process.env[name]?.trim();
  if (!value) throw new Error(`Missing required environment variable: ${name}`);
  return value;
}

function parseServiceAccount(name) {
  try {
    return JSON.parse(requiredEnv(name));
  } catch {
    throw new Error(`${name} must contain valid service-account JSON.`);
  }
}

const PORT = Number.parseInt(process.env.PORT ?? "10000", 10);
const FIREBASE_PROJECT_ID = requiredEnv("FIREBASE_PROJECT_ID");
const ANDROID_PACKAGE_NAME = process.env.ANDROID_PACKAGE_NAME?.trim() || "com.symphony.app";
const PRODUCT_ID = process.env.PLAY_SUBSCRIPTION_PRODUCT_ID?.trim() || "symphony_plus";
const BASE_PLAN_IDS = (process.env.PLAY_ALLOWED_BASE_PLAN_IDS || "monthly,annual")
  .split(",")
  .map((value) => value.trim())
  .filter(Boolean);
const SYMPHONY_PLUS_PURCHASES_ENABLED = process.env.SYMPHONY_PLUS_PURCHASES_ENABLED?.trim().toLowerCase() === "true";
const RTDN_AUDIENCE = requiredEnv("RTDN_AUDIENCE");
const RTDN_SERVICE_ACCOUNT_EMAIL = requiredEnv("RTDN_SERVICE_ACCOUNT_EMAIL").toLowerCase();
const ACCOUNT_DELETION_EMAIL_API_KEY = process.env.ACCOUNT_DELETION_EMAIL_API_KEY?.trim() || "";
const ACCOUNT_DELETION_EMAIL_FROM = process.env.ACCOUNT_DELETION_EMAIL_FROM?.trim() || "";
const ACCOUNT_DELETION_WEB_URL = process.env.ACCOUNT_DELETION_WEB_URL?.trim() || "";
const ACCOUNT_DELETION_ALLOWED_ORIGIN = process.env.ACCOUNT_DELETION_ALLOWED_ORIGIN?.trim() || "";
if (ACCOUNT_DELETION_ALLOWED_ORIGIN && !isExactHttpsOrigin(ACCOUNT_DELETION_ALLOWED_ORIGIN)) {
  throw new Error("ACCOUNT_DELETION_ALLOWED_ORIGIN must be an exact HTTPS origin without a path or trailing slash.");
}
if (ACCOUNT_DELETION_WEB_URL && !isHttpsPageUrl(ACCOUNT_DELETION_WEB_URL)) {
  throw new Error("ACCOUNT_DELETION_WEB_URL must be an HTTPS page URL without query parameters or a fragment.");
}

if (ANDROID_PACKAGE_NAME !== "com.symphony.app") {
  throw new Error("Billing verifier must be configured for the Google Play package com.symphony.app.");
}
if (!BASE_PLAN_IDS.includes("monthly") || !BASE_PLAN_IDS.includes("annual")) {
  throw new Error("PLAY_ALLOWED_BASE_PLAN_IDS must include monthly and annual.");
}

const firebaseApp = initializeApp({
  credential: cert(parseServiceAccount("FIREBASE_SERVICE_ACCOUNT_JSON")),
  projectId: FIREBASE_PROJECT_ID,
});
const firebaseAuth = getAuth(firebaseApp);
const firestore = getFirestore(firebaseApp);

const playAuth = new google.auth.GoogleAuth({
  credentials: parseServiceAccount("PLAY_API_SERVICE_ACCOUNT_JSON"),
  scopes: ["https://www.googleapis.com/auth/androidpublisher"],
});
const publisher = google.androidpublisher({ version: "v3", auth: playAuth });
const oidcVerifier = new google.auth.OAuth2();

const app = express();
app.disable("x-powered-by");
app.use((request, response, next) => {
  const origin = request.header("origin") || "";
  if (origin && ACCOUNT_DELETION_ALLOWED_ORIGIN && origin === ACCOUNT_DELETION_ALLOWED_ORIGIN) {
    response.setHeader("Access-Control-Allow-Origin", ACCOUNT_DELETION_ALLOWED_ORIGIN);
    response.setHeader("Vary", "Origin");
    response.setHeader("Access-Control-Allow-Methods", "POST, DELETE, OPTIONS");
    response.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
  }
  if (request.method === "OPTIONS") {
    response.status(204).end();
    return;
  }
  next();
});
// Render and the supported reverse-proxy deployment path use one trusted proxy hop.
// Override only when the chosen host documents a different proxy chain.
app.set("trust proxy", Number.parseInt(process.env.TRUST_PROXY_HOPS ?? "1", 10));
app.use(express.json({ limit: "64kb", strict: true }));

const entitlementRateLimit = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 120,
  standardHeaders: "draft-8",
  legacyHeaders: false,
  ipv6Subnet: 56,
  message: { error: "Too many membership status requests. Try again later." },
});

const verificationRateLimit = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 10,
  standardHeaders: "draft-8",
  legacyHeaders: false,
  ipv6Subnet: 56,
  message: { error: "Too many verification attempts. Please retry later." },
});

const notificationRateLimit = rateLimit({
  windowMs: 60 * 1000,
  limit: 500,
  standardHeaders: "draft-8",
  legacyHeaders: false,
  ipv6Subnet: 56,
  message: { error: "Notification rate limit reached." },
});

const accountDeletionRateLimit = rateLimit({
  windowMs: 60 * 60 * 1000,
  limit: 5,
  standardHeaders: "draft-8",
  legacyHeaders: false,
  ipv6Subnet: 56,
  message: { error: "Too many account deletion attempts. Try again later." },
});

const externalDeletionRequestRateLimit = rateLimit({
  windowMs: 60 * 60 * 1000,
  limit: 3,
  standardHeaders: "draft-8",
  legacyHeaders: false,
  ipv6Subnet: 56,
  message: { error: "Too many external deletion requests. Try again later." },
});

const externalDeletionConfirmationRateLimit = rateLimit({
  windowMs: 60 * 60 * 1000,
  limit: 10,
  standardHeaders: "draft-8",
  legacyHeaders: false,
  ipv6Subnet: 56,
  message: { error: "Too many confirmation attempts. Try again later." },
});
app.use((request, response, next) => {
  response.setHeader("X-Content-Type-Options", "nosniff");
  response.setHeader("Cache-Control", "no-store");
  next();
});

class TokenOwnershipError extends Error {}
class NewPurchasesDisabledError extends Error {}
class AccountDeletionInProgressError extends Error {}
class InvalidExternalDeletionRequestError extends Error {}

function sha256(value) {
  return createHash("sha256").update(value, "utf8").digest("hex");
}

function requireFirebaseUser(request, response, next) {
  const authorization = request.header("authorization") || "";
  const match = authorization.match(/^Bearer\s+(.+)$/i);
  if (!match) {
    response.status(401).json({ error: "Authentication required." });
    return;
  }

  firebaseAuth.verifyIdToken(match[1], true)
    .then((decoded) => {
      request.firebaseUid = decoded.uid;
      request.firebaseAuthTime = decoded.auth_time;
      next();
    })
    .catch(() => {
      response.status(401).json({ error: "The SYMPHONY account session is invalid or expired." });
    });
}

function requireRecentFirebaseAuthentication(request, response, next) {
  if (!isRecentlyAuthenticated(request.firebaseAuthTime)) {
    response.status(401).json({
      error: "Please sign out and sign in again before deleting your SYMPHONY account.",
      requiresRecentAuthentication: true,
    });
    return;
  }
  next();
}

function requireAccountNotDeleting(request, response, next) {
  ensureAccountNotDeleting(request.firebaseUid)
    .then(() => next())
    .catch((error) => {
      if (error instanceof AccountDeletionInProgressError) {
        response.status(410).json({ error: error.message });
        return;
      }
      response.status(503).json({ error: "Account status is temporarily unavailable." });
    });
}

async function getPlaySubscription(purchaseToken) {
  const result = await publisher.purchases.subscriptionsv2.get({
    packageName: ANDROID_PACKAGE_NAME,
    token: purchaseToken,
  });
  return result.data;
}

function tokenDocument(purchaseToken) {
  return firestore.collection("playPurchaseTokens").doc(sha256(purchaseToken));
}

function entitlementDocument(uid) {
  return firestore.collection("symphonyEntitlements").doc(uid);
}

function accountDeletionDocument(uid) {
  return firestore.collection("accountDeletionTombstones").doc(accountDeletionTombstoneId(uid));
}

async function ensureAccountNotDeleting(uid) {
  const snapshot = await accountDeletionDocument(uid).get();
  if (snapshot.exists) {
    throw new AccountDeletionInProgressError("This SYMPHONY account is being deleted or has been deleted.");
  }
}

async function deleteBillingRecords(uid) {
  const tokenCollection = firestore.collection("playPurchaseTokens");
  while (true) {
    const snapshot = await tokenCollection.where("uid", "==", uid).limit(400).get();
    if (snapshot.empty) break;

    const batch = firestore.batch();
    snapshot.docs.forEach((document) => batch.delete(document.ref));
    await batch.commit();
  }

  await entitlementDocument(uid).delete();
}

async function sendExternalAccountDeletionEmail(email, token) {
  if (!ACCOUNT_DELETION_EMAIL_API_KEY || !ACCOUNT_DELETION_EMAIL_FROM || !ACCOUNT_DELETION_WEB_URL || !ACCOUNT_DELETION_ALLOWED_ORIGIN) {
    throw new Error("External account deletion email is not configured.");
  }
  if (!isHttpsPageUrl(ACCOUNT_DELETION_WEB_URL)) {
    throw new Error("ACCOUNT_DELETION_WEB_URL must use HTTPS.");
  }

  const confirmationUrl = `${ACCOUNT_DELETION_WEB_URL.replace(/\/+$/, "")}?token=${encodeURIComponent(token)}`;
  const response = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${ACCOUNT_DELETION_EMAIL_API_KEY}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      from: ACCOUNT_DELETION_EMAIL_FROM,
      to: [email],
      subject: "Confirm your SYMPHONY account deletion",
      text: [
        "A request was made to delete your SYMPHONY account.",
        "",
        `Confirm deletion within 24 hours: ${confirmationUrl}`,
        "",
        "This deletes your SYMPHONY Firebase account and server-side membership records.",
        "It does not cancel a Google Play subscription. Cancel it separately in Google Play to stop future charges.",
        "If you did not request this, ignore this email.",
      ].join("\n"),
    }),
    signal: AbortSignal.timeout(10_000),
  });

  if (!response.ok) {
    throw new Error("External account deletion confirmation email could not be delivered.");
  }
}

async function createExternalAccountDeletionRequest(email) {
  let user;
  try {
    user = await firebaseAuth.getUserByEmail(email);
  } catch (error) {
    if (error?.code === "auth/user-not-found") return;
    throw error;
  }

  const token = createDeletionRequestToken();
  const requestRef = firestore.collection("accountDeletionRequests").doc(deletionRequestDocumentId(token));
  await requestRef.set({
    uid: user.uid,
    status: "PENDING",
    createdAt: FieldValue.serverTimestamp(),
    expiresAt: new Date(Date.now() + 24 * 60 * 60 * 1000),
  });

  try {
    await sendExternalAccountDeletionEmail(user.email || email, token);
  } catch (error) {
    await requestRef.delete();
    throw error;
  }
}

async function consumeExternalAccountDeletionRequest(token) {
  const requestRef = firestore.collection("accountDeletionRequests").doc(deletionRequestDocumentId(token));
  return firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(requestRef);
    if (!snapshot.exists) throw new InvalidExternalDeletionRequestError("This deletion link is invalid or expired.");
    const record = snapshot.data();
    if (!isValidPendingDeletionRequest(record)) {
      throw new InvalidExternalDeletionRequestError("This deletion link is invalid or expired.");
    }

    transaction.set(requestRef, {
      status: "PROCESSING",
      processingAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    return { uid: record.uid, requestRef };
  });
}

async function deleteAccountAndBillingData(uid) {
  const deletionRef = accountDeletionDocument(uid);
  let alreadyDeleted = false;

  await firestore.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(deletionRef);
    if (snapshot.exists) {
      const status = snapshot.data()?.status;
      if (status === "DELETING") return;
      if (status === "DELETED") {
        alreadyDeleted = true;
        return;
      }
      throw new AccountDeletionInProgressError("This SYMPHONY account has already been deleted.");
    }
    transaction.set(deletionRef, {
      status: "DELETING",
      requestedAt: FieldValue.serverTimestamp(),
    });
  });

  if (alreadyDeleted) return;

  await deleteBillingRecords(uid);

  // Delete Firebase Auth only after all server-side billing records are gone.
  // If this fails, the user can re-authenticate and retry the idempotent operation.
  try {
    await firebaseAuth.deleteUser(uid);
  } catch (error) {
    if (error?.code !== "auth/user-not-found") throw error;
  }

  // The tombstone stores only a hash of the UID and suppresses late billing/RTDN writes.
  await deletionRef.set({
    status: "DELETED",
    completedAt: FieldValue.serverTimestamp(),
    expiresAt: new Date(Date.now() + 90 * 24 * 60 * 60 * 1000),
  }, { merge: true });
}
async function recordObservedPurchase(uid, tokenHash, details, linkedPurchaseTokenHash) {
  const tokenRef = firestore.collection("playPurchaseTokens").doc(tokenHash);
  const entitlementRef = entitlementDocument(uid);

  await firestore.runTransaction(async (transaction) => {
    const [tokenSnapshot, entitlementSnapshot, deletionSnapshot] = await Promise.all([
      transaction.get(tokenRef),
      transaction.get(entitlementRef),
      transaction.get(accountDeletionDocument(uid)),
    ]);
    if (deletionSnapshot.exists) {
      throw new AccountDeletionInProgressError("This SYMPHONY account is being deleted or has been deleted.");
    }
    const existing = tokenSnapshot.exists ? tokenSnapshot.data() : null;
    if (existing?.uid && existing.uid !== uid) {
      throw new TokenOwnershipError("This purchase is already linked to another SYMPHONY account.");
    }

    transaction.set(tokenRef, {
      uid,
      productId: details.productId,
      basePlanId: details.basePlanId,
      subscriptionState: details.status,
      expiryTime: details.expiryTime,
      acknowledgementState: details.acknowledgementState,
      linkedPurchaseTokenHash: linkedPurchaseTokenHash || null,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });

    if (!details.active) {
      const currentEntitlement = entitlementSnapshot.exists ? entitlementSnapshot.data() : null;
      if (!currentEntitlement || currentEntitlement.purchaseTokenHash === tokenHash) {
        transaction.set(entitlementRef, {
          active: false,
          status: details.status,
          productId: details.productId,
          basePlanId: details.basePlanId,
          expiryTime: details.expiryTime,
          purchaseTokenHash: tokenHash,
          updatedAt: FieldValue.serverTimestamp(),
        }, { merge: true });
      }
    }
  });
}

async function recordActiveEntitlement(uid, tokenHash, details, linkedPurchaseTokenHash, acknowledgementState) {
  const tokenRef = firestore.collection("playPurchaseTokens").doc(tokenHash);
  const entitlementRef = entitlementDocument(uid);

  await firestore.runTransaction(async (transaction) => {
    const [tokenSnapshot, entitlementSnapshot, deletionSnapshot] = await Promise.all([
      transaction.get(tokenRef),
      transaction.get(entitlementRef),
      transaction.get(accountDeletionDocument(uid)),
    ]);
    if (deletionSnapshot.exists) {
      throw new AccountDeletionInProgressError("This SYMPHONY account is being deleted or has been deleted.");
    }
    const tokenRecord = tokenSnapshot.exists ? tokenSnapshot.data() : null;
    if (tokenRecord?.uid !== uid) {
      throw new TokenOwnershipError("This purchase is not linked to the authenticated account.");
    }

    transaction.set(tokenRef, {
      uid,
      productId: details.productId,
      basePlanId: details.basePlanId,
      subscriptionState: details.status,
      expiryTime: details.expiryTime,
      acknowledgementState,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });

    const currentEntitlement = entitlementSnapshot.exists ? entitlementSnapshot.data() : null;
    if (!canReplaceEntitlement(currentEntitlement, { purchaseTokenHash: tokenHash, linkedPurchaseTokenHash })) {
      throw new TokenOwnershipError("Another SYMPHONY Plus subscription is already linked to this account. Manage or replace that subscription through Google Play first.");
    }

    transaction.set(entitlementRef, {
      active: true,
      status: details.status,
      productId: details.productId,
      basePlanId: details.basePlanId,
      expiryTime: details.expiryTime,
      purchaseTokenHash: tokenHash,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  });
}

async function deactivateEntitlementIfCurrent(uid, tokenHash, details) {
  const entitlementRef = entitlementDocument(uid);
  await firestore.runTransaction(async (transaction) => {
    const [snapshot, deletionSnapshot] = await Promise.all([
      transaction.get(entitlementRef),
      transaction.get(accountDeletionDocument(uid)),
    ]);
    if (deletionSnapshot.exists) {
      throw new AccountDeletionInProgressError("This SYMPHONY account is being deleted or has been deleted.");
    }
    if (!snapshot.exists || snapshot.data()?.purchaseTokenHash !== tokenHash) return;

    transaction.set(entitlementRef, {
      active: false,
      status: details.status,
      expiryTime: details.expiryTime,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  });
}

async function acknowledgeIfRequired(purchaseToken, purchase) {
  if (purchase.acknowledgementState === "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED") return;
  await publisher.purchases.subscriptions.acknowledge({
    packageName: ANDROID_PACKAGE_NAME,
    subscriptionId: PRODUCT_ID,
    token: purchaseToken,
    requestBody: {},
  });
}

async function markPurchaseAcknowledged(uid, tokenHash) {
  const tokenRef = firestore.collection("playPurchaseTokens").doc(tokenHash);
  await firestore.runTransaction(async (transaction) => {
    const [snapshot, deletionSnapshot] = await Promise.all([
      transaction.get(tokenRef),
      transaction.get(accountDeletionDocument(uid)),
    ]);
    // The tombstone is deliberately read in the same transaction as the
    // token record. If account deletion starts concurrently, Firestore retries
    // this transaction and the acknowledgement write cannot recreate a token
    // document after deleteBillingRecords() removes it.
    if (deletionSnapshot.exists) {
      throw new AccountDeletionInProgressError("This SYMPHONY account is being deleted or has been deleted.");
    }
    const record = snapshot.exists ? snapshot.data() : null;
    if (record?.uid !== uid) {
      throw new TokenOwnershipError("This purchase is not linked to the authenticated account.");
    }
    transaction.set(tokenRef, {
      acknowledgementState: "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED",
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  });
}

async function verifyAndApplyPurchase(uid, purchaseToken) {
  if (!SYMPHONY_PLUS_PURCHASES_ENABLED) {
    const existingToken = await tokenDocument(purchaseToken).get();
    const linkedUid = existingToken.exists ? existingToken.data()?.uid : null;
    if (!canVerifyPurchase({
      salesEnabled: false,
      linkedFirebaseUid: linkedUid,
      authenticatedFirebaseUid: uid,
    })) {
      throw new NewPurchasesDisabledError("New SYMPHONY Plus subscriptions are not open yet.");
    }
  }

  const purchase = await getPlaySubscription(purchaseToken);
  const details = evaluateSubscription(purchase, {
    productId: PRODUCT_ID,
    allowedBasePlanIds: BASE_PLAN_IDS,
  });
  if (!details.validProduct) {
    throw new Error("Google Play did not return an allowed SYMPHONY Plus product and base plan.");
  }

  const observedAccountId = purchase.externalAccountIdentifiers?.obfuscatedExternalAccountId;
  if (!matchesObfuscatedAccountId(uid, observedAccountId)) {
    throw new TokenOwnershipError("This Google Play purchase is not linked to the signed-in SYMPHONY account.");
  }

  const tokenHash = sha256(purchaseToken);
  const linkedPurchaseTokenHash = purchase.linkedPurchaseToken
    ? sha256(purchase.linkedPurchaseToken)
    : null;
  await recordObservedPurchase(uid, tokenHash, details, linkedPurchaseTokenHash);

  if (!details.active) {
    await deactivateEntitlementIfCurrent(uid, tokenHash, details);
    return { ...details, active: false };
  }

  // Persist the verified entitlement before acknowledging. If acknowledgement
  // is temporarily unavailable, the retry path can finish it without losing ownership.
  await recordActiveEntitlement(
    uid,
    tokenHash,
    details,
    linkedPurchaseTokenHash,
    purchase.acknowledgementState,
  );
  await acknowledgeIfRequired(purchaseToken, purchase);
  if (purchase.acknowledgementState !== "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED") {
    await markPurchaseAcknowledged(uid, tokenHash);
  }
  return { ...details, active: true };
}

async function refreshPurchaseFromNotification(purchaseToken) {
  const tokenHash = sha256(purchaseToken);
  const tokenSnapshot = await tokenDocument(purchaseToken).get();
  if (!tokenSnapshot.exists) return;
  const uid = tokenSnapshot.data()?.uid;
  if (!uid) return;

  const purchase = await getPlaySubscription(purchaseToken);
  const observedAccountId = purchase.externalAccountIdentifiers?.obfuscatedExternalAccountId;
  if (!matchesObfuscatedAccountId(uid, observedAccountId)) {
    // Ignore notifications whose purchase no longer proves the account link.
    // Pub/Sub receives 204 so a malformed/mismatched event does not retry forever.
    return;
  }

  const details = evaluateSubscription(purchase, {
    productId: PRODUCT_ID,
    allowedBasePlanIds: BASE_PLAN_IDS,
  });
  if (!details.validProduct) {
    await deactivateEntitlementIfCurrent(uid, tokenHash, details);
    return;
  }

  const linkedPurchaseTokenHash = purchase.linkedPurchaseToken
    ? sha256(purchase.linkedPurchaseToken)
    : null;
  await recordObservedPurchase(uid, tokenHash, details, linkedPurchaseTokenHash);
  if (!details.active) {
    await deactivateEntitlementIfCurrent(uid, tokenHash, details);
    return;
  }

  await recordActiveEntitlement(
    uid,
    tokenHash,
    details,
    linkedPurchaseTokenHash,
    purchase.acknowledgementState,
  );
  await acknowledgeIfRequired(purchaseToken, purchase);
  if (purchase.acknowledgementState !== "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED") {
    await markPurchaseAcknowledged(uid, tokenHash);
  }
}

async function verifyPubSubPush(request) {
  const authorization = request.header("authorization") || "";
  const match = authorization.match(/^Bearer\s+(.+)$/i);
  if (!match) throw new Error("Missing Pub/Sub identity token.");

  const ticket = await oidcVerifier.verifyIdToken({
    idToken: match[1],
    audience: RTDN_AUDIENCE,
  });
  const payload = ticket.getPayload();
  if (
    !payload ||
    payload.email_verified !== true ||
    String(payload.email || "").toLowerCase() !== RTDN_SERVICE_ACCOUNT_EMAIL
  ) {
    throw new Error("Pub/Sub identity does not match the configured service account.");
  }
}

app.get("/healthz", (_request, response) => {
  response.status(200).json({ ok: true, service: "symphony-billing" });
});

app.get("/v1/entitlements/me", entitlementRateLimit, requireFirebaseUser, requireAccountNotDeleting, async (request, response) => {
  try {
    const snapshot = await entitlementDocument(request.firebaseUid).get();
    const record = snapshot.exists ? snapshot.data() : null;
    const hasFutureExpiry = Number.isFinite(Date.parse(record?.expiryTime || "")) &&
      Date.parse(record.expiryTime) > Date.now();
    const active = Boolean(record?.active && hasFutureExpiry);

    response.status(200).json({
      active,
      purchasesEnabled: SYMPHONY_PLUS_PURCHASES_ENABLED,
      status: record?.status || "NOT_SUBSCRIBED",
      productId: active ? record?.productId ?? null : null,
      basePlanId: active ? record?.basePlanId ?? null : null,
      expiryTime: active ? record?.expiryTime ?? null : null,
    });
  } catch {
    response.status(503).json({ error: "Membership status is temporarily unavailable." });
  }
});

app.post("/v1/subscriptions/verify", verificationRateLimit, requireFirebaseUser, requireAccountNotDeleting, async (request, response) => {
  const purchaseToken = typeof request.body?.purchaseToken === "string"
    ? request.body.purchaseToken.trim()
    : "";
  const submittedPackage = typeof request.body?.packageName === "string"
    ? request.body.packageName.trim()
    : "";

  if (!purchaseToken || purchaseToken.length > 4096) {
    response.status(400).json({ error: "A valid purchase token is required." });
    return;
  }
  if (submittedPackage && submittedPackage !== ANDROID_PACKAGE_NAME) {
    response.status(400).json({ error: "Package name does not match this application." });
    return;
  }

  try {
    const result = await verifyAndApplyPurchase(request.firebaseUid, purchaseToken);
    response.status(200).json({
      active: result.active,
      status: result.status,
      productId: result.productId,
      basePlanId: result.basePlanId,
      expiryTime: result.expiryTime,
    });
  } catch (error) {
    if (error instanceof NewPurchasesDisabledError) {
      response.status(403).json({ error: error.message });
      return;
    }
    if (error instanceof AccountDeletionInProgressError) {
      response.status(410).json({ error: error.message });
      return;
    }
    if (error instanceof TokenOwnershipError) {
      response.status(409).json({ error: error.message });
      return;
    }
    // Never log purchase tokens or request bodies.
    console.error("Subscription verification failed.", { errorType: error?.name || "UnknownError" });
    response.status(503).json({ error: "Google Play could not verify this subscription. Try again." });
  }
});

app.post("/v1/notifications/play", notificationRateLimit, async (request, response) => {
  try {
    await verifyPubSubPush(request);
    const encodedData = request.body?.message?.data;
    if (typeof encodedData !== "string") {
      response.status(400).json({ error: "Pub/Sub message data is missing." });
      return;
    }

    const payload = JSON.parse(Buffer.from(encodedData, "base64").toString("utf8"));
    if (payload.packageName !== ANDROID_PACKAGE_NAME) {
      response.status(204).end();
      return;
    }

    const notification = payload.subscriptionNotification;
    if (!notification?.purchaseToken) {
      // Test notifications and non-subscription notifications are acknowledged.
      response.status(204).end();
      return;
    }

    await refreshPurchaseFromNotification(notification.purchaseToken);
    response.status(204).end();
  } catch (error) {
    if (error instanceof AccountDeletionInProgressError) {
      response.status(204).end();
      return;
    }
    console.error("Play notification processing failed.", { errorType: error?.name || "UnknownError" });
    response.status(401).json({ error: "The Play notification could not be authenticated or processed." });
  }
});

app.post("/v1/account/deletion-requests", externalDeletionRequestRateLimit, async (request, response) => {
  const email = typeof request.body?.email === "string" ? request.body.email.trim().toLowerCase() : "";
  if (!email || email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    response.status(400).json({ error: "Enter a valid account email address." });
    return;
  }

  if (
    !ACCOUNT_DELETION_EMAIL_API_KEY ||
    !ACCOUNT_DELETION_EMAIL_FROM ||
    !ACCOUNT_DELETION_WEB_URL ||
    !ACCOUNT_DELETION_ALLOWED_ORIGIN
  ) {
    response.status(503).json({ error: "External account deletion requests are not configured yet." });
    return;
  }

  try {
    await createExternalAccountDeletionRequest(email);
    // Same response whether an account exists or not; do not reveal account membership.
    response.status(202).json({
      accepted: true,
      message: "If a SYMPHONY account exists for that email, a confirmation link will be sent.",
    });
  } catch (error) {
    // Keep the response identical for known and unknown addresses, including mail-delivery failures.
    console.error("External account deletion request failed.", { errorType: error?.name || "UnknownError" });
    response.status(202).json({
      accepted: true,
      message: "If a SYMPHONY account exists for that email, a confirmation link will be sent.",
    });
  }
});

app.post("/v1/account/deletion-confirmations", externalDeletionConfirmationRateLimit, async (request, response) => {
  const token = typeof request.body?.token === "string" ? request.body.token.trim() : "";
  if (!token || token.length < 40 || token.length > 128) {
    response.status(400).json({ error: "A valid confirmation token is required." });
    return;
  }

  let deletionRequest;
  try {
    deletionRequest = await consumeExternalAccountDeletionRequest(token);
    await deleteAccountAndBillingData(deletionRequest.uid);
    await deletionRequest.requestRef.delete();
    response.status(200).json({
      deleted: true,
      subscriptionCancellationRequired: true,
      subscriptionManagementUrl: "https://play.google.com/store/account/subscriptions?package=com.symphony.app",
      message: "Your SYMPHONY account and server-side billing records were deleted. Google Play subscriptions are not cancelled automatically.",
    });
  } catch (error) {
    if (error instanceof InvalidExternalDeletionRequestError) {
      response.status(410).json({ error: error.message });
      return;
    }
    if (deletionRequest?.requestRef) {
      await deletionRequest.requestRef.set({ status: "PENDING" }, { merge: true }).catch(() => {});
    }
    console.error("External account deletion confirmation failed.", { errorType: error?.name || "UnknownError" });
    response.status(503).json({ error: "Account deletion could not be completed. Request a new confirmation link or contact SYMPHONY support." });
  }
});

app.delete(
  "/v1/account/me",
  accountDeletionRateLimit,
  requireFirebaseUser,
  requireRecentFirebaseAuthentication,
  async (request, response) => {
    try {
      await deleteAccountAndBillingData(request.firebaseUid);
      response.status(200).json({
        deleted: true,
        subscriptionCancellationRequired: true,
        subscriptionManagementUrl: "https://play.google.com/store/account/subscriptions?package=com.symphony.app",
        message: "Your SYMPHONY account and server-side billing records were deleted. Google Play subscriptions are not cancelled automatically.",
      });
    } catch (error) {
      if (error instanceof AccountDeletionInProgressError) {
        response.status(410).json({ error: error.message });
        return;
      }
      console.error("Account deletion failed.", { errorType: error?.name || "UnknownError" });
      response.status(503).json({
        error: "Account deletion could not be completed. Retry while signed in or contact SYMPHONY support.",
      });
    }
  },
);

app.listen(PORT, "0.0.0.0", () => {
  console.log(`SYMPHONY billing verifier listening on port ${PORT}`);
});
