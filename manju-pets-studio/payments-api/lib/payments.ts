import { FieldValue } from "firebase-admin/firestore";
import { db } from "./firebase";
import { HttpError } from "./http";

const ONLINE_METHODS = new Set(["UPI", "CARD"]);

export async function loadPayableBooking(bookingId: string, customerId: string) {
  const bookingRef = db().collection("bookings").doc(bookingId);
  const bookingSnap = await bookingRef.get();
  if (!bookingSnap.exists) throw new HttpError(404, "Booking not found.");
  const booking = bookingSnap.data()!;
  if (String(booking.customerId ?? "") !== customerId) {
    throw new HttpError(403, "Only the booking owner can pay.");
  }
  if (String(booking.paymentStatus ?? "") === "PAID") {
    throw new HttpError(409, "This booking is already paid.");
  }
  const picked = ["CONFIRMED", "ASSIGNED", "PAYMENT_PENDING", "IN_PROGRESS", "COMPLETED"];
  if (!picked.includes(String(booking.status ?? ""))) {
    throw new HttpError(409, "Payment opens after the booking is confirmed.");
  }
  if (!["UNPAID", "CHARGE_REQUESTED", "SUBMITTED"].includes(String(booking.paymentStatus ?? "UNPAID"))) {
    throw new HttpError(409, "This booking is not ready for payment.");
  }
  const method = String(booking.paymentMethod ?? "").toUpperCase();
  if (!ONLINE_METHODS.has(method)) {
    throw new HttpError(409, "This booking is set to cash. Pay cash to the studio.");
  }
  if (String(booking.paymentStatus ?? "") === "UNPAID" && String(booking.status ?? "") === "REQUESTED") {
    throw new HttpError(409, "Payment opens after the booking is accepted.");
  }
  const amountMinorUnits = Number(booking.amountMinorUnits ?? 0);
  const currencyCode = String(booking.currencyCode ?? "INR");
  if (!Number.isFinite(amountMinorUnits) || amountMinorUnits <= 0) {
    throw new HttpError(409, "Booking amount is invalid.");
  }
  return { bookingRef, booking, amountMinorUnits, currencyCode, method };
}

export async function markBookingPaid(params: {
  bookingId: string;
  orderId: string;
  paymentId: string;
  method: string;
  actor: string;
  reason: string;
}) {
  const bookingRef = db().collection("bookings").doc(params.bookingId);
  const paymentRef = db().collection("payments").doc(params.orderId);

  await db().runTransaction(async (tx) => {
    const bookingSnap = await tx.get(bookingRef);
    const paymentSnap = await tx.get(paymentRef);
    if (!bookingSnap.exists || !paymentSnap.exists) {
      throw new HttpError(404, "Booking or payment record missing.");
    }
    const booking = bookingSnap.data()!;
    const payment = paymentSnap.data()!;
    if (payment.status === "CAPTURED" && booking.paymentStatus === "PAID") {
      return;
    }
    const now = FieldValue.serverTimestamp();
    tx.update(paymentRef, {
      razorpayPaymentId: params.paymentId,
      method: params.method || payment.method || booking.paymentMethod || "",
      status: "CAPTURED",
      verifiedAt: now,
      updatedAt: now,
    });
    tx.update(bookingRef, {
      paymentStatus: "PAID",
      paymentReference: params.paymentId,
      razorpayOrderId: params.orderId,
      razorpayPaymentId: params.paymentId,
      updatedAt: now,
    });
    const historyRef = db().collection("booking_status_history").doc();
    tx.set(historyRef, {
      bookingId: params.bookingId,
      customerId: String(booking.customerId ?? ""),
      staffId: String(booking.assignedStaffId ?? ""),
      previousStatus: String(booking.status ?? ""),
      newStatus: String(booking.status ?? ""),
      changedBy: params.actor,
      reason: params.reason,
      createdAt: now,
    });
  });
}
