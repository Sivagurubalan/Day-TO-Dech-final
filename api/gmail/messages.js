import { analyzeEmailSecurity } from "../_lib/analyzer.js";
import { gmailFetch, parseGmailMessage } from "../_lib/gmail.js";
import { auditLog, checkRateLimit, getValidSession, sendJson } from "../_lib/security.js";

export default async function handler(req, res) {
  if (!checkRateLimit(req, "gmail_messages", 40, 60_000)) {
    return sendJson(res, 429, { error: "Rate limit exceeded. Please wait before syncing again." });
  }
  const session = await getValidSession(req, res);
  if (!session) {
    return sendJson(res, 401, { error: "Gmail account is not connected or session expired." });
  }

  const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  const maxResults = Math.min(25, Math.max(1, Number(url.searchParams.get("maxResults") || 15)));
  const pageToken = url.searchParams.get("pageToken") || "";
  const query = url.searchParams.get("q") || "";
  const startHistoryId = url.searchParams.get("startHistoryId") || "";

  try {
    let messageIds = [];
    let nextPageToken = null;
    let latestHistoryId = null;
    let incremental = false;

    // Try incremental Gmail History API when startHistoryId is provided
    if (startHistoryId && !pageToken && !query) {
      const histRes = await gmailFetch(
        session.accessToken,
        `/history?startHistoryId=${encodeURIComponent(startHistoryId)}&historyTypes=messageAdded`
      );
      if (histRes.ok) {
        const histJson = await histRes.json();
        latestHistoryId = histJson.historyId || startHistoryId;
        const addedSet = new Set();
        for (const h of histJson.history || []) {
          for (const m of h.messagesAdded || []) {
            if (m.message?.id) addedSet.add(m.message.id);
          }
        }
        messageIds = [...addedSet].slice(0, maxResults);
        incremental = true;
      }
      // If historyId is too old (404), fall back gracefully to a paginated list fetch below
    }

    if (!incremental) {
      const params = new URLSearchParams({ maxResults: String(maxResults) });
      if (pageToken) params.set("pageToken", pageToken);
      if (query) params.set("q", query);
      const listRes = await gmailFetch(session.accessToken, `/messages?${params.toString()}`);
      if (!listRes.ok) {
        return sendJson(res, listRes.status, { error: "Gmail API failed to list messages." });
      }
      const listJson = await listRes.json();
      messageIds = (listJson.messages || []).map((m) => m.id);
      nextPageToken = listJson.nextPageToken || null;
    }

    // Fetch & analyze messages with bounded concurrency
    const results = [];
    const batchSize = 5;
    for (let i = 0; i < messageIds.length; i += batchSize) {
      const batch = messageIds.slice(i, i + batchSize);
      const fetched = await Promise.all(
        batch.map(async (id) => {
          const mRes = await gmailFetch(session.accessToken, `/messages/${encodeURIComponent(id)}?format=full`);
          if (!mRes.ok) return null;
          const raw = await mRes.json();
          const parsed = parseGmailMessage(raw);
          if (parsed.historyId && (!latestHistoryId || BigInt(parsed.historyId) > BigInt(latestHistoryId))) {
            latestHistoryId = parsed.historyId;
          }
          const analysis = await analyzeEmailSecurity(parsed, { useGemini: true, useDns: true });
          return { ...parsed, analysis };
        })
      );
      results.push(...fetched.filter(Boolean));
    }

    auditLog("gmail_sync", session.email, { count: results.length, incremental });
    return sendJson(res, 200, {
      messages: results,
      nextPageToken,
      latestHistoryId,
      incremental,
      account: session.email,
    });
  } catch (err) {
    auditLog("gmail_sync_error", session.email, { message: err?.message });
    return sendJson(res, 500, { error: "Failed to synchronize Gmail messages." });
  }
}
