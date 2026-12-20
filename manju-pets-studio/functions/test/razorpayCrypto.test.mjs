import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";

function hmacHex(payload, secret) {
  return crypto.createHmac("sha256", secret).update(payload).digest("hex");
}

function timingSafeHexEquals(aHex, bHex) {
  const a = Buffer.from(aHex.trim().toLowerCase(), "utf8");
  const b = Buffer.from(bHex.trim().toLowerCase(), "utf8");
  if (a.length === 0 || a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

test("checkout signature verifies valid Razorpay order|payment digest", () => {
  const secret = "test_secret_123";
  const orderId = "order_Q123456";
  const paymentId = "pay_Q987654";
  const validSig = hmacHex(`${orderId}|${paymentId}`, secret);

  assert.equal(timingSafeHexEquals(hmacHex(`${orderId}|${paymentId}`, secret), validSig), true);
  assert.equal(timingSafeHexEquals(hmacHex(`${orderId}|${paymentId}`, secret), "0".repeat(64)), false);
});

test("webhook signature rejects tampered raw payload", () => {
  const webhookSecret = "whsec_test_999";
  const body = JSON.stringify({ event: "payment.captured", payload: { payment: { entity: { id: "pay_1" } } } });
  const sig = hmacHex(body, webhookSecret);

  assert.equal(timingSafeHexEquals(hmacHex(body, webhookSecret), sig), true);
  const tampered = body.replace("pay_1", "pay_2");
  assert.equal(timingSafeHexEquals(hmacHex(tampered, webhookSecret), sig), false);
});
