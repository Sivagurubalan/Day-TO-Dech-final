/**
 * Shared security utilities for Day-2-Dech Gmail Security Backend.
 * - AES-256-GCM authenticated encryption for OAuth tokens stored in HttpOnly cookies.
 * - CSRF OAuth state generation & constant-time verification.
 * - Rate limiting & privacy-safe audit logging (never logs tokens, secrets, or email bodies).
 */
import crypto from "node:crypto";

const SESSION_COOKIE = "dtd_gmail_session";
const STATE_COOKIE = "dtd_oauth_state";
const MAX_COOKIE_AGE_SEC = 60 * 60 * 24 * 14; // 14 days

function getMasterKey() {
  const raw =
    process.env.TOKEN_ENCRYPTION_KEY ||
    process.env.SESSION_SECRET ||
    process.env.GOOGLE_CLIENT_SECRET ||
    "";
  if (!raw) {
    throw new Error(
      "Missing TOKEN_ENCRYPTION_KEY (or SESSION_SECRET / GOOGLE_CLIENT_SECRET) environment variable."
    );
  }
  return crypto.createHash("sha256").update(raw).digest(); // 32 bytes for AES-256-GCM
}

export function isGoogleOAuthConfigured() {
  return Boolean(process.env.GOOGLE_CLIENT_ID && process.env.GOOGLE_CLIENT_SECRET);
}

export function getRedirectUri(req) {
  if (process.env.GOOGLE_REDIRECT_URI) return process.env.GOOGLE_REDIRECT_URI;
  const proto = req.headers["x-forwarded-proto"] || "http";
  const host = req.headers["x-forwarded-host"] || req.headers.host || "localhost:3000";
  return `${proto}://${host}/api/auth/callback`;
}

export function encryptPayload(obj) {
  const key = getMasterKey();
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv("aes-256-gcm", key, iv);
  const plaintext = Buffer.from(JSON.stringify(obj), "utf8");
  const encrypted = Buffer.concat([cipher.update(plaintext), cipher.final()]);
  const tag = cipher.getAuthTag();
  return Buffer.concat([iv, tag, encrypted]).toString("base64url");
}

export function decryptPayload(token) {
  if (!token || typeof token !== "string") return null;
  try {
    const key = getMasterKey();
    const buf = Buffer.from(token, "base64url");
    if (buf.length < 28) return null;
    const iv = buf.subarray(0, 12);
    const tag = buf.subarray(12, 28);
    const data = buf.subarray(28);
    const decipher = crypto.createDecipheriv("aes-256-gcm", key, iv);
    decipher.setAuthTag(tag);
    const decrypted = Buffer.concat([decipher.update(data), decipher.final()]);
    return JSON.parse(decrypted.toString("utf8"));
  } catch {
    return null;
  }
}

export function parseCookies(req) {
  const header = req.headers?.cookie || "";
  const map = {};
  for (const part of header.split(";")) {
    const idx = part.indexOf("=");
    if (idx === -1) continue;
    const k = part.slice(0, idx).trim();
    const v = part.slice(idx + 1).trim();
    if (k) map[k] = decodeURIComponent(v);
  }
  return map;
}

function isSecureReq(req) {
  const proto = req.headers?.["x-forwarded-proto"] || "";
  const host = req.headers?.host || "";
  return proto === "https" || (!host.startsWith("localhost") && !host.startsWith("127.0.0.1"));
}

export function setCookie(res, req, name, value, maxAgeSec = MAX_COOKIE_AGE_SEC) {
  const parts = [
    `${name}=${encodeURIComponent(value)}`,
    `Path=/`,
    `HttpOnly`,
    `SameSite=Lax`,
    `Max-Age=${maxAgeSec}`,
  ];
  if (isSecureReq(req)) parts.push("Secure");
  const prev = res.getHeader("Set-Cookie");
  const next = prev ? (Array.isArray(prev) ? [...prev, parts.join("; ")] : [prev, parts.join("; ")]) : [parts.join("; ")];
  res.setHeader("Set-Cookie", next);
}

export function clearCookie(res, req, name) {
  setCookie(res, req, name, "", 0);
}

export function createOAuthState() {
  return crypto.randomBytes(24).toString("base64url");
}

export function safeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  const ab = Buffer.from(a);
  const bb = Buffer.from(b);
  if (ab.length !== bb.length) return false;
  return crypto.timingSafeEqual(ab, bb);
}

export function saveSession(res, req, sessionData) {
  const sealed = encryptPayload(sessionData);
  setCookie(res, req, SESSION_COOKIE, sealed, MAX_COOKIE_AGE_SEC);
}

export function readSession(req) {
  if (!isGoogleOAuthConfigured() && !process.env.TOKEN_ENCRYPTION_KEY && !process.env.SESSION_SECRET) {
    return null;
  }
  const cookies = parseCookies(req);
  const raw = cookies[SESSION_COOKIE];
  if (!raw) return null;
  const data = decryptPayload(raw);
  if (!data || !data.email || !data.accessToken) return null;
  return data;
}

export function clearSession(res, req) {
  clearCookie(res, req, SESSION_COOKIE);
}

export function setStateCookie(res, req, state) {
  setCookie(res, req, STATE_COOKIE, state, 600);
}

export function readAndClearStateCookie(res, req) {
  const cookies = parseCookies(req);
  const val = cookies[STATE_COOKIE] || "";
  clearCookie(res, req, STATE_COOKIE);
  return val;
}

/**
 * Ensures the session has a non-expired Google OAuth access token.
 * Automatically refreshes using the encrypted refresh_token when needed.
 */
export async function getValidSession(req, res) {
  const session = readSession(req);
  if (!session) return null;

  const now = Date.now();
  const expiresAt = Number(session.expiresAt || 0);
  if (expiresAt > now + 60_000) {
    return session;
  }

  if (!session.refreshToken) {
    return null;
  }

  const refreshRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      client_id: process.env.GOOGLE_CLIENT_ID || "",
      client_secret: process.env.GOOGLE_CLIENT_SECRET || "",
      refresh_token: session.refreshToken,
      grant_type: "refresh_token",
    }),
  });

  if (!refreshRes.ok) {
    auditLog("token_refresh_failed", session.email, { status: refreshRes.status });
    return null;
  }

  const tokens = await refreshRes.json();
  const updated = {
    ...session,
    accessToken: tokens.access_token,
    expiresAt: now + Number(tokens.expires_in || 3600) * 1000,
  };
  saveSession(res, req, updated);
  auditLog("token_refreshed", session.email);
  return updated;
}

// Simple sliding-window rate limiter per IP/bucket (best-effort in serverless instances)
const rateBuckets = new Map();
export function checkRateLimit(req, bucket = "default", maxRequests = 60, windowMs = 60_000) {
  const ip = String(req.headers?.["x-forwarded-for"] || req.socket?.remoteAddress || "unknown").split(",")[0].trim();
  const key = `${bucket}:${ip}`;
  const now = Date.now();
  const entries = (rateBuckets.get(key) || []).filter((t) => now - t < windowMs);
  if (entries.length >= maxRequests) {
    return false;
  }
  entries.push(now);
  rateBuckets.set(key, entries);
  return true;
}

// Privacy-safe audit logger: never records tokens, credentials, or email content.
export function auditLog(event, userEmail = "anonymous", meta = {}) {
  const safeMeta = {};
  for (const [k, v] of Object.entries(meta)) {
    if (/token|secret|password|body|content|cookie|key/i.test(k)) continue;
    safeMeta[k] = typeof v === "string" ? v.slice(0, 120) : v;
  }
  console.log(
    JSON.stringify({
      ts: new Date().toISOString(),
      service: "day-2-dech-gmail-security",
      event,
      user: userEmail ? String(userEmail).replace(/^(.{2}).+(@.*)$/, "$1***$2") : "anonymous",
      ...safeMeta,
    })
  );
}

export function setSecurityHeaders(res) {
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
  res.setHeader("Cache-Control", "no-store");
}

export function sendJson(res, status, data) {
  setSecurityHeaders(res);
  res.statusCode = status;
  res.setHeader("Content-Type", "application/json; charset=utf-8");
  res.end(JSON.stringify(data));
}

export async function readJsonBody(req) {
  if (req.body && typeof req.body === "object") return req.body;
  return new Promise((resolve, reject) => {
    let raw = "";
    req.on("data", (chunk) => {
      raw += chunk;
      if (raw.length > 1_000_000) {
        reject(new Error("Payload too large"));
      }
    });
    req.on("end", () => {
      if (!raw) return resolve({});
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error("Invalid JSON body"));
      }
    });
    req.on("error", reject);
  });
}
