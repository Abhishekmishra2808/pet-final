import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue } from "firebase-admin/firestore";
import { db, razorpayConfig, requireAdmin } from "../lib/firebase";
import { bearerToken, HttpError, readJson, requirePost, sendError } from "../lib/http";
import { callRazorpayApi } from "../lib/razorpay";
import { handleOptions } from "../lib/cors";

export default async function handler(req: VercelRequest, res: VercelResponse) {
  try {
    if (handleOptions(req, res)) return;
    requirePost(req);
    const admin = await requireAdmin(bearerToken(req));
    const body = readJson(req);
    const orderId = String(body.orderId ?? "").trim();
    const reason = String(body.reason ?? "").trim();
    if (!orderId || !reason) throw new HttpError(400, "orderId and reason are required.");

    const paymentRef = db().collection("payments").doc(orderId);
    const paymentSnap = await paymentRef.get();
    if (!paymentSnap.exists) throw new HttpError(404, "Payment record not found.");
    const payment = paymentSnap.data()!;
    if (payment.status !== "CAPTURED" || !payment.razorpayPaymentId) {
      throw new HttpError(409, "Only captured Razorpay payments can be refunded.");
    }

    const { keyId, keySecret } = razorpayConfig();
    const refund = await callRazorpayApi<{ id: string; amount: number; currency: string; status: string }>(
      `/payments/${payment.razorpayPaymentId}/refund`,
      "POST",
      keyId,
      keySecret,
      {
        amount: Number(payment.amountMinorUnits),
        notes: { bookingId: payment.bookingId, reason, initiatedBy: admin.uid },
      },
    );

    const now = FieldValue.serverTimestamp();
    await db().collection("refunds").doc(refund.id).set({
      paymentId: orderId,
      bookingId: payment.bookingId,
      razorpayRefundId: refund.id,
      amountMinorUnits: refund.amount,
      currencyCode: refund.currency,
      reason,
      status: refund.status || "PENDING",
      initiatedBy: admin.uid,
      createdAt: now,
      updatedAt: now,
    });
    await paymentRef.update({ status: "REFUND_PENDING", updatedAt: now });
    await db().collection("bookings").doc(String(payment.bookingId)).update({
      status: "REFUND_PENDING",
      updatedAt: now,
    });
    await db().collection("admin_audit_logs").add({
      actorUid: admin.uid,
      action: "INITIATE_REFUND",
      targetCollection: "refunds",
      targetId: refund.id,
      summary: `Initiated Razorpay refund ${refund.id} for booking ${payment.bookingId}: ${reason}`,
      createdAt: now,
    });

    res.status(200).json({ refundId: refund.id, status: refund.status });
  } catch (error) {
    sendError(res, error);
  }
}
