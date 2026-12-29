import Razorpay from "razorpay";
import { razorpayKeys } from "./firebase";
import { HttpError } from "./http";

export function razorpayClient() {
  const { keyId, keySecret } = razorpayKeys();
  return new Razorpay({
    key_id: keyId,
    key_secret: keySecret,
  });
}

export async function createRazorpayOrder(params: {
  amount: number;
  currency: string;
  receipt: string;
  notes?: Record<string, string>;
}) {
  try {
    return await razorpayClient().orders.create({
      amount: params.amount,
      currency: params.currency,
      receipt: params.receipt,
      notes: params.notes,
    });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unable to create Razorpay order.";
    throw new HttpError(500, message);
  }
}

export async function callRazorpayApi<T>(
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
    throw new HttpError(500, `Razorpay API error (${response.status}).`);
  }
  return json as T;
}
