import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
import { extname, join } from "node:path";
import { fileURLToPath } from "node:url";
import crypto from "node:crypto";
import Razorpay from "razorpay";
import { cert, getApps, initializeApp, applicationDefault } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore } from "firebase-admin/firestore";

const root = fileURLToPath(new URL(".", import.meta.url));
const port = Number(process.env.PORT || 3000);
const keyId = process.env.RAZORPAY_KEY_ID || "";
const keySecret = process.env.RAZORPAY_KEY_SECRET || "";
const ONLINE_METHODS = new Set(["UPI", "CARD"]);
const PICKED = new Set(["CONFIRMED", "ASSIGNED", "PAYMENT_PENDING", "IN_PROGRESS", "COMPLETED"]);

function send(res, status, body, type = "application/json") {
  res.writeHead(status, {
    "Content-Type": type,
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Headers": "Content-Type, Authorization",
    "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
  });
  res.end(typeof body === "string" ? body : JSON.stringify(body));
}

async function readBody(req) {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  const raw = Buffer.concat(chunks).toString("utf8");
  return raw ? JSON.parse(raw) : {};
}

function hmac(orderId, paymentId) {
  return crypto.createHmac("sha256", keySecret).update(`${orderId}|${paymentId}`).digest("hex");
}

function signaturesMatch(expected, provided) {
  const a = Buffer.from(expected.trim().toLowerCase(), "utf8");
  const b = Buffer.from(String(provided || "").trim().toLowerCase(), "utf8");
  return a.length > 0 && a.length === b.length && crypto.timingSafeEqual(a, b);
}

function uniqueReceipt(prefix, id) {
  return `${prefix}_${String(id).replace(/[^a-zA-Z0-9]/g, "").slice(0, 18)}_${Date.now()}`.slice(0, 40);
}

function getAdminApp() {
  if (getApps().length) return getApps()[0];
  const projectId = process.env.FIREBASE_PROJECT_ID || "manju-pets-studio";
  const clientEmail = process.env.FIREBASE_CLIENT_EMAIL || "";
  const privateKey = (process.env.FIREBASE_PRIVATE_KEY || "").replace(/\\n/g, "\n");
  if (clientEmail && privateKey) {
    return initializeApp({ credential: cert({ projectId, clientEmail, privateKey }) });
  }
  return initializeApp({ credential: applicationDefault(), projectId });
}

function db() {
  getAdminApp();
  return getFirestore();
}

async function requireUser(req) {
  const header = String(req.headers.authorization || "");
  if (!header.startsWith("Bearer ")) {
    const error = new Error("Authentication required.");
    error.status = 401;
    throw error;
  }
  getAdminApp();
  try {
    return await getAuth().verifyIdToken(header.slice(7).trim());
  } catch {
    const error = new Error("Sign-in token is invalid or expired.");
    error.status = 401;
    throw error;
  }
}

async function loadPayableBooking(bookingId, customerId) {
  const bookingRef = db().collection("bookings").doc(bookingId);
  const snap = await bookingRef.get();
  if (!snap.exists) {
    const error = new Error("Booking not found.");
    error.status = 404;
    throw error;
  }
  const booking = snap.data();
  if (String(booking.customerId || "") !== customerId) {
    const error = new Error("Only the booking owner can pay.");
    error.status = 403;
    throw error;
  }
  if (String(booking.paymentStatus || "") === "PAID") {
    const error = new Error("This booking is already paid.");
    error.status = 409;
    throw error;
  }
  if (!PICKED.has(String(booking.status || ""))) {
    const error = new Error("Payment opens after the booking is confirmed.");
    error.status = 409;
    throw error;
  }
  const method = String(booking.paymentMethod || "").toUpperCase();
  if (!ONLINE_METHODS.has(method)) {
    const error = new Error("This booking is set to cash. Pay cash to the studio.");
    error.status = 409;
    throw error;
  }
  const amountMinorUnits = Number(booking.amountMinorUnits || 0);
  if (!Number.isFinite(amountMinorUnits) || amountMinorUnits < 100) {
    const error = new Error("Booking amount is invalid.");
    error.status = 409;
    throw error;
  }
  return { bookingRef, booking, amountMinorUnits, currencyCode: String(booking.currencyCode || "INR"), method };
}

async function markBookingPaid({ bookingId, orderId, paymentId, method }) {
  const bookingRef = db().collection("bookings").doc(bookingId);
  const paymentRef = db().collection("payments").doc(orderId);
  await db().runTransaction(async (tx) => {
    const bookingSnap = await tx.get(bookingRef);
    const paymentSnap = await tx.get(paymentRef);
    if (!bookingSnap.exists || !paymentSnap.exists) {
      const error = new Error("Booking or payment record missing.");
      error.status = 404;
      throw error;
    }
    const booking = bookingSnap.data();
    const payment = paymentSnap.data();
    if (payment.status === "CAPTURED" && booking.paymentStatus === "PAID") return;
    const now = FieldValue.serverTimestamp();
    tx.update(paymentRef, {
      razorpayPaymentId: paymentId,
      method: method || payment.method || booking.paymentMethod || "",
      status: "CAPTURED",
      verifiedAt: now,
      updatedAt: now,
    });
    tx.update(bookingRef, {
      paymentStatus: "PAID",
      paymentReference: paymentId,
      razorpayOrderId: orderId,
      razorpayPaymentId: paymentId,
      updatedAt: now,
    });
  });
}

async function markWalkerDepositPaid({ uid, orderId, paymentId }) {
  const applicationRef = db().collection("walker_applications").doc(uid);
  const userRef = db().collection("users").doc(uid);
  const staffRef = db().collection("staff").doc(uid);
  const paymentRef = db().collection("payments").doc(orderId);
  await db().runTransaction(async (tx) => {
    const applicationSnap = await tx.get(applicationRef);
    const userSnap = await tx.get(userRef);
    const paymentSnap = await tx.get(paymentRef);
    if (!applicationSnap.exists || !userSnap.exists) {
      const error = new Error("Walker application or user profile missing.");
      error.status = 404;
      throw error;
    }
    const application = applicationSnap.data();
    if (String(application.razorpayOrderId || "") !== orderId) {
      const error = new Error("Order does not match this walker application.");
      error.status = 403;
      throw error;
    }
    if (String(application.status || "") === "PAID") return;
    const now = FieldValue.serverTimestamp();
    tx.update(applicationRef, { status: "PAID", razorpayPaymentId: paymentId, updatedAt: now });
    if (paymentSnap.exists) {
      tx.update(paymentRef, { razorpayPaymentId: paymentId, status: "CAPTURED", verifiedAt: now, updatedAt: now });
    }
    tx.update(userRef, {
      role: "STAFF",
      displayName: String(application.fullName || userSnap.data().displayName || ""),
      updatedAt: now,
    });
    tx.set(staffRef, {
      userId: uid,
      email: String(application.email || userSnap.data().email || ""),
      displayName: String(application.fullName || ""),
      phone: String(application.mobileNumber || ""),
      staffRole: "WALKER",
      active: true,
      createdAt: now,
      updatedAt: now,
    }, { merge: true });
  });
}

const server = createServer(async (req, res) => {
  try {
    if (req.method === "OPTIONS") {
      send(res, 204, "");
      return;
    }

    if (req.url === "/api/health") {
      send(res, 200, { ok: true, razorpayConfigured: Boolean(keyId && keySecret) });
      return;
    }

    if (req.url === "/api/config") {
      if (!keyId) {
        send(res, 500, { error: "RAZORPAY_KEY_ID is not configured." });
        return;
      }
      send(res, 200, { key_id: keyId });
      return;
    }

    if (req.url === "/api/create-order" && req.method === "POST") {
      if (!keyId || !keySecret) {
        send(res, 500, { error: "Razorpay keys are not configured." });
        return;
      }
      const body = await readBody(req);
      const purpose = String(body.purpose || "").trim().toUpperCase();
      const razorpay = new Razorpay({ key_id: keyId, key_secret: keySecret });

      if (purpose === "WALKER_DEPOSIT") {
        const user = await requireUser(req);
        const applicationRef = db().collection("walker_applications").doc(user.uid);
        const applicationSnap = await applicationRef.get();
        if (!applicationSnap.exists) {
          send(res, 404, { error: "Walker application not found." });
          return;
        }
        const application = applicationSnap.data();
        if (String(application.status || "") === "PAID") {
          send(res, 409, { error: "The walker deposit is already paid." });
          return;
        }
        if (String(application.status || "") !== "APPROVED") {
          send(res, 409, { error: "Payment opens only after approval." });
          return;
        }
        const order = await razorpay.orders.create({
          amount: 200000,
          currency: "INR",
          receipt: uniqueReceipt("walk", user.uid),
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
          method: "WALKER_DEPOSIT",
          status: "CREATED",
          createdAt: now,
          updatedAt: now,
        });
        await applicationRef.update({ razorpayOrderId: order.id, updatedAt: now });
        send(res, 200, {
          order_id: order.id,
          amount: order.amount,
          currency: order.currency,
          razorpayKeyId: keyId,
          razorpayOrderId: order.id,
          amountMinorUnits: order.amount,
          currencyCode: order.currency,
          bookingId: "",
          prefillEmail: user.email || "",
        });
        return;
      }

      const bookingId = String(body.bookingId || "").trim();
      if (!bookingId) {
        send(res, 400, { error: "bookingId is required." });
        return;
      }
      const user = await requireUser(req);
      const payable = await loadPayableBooking(bookingId, user.uid);
      const order = await razorpay.orders.create({
        amount: payable.amountMinorUnits,
        currency: payable.currencyCode,
        receipt: uniqueReceipt("mps", bookingId),
        notes: { bookingId, customerId: user.uid, method: payable.method },
      });
      const now = FieldValue.serverTimestamp();
      await db().collection("payments").doc(String(order.id)).set({
        bookingId,
        customerId: user.uid,
        razorpayOrderId: order.id,
        razorpayPaymentId: "",
        amountMinorUnits: order.amount,
        currencyCode: order.currency,
        method: payable.method,
        status: "CREATED",
        createdAt: now,
        updatedAt: now,
      });
      await payable.bookingRef.update({ razorpayOrderId: order.id, updatedAt: now });
      send(res, 200, {
        order_id: order.id,
        amount: order.amount,
        currency: order.currency,
        razorpayKeyId: keyId,
        razorpayOrderId: order.id,
        amountMinorUnits: order.amount,
        currencyCode: order.currency,
        bookingId,
        prefillEmail: user.email || "",
      });
      return;
    }

    if (req.url === "/api/verify-payment" && req.method === "POST") {
      const body = await readBody(req);
      const bookingId = String(body.bookingId || "").trim();
      const purpose = String(body.purpose || "").trim().toUpperCase();
      const orderId = String(body.razorpay_order_id || body.razorpayOrderId || "").trim();
      const paymentId = String(body.razorpay_payment_id || body.razorpayPaymentId || "").trim();
      const signature = String(body.razorpay_signature || body.razorpaySignature || "").trim();
      if (!orderId || !paymentId || !signature) {
        send(res, 400, { error: "razorpay_order_id, razorpay_payment_id, and razorpay_signature are required." });
        return;
      }
      if (!signaturesMatch(hmac(orderId, paymentId), signature)) {
        send(res, 400, { error: "Payment signature mismatch." });
        return;
      }
      const user = await requireUser(req);
      const paymentSnap = await db().collection("payments").doc(orderId).get();
      if (purpose === "WALKER_DEPOSIT") {
        if (!paymentSnap.exists || paymentSnap.data().walkerUid !== user.uid) {
          send(res, 403, { error: "Order does not match this walker deposit." });
          return;
        }
        await markWalkerDepositPaid({ uid: user.uid, orderId, paymentId });
        send(res, 200, { success: true, verified: true, paymentStatus: "PAID" });
        return;
      }
      if (!bookingId || !paymentSnap.exists || paymentSnap.data().customerId !== user.uid || paymentSnap.data().bookingId !== bookingId) {
        send(res, 403, { error: "Order does not match this customer booking." });
        return;
      }
      await markBookingPaid({
        bookingId,
        orderId,
        paymentId,
        method: String(body.method || paymentSnap.data().method || ""),
      });
      send(res, 200, { success: true, verified: true, bookingId, paymentStatus: "PAID" });
      return;
    }

    const filePath = req.url === "/" ? "/index.html" : req.url;
    const safePath = join(root, "public", filePath.replace(/^\/+/, ""));
    const data = await readFile(safePath);
    const types = { ".html": "text/html", ".js": "text/javascript", ".css": "text/css" };
    send(res, 200, data.toString("utf8"), types[extname(safePath)] || "text/plain");
  } catch (error) {
    send(res, error.status || 500, { error: error instanceof Error ? error.message : "Server error." });
  }
});

server.listen(port, () => {
  console.log(`Payment server running at http://localhost:${port}`);
});
