import test from "node:test";
import assert from "node:assert/strict";
import {
  accountDeletionTombstoneId,
  isRecentlyAuthenticated,
} from "./account-deletion.js";

const NOW = Date.parse("2027-01-01T10:00:00.000Z");

test("recent Firebase authentication is accepted", () => {
  assert.equal(isRecentlyAuthenticated(NOW / 1000, NOW), true);
  assert.equal(isRecentlyAuthenticated(NOW / 1000 - 299, NOW), true);
  assert.equal(isRecentlyAuthenticated(NOW / 1000 - 300, NOW), true);
});

test("stale, missing and future Firebase authentication are rejected", () => {
  assert.equal(isRecentlyAuthenticated(NOW / 1000 - 301, NOW), false);
  assert.equal(isRecentlyAuthenticated(undefined, NOW), false);
  assert.equal(isRecentlyAuthenticated(null, NOW), false);
  assert.equal(isRecentlyAuthenticated(NOW / 1000 + 1, NOW), false);
});

test("deletion tombstone IDs are deterministic hashes, not raw Firebase UIDs", () => {
  const id = accountDeletionTombstoneId("firebase-uid-123");
  assert.match(id, /^[a-f0-9]{64}$/);
  assert.equal(id, accountDeletionTombstoneId("firebase-uid-123"));
  assert.notEqual(id, "firebase-uid-123");
  assert.notEqual(id, accountDeletionTombstoneId("another-uid"));
});

test("empty Firebase UID cannot create a deletion tombstone", () => {
  assert.throws(() => accountDeletionTombstoneId(" "));
  assert.throws(() => accountDeletionTombstoneId(null));
});
