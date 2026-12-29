import type { VercelRequest, VercelResponse } from "@vercel/node";
import { verifyCheckoutSignature } from "../lib/crypto";
import { db, razorpayKeys, requireUser } from "../lib/firebase";
import { bearerToken, HttpError, readJson, requirePost, sendError } from "../lib/http";
import { markBookingPaid } from "../lib/payments";
import { markWalkerDepositPaid } from "../lib/walkerDeposit";
import { handleOptions } from "../lib/cors";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  try {
    if (handleOptions(req, res)) return;
    requirePost(req);
    const body = readJson(req);
    const bookingId = String(body.bookingId ?? "").trim();
    const purpose = String(body.purpose ?? "").trim().toUpperCase();
    const orderId = String(body.razorpay_order_id ?? body.razorpayOrderId ?? "").trim();
    const paymentId = String(body.razorpay_payment_id ?? body.razorpayPaymentId ?? "").trim();
    const signature = String(body.razorpay_signature ?? body.razorpaySignature ?? "").trim();

    if (!orderId || !paymentId || !signature) {
      throw new HttpError(400, "razorpay_order_id, razorpay_payment_id, and razorpay_signature are required.");
    }

    const paymentSnap = await db().collection("payments").doc(orderId).get();
    if (!paymentSnap.exists) {
      throw new HttpError(404, "Payment order was not found.");
    }
    const storedOrderId = String(paymentSnap.data()!.razorpayOrderId ?? orderId);
    const { keySecret } = razorpayKeys();
    if (!verifyCheckoutSignature({ orderId: storedOrderId, paymentId, signature, keySecret })) {
      throw new HttpError(400, "Payment signature mismatch.");
    }

    if (purpose === "WALKER_DEPOSIT") {
      const user = await requireUser(bearerToken(req));
      if (paymentSnap.data()!.walkerUid !== user.uid || paymentSnap.data()!.purpose !== "WALKER_DEPOSIT") {
        throw new HttpError(403, "Order does not match this walker deposit.");
      }
      await markWalkerDepositPaid({
        uid: user.uid,
        orderId: storedOrderId,
        paymentId,
      });
      res.status(200).json({
        success: true,
        verified: true,
        paymentStatus: "PAID",
      });
      return;
    }

    if (!bookingId) {
      throw new HttpError(400, "bookingId is required.");
    }
    const user = await requireUser(bearerToken(req));
    if (paymentSnap.data()!.customerId !== user.uid || paymentSnap.data()!.bookingId !== bookingId) {
      throw new HttpError(403, "Order does not match this customer booking.");
    }
    await markBookingPaid({
      bookingId,
      orderId: storedOrderId,
      paymentId,
      method: String(body.method ?? paymentSnap.data()!.method ?? ""),
      actor: "system:razorpay-verify",
      reason: `Payment ${paymentId} verified via Razorpay signature.`,
    });

    res.status(200).json({
      success: true,
      verified: true,
      bookingId,
      paymentStatus: bookingId ? "PAID" : "VERIFIED",
    });
  } catch (error) {
    sendError(res, error);
  }
}
