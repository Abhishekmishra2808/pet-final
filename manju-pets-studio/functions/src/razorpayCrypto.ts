import crypto from "crypto";

/**
 * Computes HMAC-SHA256 hex digest.
 */
export function hmacSha256Hex(payload: string | Buffer, secret: string): string {
  return crypto.createHmac("sha256", secret).update(payload).digest("hex");
}

/**
 * Constant-time hex signature comparison to avoid timing attacks.
 */
export function timingSafeHexEquals(expectedHex: string, providedHex: string): boolean {
  const a = Buffer.from(expectedHex.trim().toLowerCase(), "utf8");
  const b = Buffer.from(providedHex.trim().toLowerCase(), "utf8");
  if (a.length === 0 || a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

/**
 * Verifies Razorpay Standard Checkout signature:
 * HMAC_SHA256(razorpay_order_id + "|" + razorpay_payment_id, RAZORPAY_KEY_SECRET)
 */
export function verifyCheckoutSignature(params: {
  orderId: string;
  paymentId: string;
  signature: string;
  keySecret: string;
}): boolean {
  if (!params.orderId || !params.paymentId || !params.signature || !params.keySecret) {
    return false;
  }
  const expected = hmacSha256Hex(`${params.orderId}|${params.paymentId}`, params.keySecret);
  return timingSafeHexEquals(expected, params.signature);
}

/**
 * Verifies Razorpay Webhook signature:
 * HMAC_SHA256(rawRequestBody, RAZORPAY_WEBHOOK_SECRET)
 */
export function verifyWebhookSignature(params: {
  rawBody: string | Buffer;
  signature: string;
  webhookSecret: string;
}): boolean {
  if (!params.signature || !params.webhookSecret) return false;
  const expected = hmacSha256Hex(params.rawBody, params.webhookSecret);
  return timingSafeHexEquals(expected, params.signature);
}
