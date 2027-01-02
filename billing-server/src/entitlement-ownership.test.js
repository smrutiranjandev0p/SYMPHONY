import test from "node:test";
import assert from "node:assert/strict";
import { canReplaceEntitlement } from "./entitlement-ownership.js";

const NOW = Date.parse("2027-01-01T00:00:00.000Z");

test("first verified subscription can become the account entitlement", () => {
  assert.equal(canReplaceEntitlement(null, { purchaseTokenHash: "new", now: NOW }), true);
});

test("same purchase token may refresh its entitlement", () => {
  assert.equal(canReplaceEntitlement(
    { purchaseTokenHash: "same", expiryTime: "2027-02-01T00:00:00.000Z" },
    { purchaseTokenHash: "same", now: NOW },
  ), true);
});

test("a Google-linked replacement token may replace its previous token", () => {
  assert.equal(canReplaceEntitlement(
    { purchaseTokenHash: "old", expiryTime: "2027-02-01T00:00:00.000Z" },
    { purchaseTokenHash: "new", linkedPurchaseTokenHash: "old", now: NOW },
  ), true);
});

test("an expired entitlement may be replaced without a linked token", () => {
  assert.equal(canReplaceEntitlement(
    { purchaseTokenHash: "old", expiryTime: "2026-12-31T23:59:59.000Z" },
    { purchaseTokenHash: "new", now: NOW },
  ), true);
});

test("a different active unlinked purchase cannot overwrite the existing entitlement", () => {
  assert.equal(canReplaceEntitlement(
    { purchaseTokenHash: "old", expiryTime: "2027-02-01T00:00:00.000Z" },
    { purchaseTokenHash: "new", now: NOW },
  ), false);
});
