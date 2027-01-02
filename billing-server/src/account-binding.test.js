import test from "node:test";
import assert from "node:assert/strict";
import {
  matchesObfuscatedAccountId,
  obfuscatedAccountIdForUid,
} from "./account-binding.js";

test("obfuscated account ID is a stable SHA-256 hex identifier", () => {
  const first = obfuscatedAccountIdForUid("firebase-uid-123");
  assert.match(first, /^[a-f0-9]{64}$/);
  assert.equal(obfuscatedAccountIdForUid("firebase-uid-123"), first);
});

test("Play purchase must match the authenticated Firebase UID", () => {
  const expected = obfuscatedAccountIdForUid("firebase-uid-123");
  assert.equal(matchesObfuscatedAccountId("firebase-uid-123", expected), true);
  assert.equal(matchesObfuscatedAccountId("other-firebase-uid", expected), false);
  assert.equal(matchesObfuscatedAccountId("firebase-uid-123", ""), false);
  assert.equal(matchesObfuscatedAccountId("firebase-uid-123", null), false);
});
