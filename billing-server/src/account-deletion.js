import { createHash, randomBytes } from "node:crypto";

export function isRecentlyAuthenticated(
  authTimeSeconds,
  nowMs = Date.now(),
  maxAgeSeconds = 300,
) {
  if (
    !Number.isFinite(authTimeSeconds) ||
    !Number.isFinite(nowMs) ||
    !Number.isFinite(maxAgeSeconds) ||
    authTimeSeconds <= 0 ||
    maxAgeSeconds <= 0
  ) {
    return false;
  }

  const ageMs = nowMs - authTimeSeconds * 1000;
  return ageMs >= 0 && ageMs <= maxAgeSeconds * 1000;
}

export function accountDeletionTombstoneId(firebaseUid) {
  if (typeof firebaseUid !== "string" || !firebaseUid.trim()) {
    throw new TypeError("A Firebase UID is required.");
  }

  return createHash("sha256").update(firebaseUid, "utf8").digest("hex");
}

export function createDeletionRequestToken() {
  return randomBytes(32).toString("base64url");
}

export function deletionRequestDocumentId(token) {
  if (typeof token !== "string" || token.length < 40 || token.length > 128) {
    throw new TypeError("A valid external deletion token is required.");
  }
  return createHash("sha256").update(token, "utf8").digest("hex");
}

export function isValidPendingDeletionRequest(record, nowMs = Date.now()) {
  if (!record || typeof record.uid !== "string" || !record.uid.trim() || record.status !== "PENDING") {
    return false;
  }
  if (!Number.isFinite(nowMs)) return false;

  const expiryMillis = record.expiresAt?.toMillis?.() ?? Date.parse(record.expiresAt || "");
  return Number.isFinite(expiryMillis) && expiryMillis > nowMs;
}

export function isExactHttpsOrigin(value) {
  if (typeof value !== "string" || !value.trim()) return false;
  try {
    const parsed = new URL(value);
    return parsed.protocol === "https:" &&
      parsed.origin === value &&
      !parsed.username &&
      !parsed.password;
  } catch {
    return false;
  }
}

export function isHttpsPageUrl(value) {
  if (typeof value !== "string" || !value.trim()) return false;
  try {
    const parsed = new URL(value);
    return parsed.protocol === "https:" &&
      !parsed.username &&
      !parsed.password &&
      !parsed.search &&
      !parsed.hash;
  } catch {
    return false;
  }
}
