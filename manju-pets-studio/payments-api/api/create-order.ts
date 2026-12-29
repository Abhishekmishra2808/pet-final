import type { VercelRequest, VercelResponse } from "@vercel/node";
import { FieldValue } from "firebase-admin/firestore";
import { db, razorpayKeys, requireUser } from "../lib/firebase";
import { bearerToken, HttpError, readJson, requirePost, sendError } from "../lib/http";
import { loadPayableBooking } from "../lib/payments";
import { createRazorpayOrder } from "../lib/razorpay";
import { loadApprovedWalkerApplication, WALKER_DEPOSIT_PAISE } from "../lib/walkerDeposit";
import { handleOptions } from "../lib/cors";

const MIN_AMOUNT_PAISE = 100;

function uniqueReceipt(prefix: string, id: string): string {
  return `${prefix}_${id.replace(/[^a-zA-Z0-9]/g, "").slice(0, 18)}_${Date.now()}`.slice(0, 40);
}

export default async function handler(req: VercelRequest, res: VercelResponse) {
  try {
    if (handleOptions(req, res)) return;
    requirePost(req);
    const body = readJson(req);
    const bookingId = String(body.bookingId ?? "").trim();
    const purpose = String(body.purpose ?? "").trim().toUpperCase();
    const { keyId } = razorpayKeys();

    let amount = 0;
    let currency = "INR";
    let receipt = "";
    let customerId = "";
    let method = "";
    let bookingRef: Awaited<ReturnType<typeof loadPayableBooking>>["bookingRef"] | null = null;
    let prefillEmail = "";

    if (purpose === "WALKER_DEPOSIT") {
      const user = await requireUser(bearerToken(req));
      const { applicationRef } = await loadApprovedWalkerApplication(user.uid);
      amount = WALKER_DEPOSIT_PAISE;
      currency = "INR";
      receipt = uniqueReceipt("walk", user.uid);
      customerId = user.uid;
      method = "WALKER_DEPOSIT";
      prefillEmail = user.email ?? "";
      const order = await createRazorpayOrder({
        amount,
        currency,
        receipt: receipt.slice(0, 40),
        notes: { purpose: "WALKER_DEPOSIT", walkerUid: user.uid },
      });
      const now = FieldValue.serverTimestamp();
      await db().collection("payments").doc(String(order.id)).set({
        purpose: "WALKER_DEPOSIT",
        walkerUid: user.uid,
        customerId: user.uid,
        bookingId: "",
        razorpayOrderId: order.id,
        razorpayPaymentId: "",
        amountMinorUnits: order.amount,
        currencyCode: order.currency,
        method,
        status: "CREATED",
        createdAt: now,
        updatedAt: now,
      });
      await applicationRef.update({
        razorpayOrderId: order.id,
        updatedAt: now,
      });
      res.status(200).json({
        order_id: order.id,
        amount: order.amount,
        currency: order.currency,
        razorpayKeyId: keyId,
        razorpayOrderId: order.id,
        amountMinorUnits: order.amount,
        currencyCode: order.currency,
        bookingId: "",
        prefillEmail,
      });
      return;
    }

    if (!bookingId) {
      throw new HttpError(400, "bookingId is required.");
    }
    const user = await requireUser(bearerToken(req));
    const payable = await loadPayableBooking(bookingId, user.uid);
    amount = payable.amountMinorUnits;
    currency = payable.currencyCode;
    receipt = uniqueReceipt("mps", bookingId);
    customerId = user.uid;
    method = payable.method;
    bookingRef = payable.bookingRef;
    prefillEmail = user.email ?? "";

    if (!Number.isFinite(amount) || amount < MIN_AMOUNT_PAISE) {
      throw new HttpError(400, "Amount must be at least 100 paise.");
    }

    const order = await createRazorpayOrder({
      amount: Math.round(amount),
      currency,
      receipt: receipt.slice(0, 40),
      notes: bookingId ? { bookingId, customerId, method } : undefined,
    });

    if (bookingRef && bookingId) {
      const now = FieldValue.serverTimestamp();
      await db().collection("payments").doc(String(order.id)).set({
        bookingId,
        customerId,
        razorpayOrderId: order.id,
        razorpayPaymentId: "",
        amountMinorUnits: order.amount,
        currencyCode: order.currency,
        method,
        status: "CREATED",
        createdAt: now,
        updatedAt: now,
      });
      await bookingRef.update({
        razorpayOrderId: order.id,
        updatedAt: now,
      });
    }

    res.status(200).json({
      order_id: order.id,
      amount: order.amount,
      currency: order.currency,
      razorpayKeyId: keyId,
      razorpayOrderId: order.id,
      amountMinorUnits: order.amount,
      currencyCode: order.currency,
      bookingId,
      prefillEmail,
    });
  } catch (error) {
    sendError(res, error);
  }
}
