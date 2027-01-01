import { gmailFetch } from "../_lib/gmail.js";
import { auditLog, getValidSession, sendJson } from "../_lib/security.js";

/**
 * Registers Gmail push notifications via Google Cloud Pub/Sub when GMAIL_PUBSUB_TOPIC is set.
 * Falls back cleanly with setup instructions if Pub/Sub is not configured.
 */
export default async function handler(req, res) {
  if (req.method !== "POST") return sendJson(res, 405, { error: "Method not allowed" });
  const session = await getValidSession(req, res);
  if (!session) return sendJson(res, 401, { error: "Not authenticated with Gmail." });

  const topicName = process.env.GMAIL_PUBSUB_TOPIC;
  if (!topicName) {
    return sendJson(res, 503, {
      error: "Google Cloud Pub/Sub topic is not configured.",
      requiredEnvVars: ["GMAIL_PUBSUB_TOPIC"],
      note: "Incremental polling via Gmail History API remains active automatically.",
    });
  }

  try {
    const apiRes = await gmailFetch(session.accessToken, "/watch", {
      method: "POST",
      body: JSON.stringify({
        topicName,
        labelIds: ["INBOX"],
      }),
    });
    if (!apiRes.ok) {
      return sendJson(res, apiRes.status, { error: "Gmail watch registration failed." });
    }
    const data = await apiRes.json();
    auditLog("gmail_watch_registered", session.email, { historyId: data.historyId });
    return sendJson(res, 200, { ok: true, historyId: data.historyId, expiration: data.expiration });
  } catch (err) {
    return sendJson(res, 500, { error: "Failed to register Gmail push watch." });
  }
}
