import * as admin from "firebase-admin";
import { onCall, onRequest, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { verifyCheckoutSignature, verifyWebhookSignature } from "./razorpayCrypto";

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.firestore();

const RAZORPAY_KEY_ID = defineSecret("RAZORPAY_KEY_ID");
const RAZORPAY_KEY_SECRET = defineSecret("RAZORPAY_KEY_SECRET");
const RAZORPAY_WEBHOOK_SECRET = defineSecret("RAZORPAY_WEBHOOK_SECRET");

const PAYABLE_STATUSES = new Set(["APPROVED", "ASSIGNED", "PAYMENT_PENDING"]);

async function callRazorpayApi<T>(
  path: string,
  method: "POST" | "GET",
  keyId: string,
  keySecret: string,
  body?: Record<string, unknown>,
): Promise<T> {
  const authHeader = Buffer.from(`${keyId}:${keySecret}`).toString("base64");
  const response = await fetch(`https://api.razorpay.com/v1${path}`, {
    method,
    headers: {
      Authorization: `Basic ${authHeader}`,
      "Content-Type": "application/json",
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const json = (await response.json()) as Record<string, unknown>;
  if (!response.ok) {
    throw new HttpsError("internal", `Razorpay API error (${response.status}): ${JSON.stringify(json)}`);
  }
  return json as T;
}

async function computeTrustedBookingAmount(bookingData: admin.firestore.DocumentData): Promise<{
  amountMinorUnits: number;
  currencyCode: string;
}> {
  const serviceId = String(bookingData.serviceId ?? "");
  const serviceSnap = await db.collection("services").doc(serviceId).get();
  if (!serviceSnap.exists) {
    throw new HttpsError("failed-precondition", "Referenced service does not exist.");
  }
  const serviceData = serviceSnap.data()!;
  let baseAmount = Number(serviceData.priceMinorUnits ?? 0);
  let currencyCode = String(serviceData.currencyCode ?? "INR");

  const packageId = String(bookingData.packageId ?? "");
  if (packageId) {
    const packSnap = await db.collection("service_packages").doc(packageId).get();
    if (packSnap.exists) {
      baseAmount = Number(packSnap.data()!.priceMinorUnits ?? baseAmount);
      currencyCode = String(packSnap.data()!.currencyCode ?? currencyCode);
    }
  }

  let addonsTotal = 0;
  const addonIds = Array.isArray(bookingData.addonIds) ? (bookingData.addonIds as string[]) : [];
  for (const addonId of addonIds) {
    const addonSnap = await db.collection("service_addons").doc(addonId).get();
    if (addonSnap.exists) {
      addonsTotal += Number(addonSnap.data()!.priceMinorUnits ?? 0);
    }
  }

  const total = Math.max(0, Math.round(baseAmount + addonsTotal));
  if (total <= 0) {
    throw new HttpsError("failed-precondition", "Calculated payable amount must be positive.");
  }
  return { amountMinorUnits: total, currencyCode };
}

async function writeNotification(userId: string, title: string, body: string, bookingId: string) {
  if (!userId) return;
  await db.collection("notifications").add({
    userId,
    title,
    body,
    bookingId,
    read: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
}

async function confirmBookingIdempotently(params: {
  bookingId: string;
  orderId: string;
  paymentId: string;
  method: string;
  actor: string;
  reason: string;
}) {
  const bookingRef = db.collection("bookings").doc(params.bookingId);
  const paymentRef = db.collection("payments").doc(params.orderId);

  const result = await db.runTransaction(async (tx) => {
    const bookingSnap = await tx.get(bookingRef);
    const paymentSnap = await tx.get(paymentRef);
    if (!bookingSnap.exists || !paymentSnap.exists) {
      throw new HttpsError("not-found", "Booking or payment record missing.");
    }
    const booking = bookingSnap.data()!;
    const payment = paymentSnap.data()!;

    // Idempotent guard: already confirmed & captured.
    if (payment.status === "CAPTURED" && booking.status === "CONFIRMED") {
      return { alreadyConfirmed: true, customerId: String(booking.customerId ?? ""), staffId: String(booking.assignedStaffId ?? "") };
    }

    const now = admin.firestore.FieldValue.serverTimestamp();
    tx.update(paymentRef, {
      razorpayPaymentId: params.paymentId,
      method: params.method || payment.method || "",
      status: "CAPTURED",
      verifiedAt: now,
      updatedAt: now,
    });

    tx.update(bookingRef, {
      status: "CONFIRMED",
      paymentStatus: "PAID",
      razorpayOrderId: params.orderId,
      razorpayPaymentId: params.paymentId,
      updatedAt: now,
    });

    const assignRef = db.collection("booking_assignments").doc(params.bookingId);
    const assignSnap = await tx.get(assignRef);
    if (assignSnap.exists) {
      tx.update(assignRef, { bookingStatus: "CONFIRMED", updatedAt: now });
    }

    const historyRef = db.collection("booking_status_history").doc();
    tx.set(historyRef, {
      bookingId: params.bookingId,
      customerId: String(booking.customerId ?? ""),
      staffId: String(booking.assignedStaffId ?? ""),
      previousStatus: String(booking.status ?? ""),
      newStatus: "CONFIRMED",
      changedBy: params.actor,
      reason: params.reason,
      createdAt: now,
    });

    return { alreadyConfirmed: false, customerId: String(booking.customerId ?? ""), staffId: String(booking.assignedStaffId ?? "") };
  });

  if (!result.alreadyConfirmed) {
    await writeNotification(
      result.customerId,
      "Payment Confirmed",
      `Your booking #${params.bookingId} is now confirmed.`,
      params.bookingId,
    );
    if (result.staffId) {
      await writeNotification(
        result.staffId,
        "Confirmed Booking Ready",
        `Customer payment verified for booking #${params.bookingId}.`,
        params.bookingId,
      );
    }
  }
}

/**
 * 1. Creates a Razorpay Order for an approved/assigned customer booking using server-trusted pricing.
 */
export const createRazorpayOrder = onCall(
  { secrets: [RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET] },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");

    const bookingId = String(request.data?.bookingId ?? "").trim();
    if (!bookingId) throw new HttpsError("invalid-argument", "bookingId is required.");

    const bookingRef = db.collection("bookings").doc(bookingId);
    const bookingSnap = await bookingRef.get();
    if (!bookingSnap.exists) throw new HttpsError("not-found", "Booking not found.");
    const booking = bookingSnap.data()!;

    if (booking.customerId !== uid) {
      throw new HttpsError("permission-denied", "Only the booking owner can initiate payment.");
    }
    if (booking.paymentStatus === "PAID" || booking.status === "CONFIRMED") {
      throw new HttpsError("already-exists", "Booking is already paid and confirmed.");
    }
    if (!PAYABLE_STATUSES.has(String(booking.status ?? ""))) {
      throw new HttpsError("failed-precondition", `Booking in status ${booking.status} cannot be paid yet.`);
    }

    const { amountMinorUnits, currencyCode } = await computeTrustedBookingAmount(booking);

    const order = await callRazorpayApi<{ id: string; amount: number; currency: string }>(
      "/orders",
      "POST",
      RAZORPAY_KEY_ID.value(),
      RAZORPAY_KEY_SECRET.value(),
      {
        amount: amountMinorUnits,
        currency: currencyCode,
        receipt: `mps_${bookingId.slice(0, 32)}`,
        notes: { bookingId, customerId: uid },
      },
    );

    const now = admin.firestore.FieldValue.serverTimestamp();
    await db.collection("payments").doc(order.id).set({
      bookingId,
      customerId: uid,
      razorpayOrderId: order.id,
      razorpayPaymentId: "",
      amountMinorUnits: order.amount,
      currencyCode: order.currency,
      method: "",
      status: "CREATED",
      createdAt: now,
      updatedAt: now,
    });

    await bookingRef.update({
      status: "PAYMENT_PENDING",
      amountMinorUnits: order.amount,
      currencyCode: order.currency,
      razorpayOrderId: order.id,
      updatedAt: now,
    });

    return {
      razorpayKeyId: RAZORPAY_KEY_ID.value(),
      razorpayOrderId: order.id,
      amountMinorUnits: order.amount,
      currencyCode: order.currency,
      bookingId,
    };
  },
);

/**
 * 2. Verifies Razorpay Standard Checkout payment signature and confirms booking atomically.
 */
export const verifyRazorpayPayment = onCall(
  { secrets: [RAZORPAY_KEY_SECRET] },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");

    const bookingId = String(request.data?.bookingId ?? "").trim();
    const orderId = String(request.data?.razorpayOrderId ?? "").trim();
    const paymentId = String(request.data?.razorpayPaymentId ?? "").trim();
    const signature = String(request.data?.razorpaySignature ?? "").trim();

    const valid = verifyCheckoutSignature({
      orderId,
      paymentId,
      signature,
      keySecret: RAZORPAY_KEY_SECRET.value(),
    });
    if (!valid) {
      throw new HttpsError("permission-denied", "Invalid Razorpay payment signature.");
    }

    const paymentSnap = await db.collection("payments").doc(orderId).get();
    if (!paymentSnap.exists || paymentSnap.data()!.customerId !== uid || paymentSnap.data()!.bookingId !== bookingId) {
      throw new HttpsError("permission-denied", "Order does not match this customer booking.");
    }

    await confirmBookingIdempotently({
      bookingId,
      orderId,
      paymentId,
      method: String(request.data?.method ?? ""),
      actor: "system:razorpay-verify",
      reason: `Payment ${paymentId} verified via Razorpay signature.`,
    });

    return { verified: true, bookingId, status: "CONFIRMED" };
  },
);

/**
 * 3. Idempotent Razorpay Webhook handler confirming payment.captured, payment.failed, refund.processed.
 */
export const razorpayWebhook = onRequest(
  { secrets: [RAZORPAY_WEBHOOK_SECRET] },
  async (req, res) => {
    const signature = String(req.header("x-razorpay-signature") ?? "");
    const eventId = String(req.header("x-razorpay-event-id") ?? "");
    const rawBody = req.rawBody ?? Buffer.from(JSON.stringify(req.body ?? {}));

    const valid = verifyWebhookSignature({
      rawBody,
      signature,
      webhookSecret: RAZORPAY_WEBHOOK_SECRET.value(),
    });
    if (!valid) {
      res.status(400).json({ error: "Invalid webhook signature" });
      return;
    }

    if (eventId) {
      const eventRef = db.collection("webhook_events").doc(eventId);
      const seen = await eventRef.get();
      if (seen.exists) {
        res.status(200).json({ status: "duplicate_ignored" });
        return;
      }
      await eventRef.set({
        eventId,
        event: String(req.body?.event ?? ""),
        receivedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }

    const eventType = String(req.body?.event ?? "");
    const paymentEntity = req.body?.payload?.payment?.entity;
    const refundEntity = req.body?.payload?.refund?.entity;

    if (eventType === "payment.captured" && paymentEntity) {
      const orderId = String(paymentEntity.order_id ?? "");
      const paymentId = String(paymentEntity.id ?? "");
      const method = String(paymentEntity.method ?? "");
      const paymentSnap = await db.collection("payments").doc(orderId).get();
      if (paymentSnap.exists) {
        await confirmBookingIdempotently({
          bookingId: String(paymentSnap.data()!.bookingId ?? ""),
          orderId,
          paymentId,
          method,
          actor: "system:razorpay-webhook",
          reason: `Confirmed via Razorpay webhook ${eventId || paymentId}.`,
        });
      }
    } else if (eventType === "payment.failed" && paymentEntity) {
      const orderId = String(paymentEntity.order_id ?? "");
      const paymentRef = db.collection("payments").doc(orderId);
      const snap = await paymentRef.get();
      if (snap.exists && snap.data()!.status !== "CAPTURED") {
        await paymentRef.update({
          status: "FAILED",
          razorpayPaymentId: String(paymentEntity.id ?? ""),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        });
        await writeNotification(
          String(snap.data()!.customerId ?? ""),
          "Payment Failed",
          "Your payment could not be completed. You can retry payment from Booking Details.",
          String(snap.data()!.bookingId ?? ""),
        );
      }
    } else if (eventType === "refund.processed" && refundEntity) {
      const refundId = String(refundEntity.id ?? "");
      const refundRef = db.collection("refunds").doc(refundId);
      const snap = await refundRef.get();
      if (snap.exists) {
        const bookingId = String(snap.data()!.bookingId ?? "");
        const now = admin.firestore.FieldValue.serverTimestamp();
        await refundRef.update({ status: "PROCESSED", updatedAt: now });
        if (bookingId) {
          await db.collection("bookings").doc(bookingId).update({ status: "REFUNDED", updatedAt: now });
        }
      }
    }

    res.status(200).json({ status: "ok" });
  },
);

/**
 * 4. Admin-only Razorpay Refund initiation.
 */
export const initiateRazorpayRefund = onCall(
  { secrets: [RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET] },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Admin sign-in required.");

    const userSnap = await db.collection("users").doc(uid).get();
    if (!userSnap.exists || userSnap.data()!.role !== "ADMIN" || userSnap.data()!.disabled === true) {
      throw new HttpsError("permission-denied", "Admin privileges required.");
    }

    const orderId = String(request.data?.orderId ?? "").trim();
    const reason = String(request.data?.reason ?? "").trim();
    if (!orderId || !reason) throw new HttpsError("invalid-argument", "orderId and reason are required.");

    const paymentRef = db.collection("payments").doc(orderId);
    const paymentSnap = await paymentRef.get();
    if (!paymentSnap.exists) throw new HttpsError("not-found", "Payment record not found.");
    const payment = paymentSnap.data()!;
    if (payment.status !== "CAPTURED" || !payment.razorpayPaymentId) {
      throw new HttpsError("failed-precondition", "Only captured payments can be refunded.");
    }

    const refund = await callRazorpayApi<{ id: string; amount: number; currency: string; status: string }>(
      `/payments/${payment.razorpayPaymentId}/refund`,
      "POST",
      RAZORPAY_KEY_ID.value(),
      RAZORPAY_KEY_SECRET.value(),
      {
        amount: Number(payment.amountMinorUnits),
        notes: { bookingId: payment.bookingId, reason, initiatedBy: uid },
      },
    );

    const now = admin.firestore.FieldValue.serverTimestamp();
    await db.collection("refunds").doc(refund.id).set({
      paymentId: orderId,
      bookingId: payment.bookingId,
      razorpayRefundId: refund.id,
      amountMinorUnits: refund.amount,
      currencyCode: refund.currency,
      reason,
      status: refund.status || "PENDING",
      initiatedBy: uid,
      createdAt: now,
      updatedAt: now,
    });

    await paymentRef.update({ status: "REFUND_PENDING", updatedAt: now });
    await db.collection("bookings").doc(String(payment.bookingId)).update({
      status: "REFUND_PENDING",
      updatedAt: now,
    });
    await db.collection("admin_audit_logs").add({
      actorUid: uid,
      action: "INITIATE_REFUND",
      targetCollection: "refunds",
      targetId: refund.id,
      summary: `Initiated Razorpay refund ${refund.id} for booking ${payment.bookingId}: ${reason}`,
      createdAt: now,
    });

    return { refundId: refund.id, status: refund.status };
  },
);
