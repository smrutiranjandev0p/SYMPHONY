export function canReplaceEntitlement(
  currentEntitlement,
  {
    purchaseTokenHash,
    linkedPurchaseTokenHash = null,
    now = Date.now(),
  },
) {
  const currentTokenHash = currentEntitlement?.purchaseTokenHash;
  const currentExpiry = Date.parse(currentEntitlement?.expiryTime || "");
  const currentHasExpired = !Number.isFinite(currentExpiry) || currentExpiry <= now;

  return (
    !currentTokenHash ||
    currentTokenHash === purchaseTokenHash ||
    currentHasExpired ||
    Boolean(linkedPurchaseTokenHash && linkedPurchaseTokenHash === currentTokenHash)
  );
}
