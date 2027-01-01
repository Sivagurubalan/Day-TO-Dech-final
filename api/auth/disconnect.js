import {
  auditLog,
  clearSession,
  readSession,
  sendJson,
} from "../_lib/security.js";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return sendJson(res, 405, { error: "Method not allowed" });
  }
  const session = readSession(req);
  if (session?.accessToken) {
    try {
      const tokenToRevoke = session.refreshToken || session.accessToken;
      await fetch("https://oauth2.googleapis.com/revoke", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ token: tokenToRevoke }),
      });
    } catch {
      // Proceed to clear local session even if Google revoke endpoint is unreachable
    }
    auditLog("oauth_disconnected", session.email);
  }
  clearSession(res, req);
  return sendJson(res, 200, { disconnected: true });
}
