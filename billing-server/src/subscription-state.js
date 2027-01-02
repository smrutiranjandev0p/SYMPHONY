const ENTITLED_STATES = new Set([
  "SUBSCRIPTION_STATE_ACTIVE",
  "SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
  "SUBSCRIPTION_STATE_CANCELED",
]);

export function evaluateSubscription(
  purchase,
  {
    productId = "symphony_plus",
    allowedBasePlanIds = ["monthly", "annual"],
    now = Date.now(),
  } = {},
) {
  const lineItems = Array.isArray(purchase?.lineItems) ? purchase.lineItems : [];
  const allowedPlans = new Set(allowedBasePlanIds);
  const matchingLine = lineItems.find((item) => (
    item?.productId === productId &&
    allowedPlans.has(item?.offerDetails?.basePlanId)
  ));

  if (!matchingLine) {
    return {
      validProduct: false,
      active: false,
      status: purchase?.subscriptionState ?? "UNKNOWN",
      productId: null,
      basePlanId: null,
      expiryTime: null,
      acknowledgementState: purchase?.acknowledgementState ?? "UNKNOWN",
    };
  }

  const expiryMs = Date.parse(matchingLine.expiryTime ?? "");
  const hasFutureExpiry = Number.isFinite(expiryMs) && expiryMs > now;
  const isAutoRenewingPlan = Boolean(matchingLine.autoRenewingPlan);
  const state = purchase?.subscriptionState ?? "UNKNOWN";
  const active = ENTITLED_STATES.has(state) && hasFutureExpiry && isAutoRenewingPlan;

  return {
    validProduct: true,
    active,
    status: state,
    productId: matchingLine.productId,
    basePlanId: matchingLine.offerDetails.basePlanId,
    expiryTime: Number.isFinite(expiryMs) ? new Date(expiryMs).toISOString() : null,
    acknowledgementState: purchase?.acknowledgementState ?? "UNKNOWN",
  };
}
