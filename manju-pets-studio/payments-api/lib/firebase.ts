import { applicationDefault, cert, getApps, initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { HttpError } from "./http";

function requiredEnv(name: string): string {
  const value = process.env[name]?.trim() ?? "";
  if (!value) throw new HttpError(500, `${name} is not configured on the payment server.`);
  return value;
}

function optionalEnv(name: string): string {
  return process.env[name]?.trim() ?? "";
}

export function getAdminApp() {
  if (getApps().length) return getApps()[0]!;
  const projectId = optionalEnv("FIREBASE_PROJECT_ID") || "manju-pets-studio";
  const clientEmail = optionalEnv("FIREBASE_CLIENT_EMAIL");
  const privateKey = optionalEnv("FIREBASE_PRIVATE_KEY").replace(/\\n/g, "\n");
  if (clientEmail && privateKey) {
    return initializeApp({
      credential: cert({ projectId, clientEmail, privateKey }),
    });
  }
  return initializeApp({
    credential: applicationDefault(),
    projectId,
  });
}

export function db() {
  getAdminApp();
  return getFirestore();
}

export async function requireUser(idToken: string) {
  getAdminApp();
  try {
    return await getAuth().verifyIdToken(idToken);
  } catch {
    throw new HttpError(401, "Sign-in token is invalid or expired.");
  }
}

export async function requireAdmin(idToken: string) {
  const decoded = await requireUser(idToken);
  const snap = await db().collection("users").doc(decoded.uid).get();
  const data = snap.data() ?? {};
  if (!snap.exists || data.role !== "ADMIN" || data.disabled === true) {
    throw new HttpError(403, "Admin privileges required.");
  }
  return decoded;
}

export function razorpayKeys() {
  return {
    keyId: requiredEnv("RAZORPAY_KEY_ID"),
    keySecret: requiredEnv("RAZORPAY_KEY_SECRET"),
  };
}

export function razorpayConfig() {
  return {
    ...razorpayKeys(),
    webhookSecret: requiredEnv("RAZORPAY_WEBHOOK_SECRET"),
  };
}
