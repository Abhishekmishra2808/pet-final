import crypto from "crypto";

export function hmacSha256Hex(payload: string | Buffer, secret: string): string {
  return crypto.createHmac("sha256", secret).update(payload).digest("hex");
}

export function timingSafeHexEquals(expectedHex: string, providedHex: string): boolean {
  const a = Buffer.from(expectedHex.trim().toLowerCase(), "utf8");
  const b = Buffer.from(providedHex.trim().toLowerCase(), "utf8");
  if (a.length === 0 || a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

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

export function verifyWebhookSignature(params: {
  rawBody: string | Buffer;
  signature: string;
  webhookSecret: string;
}): boolean {
  if (!params.signature || !params.webhookSecret) return false;
  const expected = hmacSha256Hex(params.rawBody, params.webhookSecret);
  return timingSafeHexEquals(expected, params.signature);
}
