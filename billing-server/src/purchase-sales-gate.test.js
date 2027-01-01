import test from "node:test";
import assert from "node:assert/strict";
import { canVerifyPurchase } from "./purchase-sales-gate.js";

test("disabled sales reject a first-time purchase token", () => {
  assert.equal(canVerifyPurchase({
    salesEnabled: false,
    linkedFirebaseUid: null,
    authenticatedFirebaseUid: "uid-a",
  }), false);
});

test("disabled sales allow restore for the same already-linked Firebase account", () => {
  assert.equal(canVerifyPurchase({
    salesEnabled: false,
    linkedFirebaseUid: "uid-a",
    authenticatedFirebaseUid: "uid-a",
  }), true);
});

test("disabled sales reject restoring a token linked to another account", () => {
  assert.equal(canVerifyPurchase({
    salesEnabled: false,
    linkedFirebaseUid: "uid-a",
    authenticatedFirebaseUid: "uid-b",
  }), false);
});

test("owner-approved sales allow a first-time purchase token", () => {
  assert.equal(canVerifyPurchase({
    salesEnabled: true,
    linkedFirebaseUid: null,
    authenticatedFirebaseUid: "uid-a",
  }), true);
});
