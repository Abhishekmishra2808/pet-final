import type { VercelRequest, VercelResponse } from "@vercel/node";
import { razorpayKeys } from "../lib/firebase";
import { sendError } from "../lib/http";
import { applyCors } from "../lib/cors";

export default function handler(_req: VercelRequest, res: VercelResponse) {
  try {
    applyCors(res);
    const { keyId } = razorpayKeys();
    res.status(200).json({ key_id: keyId });
  } catch (error) {
    sendError(res, error);
  }
}
