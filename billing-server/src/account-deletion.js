import { createHash } from "node:crypto";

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
