import { FieldValue } from "firebase-admin/firestore";
import { db } from "./firebase";
import { HttpError } from "./http";

export const WALKER_DEPOSIT_PAISE = 200_000;

export async function loadApprovedWalkerApplication(uid: string) {
  const applicationRef = db().collection("walker_applications").doc(uid);
  const snap = await applicationRef.get();
  if (!snap.exists) throw new HttpError(404, "Walker application not found.");
  const application = snap.data()!;
  if (String(application.status ?? "") === "PAID") {
    throw new HttpError(409, "The walker deposit is already paid.");
  }
  if (String(application.status ?? "") !== "APPROVED") {
    throw new HttpError(409, "Payment opens only after admin approval.");
  }
  return { applicationRef, application };
}

export async function markWalkerDepositPaid(params: {
  uid: string;
  orderId: string;
  paymentId: string;
}) {
  const applicationRef = db().collection("walker_applications").doc(params.uid);
  const userRef = db().collection("users").doc(params.uid);
  const staffRef = db().collection("staff").doc(params.uid);
  const paymentRef = db().collection("payments").doc(params.orderId);

  await db().runTransaction(async (tx) => {
    const applicationSnap = await tx.get(applicationRef);
    const userSnap = await tx.get(userRef);
    const paymentSnap = await tx.get(paymentRef);
    if (!applicationSnap.exists || !userSnap.exists) {
      throw new HttpError(404, "Walker application or user profile missing.");
    }
    const application = applicationSnap.data()!;
    if (String(application.razorpayOrderId ?? "") !== params.orderId) {
      throw new HttpError(403, "Order does not match this walker application.");
    }
    if (String(application.status ?? "") === "PAID") return;
    if (String(application.status ?? "") !== "APPROVED") {
      throw new HttpError(409, "This walker application is not approved for payment.");
    }
    const now = FieldValue.serverTimestamp();
    tx.update(applicationRef, {
      status: "PAID",
      razorpayPaymentId: params.paymentId,
      updatedAt: now,
    });
    if (paymentSnap.exists) {
      tx.update(paymentRef, {
        razorpayPaymentId: params.paymentId,
        status: "CAPTURED",
        verifiedAt: now,
        updatedAt: now,
      });
    }
    tx.update(userRef, {
      role: "STAFF",
      displayName: String(application.fullName ?? userSnap.data()!.displayName ?? ""),
      updatedAt: now,
    });
    tx.set(staffRef, {
      userId: params.uid,
      email: String(application.email ?? userSnap.data()!.email ?? ""),
      displayName: String(application.fullName ?? ""),
      phone: String(application.mobileNumber ?? ""),
      staffRole: "WALKER",
      active: true,
      createdAt: now,
      updatedAt: now,
    }, { merge: true });
  });
}
