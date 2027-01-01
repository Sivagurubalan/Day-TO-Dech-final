import { buildRfc2822Reply, gmailFetch } from "../_lib/gmail.js";
import { auditLog, checkRateLimit, getValidSession, readJsonBody, sendJson } from "../_lib/security.js";

export default async function handler(req, res) {
  if (req.method !== "POST") return sendJson(res, 405, { error: "Method not allowed" });
  if (!checkRateLimit(req, "gmail_reply", 15, 60_000)) {
    return sendJson(res, 429, { error: "Too many send requests." });
  }
  const session = await getValidSession(req, res);
  if (!session) return sendJson(res, 401, { error: "Not authenticated with Gmail." });

  try {
    const { to, subject, body, threadId, approved } = await readJsonBody(req);
    if (approved !== true) {
      return sendJson(res, 400, { error: "Explicit user approval is required before sending any email." });
    }
    if (!to || !body) {
      return sendJson(res, 400, { error: "Recipient (to) and message body are required." });
    }

    const raw = buildRfc2822Reply({
      to: String(to).trim(),
      subject: String(subject || "Re:"),
      body: String(body).slice(0, 20_000),
    });

    const apiRes = await gmailFetch(session.accessToken, "/messages/send", {
      method: "POST",
      body: JSON.stringify({ raw, ...(threadId ? { threadId } : {}) }),
    });

    if (!apiRes.ok) {
      return sendJson(res, apiRes.status, { error: "Gmail API failed to send reply." });
    }

    const sent = await apiRes.json();
    auditLog("gmail_reply_sent", session.email, { hasThread: Boolean(threadId) });
    return sendJson(res, 200, { sent: true, id: sent.id, threadId: sent.threadId });
  } catch (err) {
    auditLog("gmail_reply_error", session.email, { message: err?.message });
    return sendJson(res, 500, { error: "Failed to send email reply." });
  }
}
