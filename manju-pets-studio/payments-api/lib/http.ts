import type { VercelRequest, VercelResponse } from "@vercel/node";

export class HttpError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

export function sendError(res: VercelResponse, error: unknown) {
  if (error instanceof HttpError) {
    res.status(error.status).json({ error: error.message });
    return;
  }
  const message = error instanceof Error ? error.message : "Unexpected server error.";
  res.status(500).json({ error: message });
}

export function requirePost(req: VercelRequest) {
  if (req.method !== "POST") {
    throw new HttpError(405, "POST required.");
  }
}

export function readJson(req: VercelRequest): Record<string, unknown> {
  if (req.body && typeof req.body === "object") {
    return req.body as Record<string, unknown>;
  }
  if (typeof req.body === "string" && req.body.trim()) {
    return JSON.parse(req.body) as Record<string, unknown>;
  }
  return {};
}

export function bearerToken(req: VercelRequest): string {
  const header = String(req.headers.authorization ?? "");
  if (!header.startsWith("Bearer ")) {
    throw new HttpError(401, "Authentication required.");
  }
  return header.slice("Bearer ".length).trim();
}

export async function readRawBody(req: VercelRequest): Promise<Buffer> {
  const chunks: Buffer[] = [];
  for await (const chunk of req) {
    chunks.push(Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk));
  }
  return Buffer.concat(chunks);
}
