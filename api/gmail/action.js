import { gmailFetch } from "../_lib/gmail.js";
import { auditLog, checkRateLimit, getValidSession, readJsonBody, sendJson } from "../_lib/security.js";

export default async function handler(req, res) {
  if (req.method !== "POST") return sendJson(res, 405, { error: "Method not allowed" });
  if (!checkRateLimit(req, "gmail_action", 60, 60_000)) {
    return sendJson(res, 429, { error: "Too many actions. Please slow down." });
  }
  const session = await getValidSession(req, res);
  if (!session) return sendJson(res, 401, { error: "Not authenticated with Gmail." });

  try {
    const { messageId, action } = await readJsonBody(req);
    if (!messageId || !action) return sendJson(res, 400, { error: "messageId and action are required." });

    const id = encodeURIComponent(String(messageId));
    let apiRes;
    if (action === "trash" || action === "delete") {
      apiRes = await gmailFetch(session.accessToken, `/messages/${id}/trash`, { method: "POST" });
    } else {
      const modifyMap = {
        mark_read: { removeLabelIds: ["UNREAD"] },
        mark_unread: { addLabelIds: ["UNREAD"] },
        star: { addLabelIds: ["STARRED"] },
        unstar: { removeLabelIds: ["STARRED"] },
        important: { addLabelIds: ["IMPORTANT"] },
        unimportant: { removeLabelIds: ["IMPORTANT"] },
        archive: { removeLabelIds: ["INBOX"] },
        spam: { addLabelIds: ["SPAM"], removeLabelIds: ["INBOX"] },
      };
      const payload = modifyMap[action];
      if (!payload) return sendJson(res, 400, { error: `Unsupported action: ${action}` });
      apiRes = await gmailFetch(session.accessToken, `/messages/${id}/modify`, {
        method: "POST",
        body: JSON.stringify(payload),
      });
    }

    if (!apiRes.ok) {
      return sendJson(res, apiRes.status, { error: "Gmail API rejected the action." });
    }

    auditLog("gmail_action", session.email, { action });
    return sendJson(res, 200, { ok: true, messageId, action });
  } catch (err) {
    auditLog("gmail_action_error", session.email, { message: err?.message });
    return sendJson(res, 500, { error: "Failed to apply Gmail action." });
  }
}
