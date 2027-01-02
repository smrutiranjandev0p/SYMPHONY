export function canVerifyPurchase({
  salesEnabled,
  linkedFirebaseUid,
  authenticatedFirebaseUid,
}) {
  if (salesEnabled) return true;
  return Boolean(
    linkedFirebaseUid &&
    authenticatedFirebaseUid &&
    linkedFirebaseUid === authenticatedFirebaseUid
  );
}
