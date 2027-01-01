import test from "node:test";
import assert from "node:assert/strict";
import { evaluateSubscription } from "./subscription-state.js";

const NOW = Date.parse("2027-01-01T00:00:00.000Z");

function purchase(state, basePlanId = "monthly", expiryTime = "2027-02-01T00:00:00.000Z") {
  return {
    subscriptionState: state,
    acknowledgementState: "ACKNOWLEDGEMENT_STATE_PENDING",
    lineItems: [{
      productId: "symphony_plus",
      expiryTime,
      offerDetails: { basePlanId },
      autoRenewingPlan: { autoRenewEnabled: true },
    }],
  };
}

test("active monthly subscription grants an active entitlement", () => {
  const result = evaluateSubscription(purchase("SUBSCRIPTION_STATE_ACTIVE"), { now: NOW });
  assert.equal(result.validProduct, true);
  assert.equal(result.active, true);
  assert.equal(result.basePlanId, "monthly");
});

test("active annual subscription grants an annual entitlement", () => {
  const result = evaluateSubscription(
    purchase("SUBSCRIPTION_STATE_ACTIVE", "annual"),
    { now: NOW },
  );
  assert.equal(result.validProduct, true);
  assert.equal(result.active, true);
  assert.equal(result.basePlanId, "annual");
});

test("cancelled subscription remains active until its paid expiry", () => {
  const result = evaluateSubscription(purchase("SUBSCRIPTION_STATE_CANCELED"), { now: NOW });
  assert.equal(result.active, true);
});

test("grace period remains entitled while the verified expiry is in the future", () => {
  const result = evaluateSubscription(purchase("SUBSCRIPTION_STATE_IN_GRACE_PERIOD"), { now: NOW });
  assert.equal(result.active, true);
});

test("pending subscription never grants entitlement", () => {
  const result = evaluateSubscription(purchase("SUBSCRIPTION_STATE_PENDING"), { now: NOW });
  assert.equal(result.active, false);
});

test("on-hold subscription does not grant entitlement", () => {
  const result = evaluateSubscription(purchase("SUBSCRIPTION_STATE_ON_HOLD"), { now: NOW });
  assert.equal(result.active, false);
});

test("paused subscription does not grant entitlement", () => {
  const result = evaluateSubscription(purchase("SUBSCRIPTION_STATE_PAUSED"), { now: NOW });
  assert.equal(result.active, false);
});

test("expired subscription does not grant entitlement", () => {
  const result = evaluateSubscription(
    purchase("SUBSCRIPTION_STATE_CANCELED", "monthly", "2026-12-31T23:59:59.000Z"),
    { now: NOW },
  );
  assert.equal(result.active, false);
});

test("unknown base plans are rejected", () => {
  const result = evaluateSubscription(purchase("SUBSCRIPTION_STATE_ACTIVE", "lifetime"), { now: NOW });
  assert.equal(result.validProduct, false);
  assert.equal(result.active, false);
});

test("unrelated products are rejected", () => {
  const item = purchase("SUBSCRIPTION_STATE_ACTIVE");
  item.lineItems[0].productId = "another_product";
  const result = evaluateSubscription(item, { now: NOW });
  assert.equal(result.validProduct, false);
  assert.equal(result.active, false);
});

test("prepaid plans are not accepted as the configured auto-renewing product", () => {
  const value = purchase("SUBSCRIPTION_STATE_ACTIVE");
  delete value.lineItems[0].autoRenewingPlan;
  const result = evaluateSubscription(value, { now: NOW });
  assert.equal(result.validProduct, true);
  assert.equal(result.active, false);
});
