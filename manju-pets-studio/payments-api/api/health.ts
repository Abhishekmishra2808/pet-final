import type { VercelRequest, VercelResponse } from "@vercel/node";
import { applyCors } from "../lib/cors";

export default function handler(_req: VercelRequest, res: VercelResponse) {
  applyCors(res);
  res.status(200).json({
    ok: true,
    service: "manju-pets-payments",
    razorpayConfigured: Boolean(process.env.RAZORPAY_KEY_ID && process.env.RAZORPAY_KEY_SECRET),
  });
}
