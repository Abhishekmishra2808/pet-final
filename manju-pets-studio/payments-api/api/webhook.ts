import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue } from "firebase-admin/firestore";
import { verifyWebhookSignature } from "../lib/crypto";
import { db, razorpayConfig } from "../lib/firebase";
import { readRawBody, sendError } from "../lib/http";
import { markBookingPaid } from "../lib/payments";
import { markWalkerDepositPaid } from "../lib/walkerDeposit";

export const config = {
  api: {
    bodyParser: false,
  },
};

export default async function handler(req: VercelRequest, res: VercelResponse) {
  try {
    if (req.method !== "POST") {
      res.status(405).json({ error: "POST required." });
      return;
    }
    const rawBody = await readRawBody(req);
    const signature = String(req.headers["x-razorpay-signature"] ?? "");
    const eventId = String(req.headers["x-razorpay-event-id"] ?? "");
    const { webhookSecret } = razorpayConfig();
    if (!verifyWebhookSignature({ rawBody, signature, webhookSecret })) {
      res.status(400).json({ error: "Invalid webhook signature" });
      return;
    }

    const payload = JSON.parse(rawBody.toString("utf8")) as {
      event?: string;
      payload?: {
        payment?: { entity?: Record<string, unknown> };
        refund?: { entity?: Record<string, unknown> };
      };
    };

    if (eventId) {
      const eventRef = db().collection("webhook_events").doc(eventId);
      const seen = await eventRef.get();
      if (seen.exists) {
        res.status(200).json({ status: "duplicate_ignored" });
        return;
      }
      await eventRef.set({
        eventId,
        event: String(payload.event ?? ""),
        receivedAt: FieldValue.serverTimestamp(),
      });
    }

    const eventType = String(payload.event ?? "");
    const paymentEntity = payload.payload?.payment?.entity;
    const refundEntity = payload.payload?.refund?.entity;

    if (eventType === "payment.captured" && paymentEntity) {
      const orderId = String(paymentEntity.order_id ?? "");
      const paymentId = String(paymentEntity.id ?? "");
      const method = String(paymentEntity.method ?? "");
      const paymentSnap = await db().collection("payments").doc(orderId).get();
      if (paymentSnap.exists) {
        if (String(paymentSnap.data()!.purpose ?? "") === "WALKER_DEPOSIT") {
          await markWalkerDepositPaid({
            uid: String(paymentSnap.data()!.walkerUid ?? ""),
            orderId,
            paymentId,
          });
        } else {
          await markBookingPaid({
            bookingId: String(paymentSnap.data()!.bookingId ?? ""),
            orderId,
            paymentId,
            method,
            actor: "system:razorpay-webhook",
            reason: `Confirmed via Razorpay webhook ${eventId || paymentId}.`,
          });
        }
      }
    } else if (eventType === "payment.failed" && paymentEntity) {
      const orderId = String(paymentEntity.order_id ?? "");
      const paymentRef = db().collection("payments").doc(orderId);
      const snap = await paymentRef.get();
      if (snap.exists && snap.data()!.status !== "CAPTURED") {
        await paymentRef.update({
          status: "FAILED",
          razorpayPaymentId: String(paymentEntity.id ?? ""),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    } else if (eventType === "refund.processed" && refundEntity) {
      const refundId = String(refundEntity.id ?? "");
      const refundRef = db().collection("refunds").doc(refundId);
      const snap = await refundRef.get();
      if (snap.exists) {
        const bookingId = String(snap.data()!.bookingId ?? "");
        const now = FieldValue.serverTimestamp();
        await refundRef.update({ status: "PROCESSED", updatedAt: now });
        if (bookingId) {
          await db().collection("bookings").doc(bookingId).update({
            status: "REFUNDED",
            paymentStatus: "REFUNDED",
            updatedAt: now,
          });
        }
      }
    }

    res.status(200).json({ status: "ok" });
  } catch (error) {
    sendError(res, error);
  }
}
