import { createHash } from "node:crypto";

export function obfuscatedAccountIdForUid(uid) {
  if (typeof uid !== "string" || !uid.trim()) {
    throw new TypeError("A Firebase UID is required.");
  }
  return createHash("sha256").update(uid, "utf8").digest("hex");
}

export function matchesObfuscatedAccountId(uid, observedId) {
  if (typeof observedId !== "string" || observedId.length !== 64) return false;
  return obfuscatedAccountIdForUid(uid) === observedId.toLowerCase();
}
