/**
 * Gmail API client & RFC MIME message parser.
 * - Uses official Gmail REST API v1 with exponential backoff on 429/503.
 * - Parses nested MIME parts into sanitized HTML, plain text, attachments metadata,
 *   and Authentication-Results (SPF/DKIM/DMARC).
 */

const GMAIL_BASE = "https://gmail.googleapis.com/gmail/v1/users/me";

export async function gmailFetch(accessToken, path, options = {}, retries = 2) {
  const url = path.startsWith("http") ? path : `${GMAIL_BASE}${path}`;
  for (let attempt = 0; attempt <= retries; attempt++) {
    const res = await fetch(url, {
      ...options,
      headers: {
        Authorization: `Bearer ${accessToken}`,
        ...(options.body ? { "Content-Type": "application/json" } : {}),
        ...(options.headers || {}),
      },
    });
    if ((res.status === 429 || res.status === 503) && attempt < retries) {
      await new Promise((r) => setTimeout(r, 600 * Math.pow(2, attempt)));
      continue;
    }
    return res;
  }
}

function decodeBase64Url(str) {
  if (!str) return "";
  const pad = str.replace(/-/g, "+").replace(/_/g, "/");
  return Buffer.from(pad, "base64").toString("utf8");
}

function getHeader(headers, name) {
  const target = name.toLowerCase();
  const found = (headers || []).find((h) => String(h.name || "").toLowerCase() === target);
  return found ? String(found.value || "") : "";
}

function walkParts(part, out) {
  if (!part) return;
  const mime = String(part.mimeType || "").toLowerCase();
  const filename = String(part.filename || "");
  if (filename) {
    out.attachments.push({
      filename,
      mimeType: mime || "application/octet-stream",
      size: Number(part.body?.size || 0),
      attachmentId: part.body?.attachmentId || null,
    });
  } else if (mime === "text/html" && part.body?.data && !out.htmlBody) {
    out.htmlBody = decodeBase64Url(part.body.data);
  } else if (mime === "text/plain" && part.body?.data && !out.textBody) {
    out.textBody = decodeBase64Url(part.body.data);
  }
  if (Array.isArray(part.parts)) {
    for (const child of part.parts) walkParts(child, out);
  }
}

/**
 * Sanitizes untrusted email HTML before rendering inside a strict sandboxed iframe.
 * Strips scripts, iframes, objects, forms, event handlers, and dangerous URL schemes.
 */
export function sanitizeEmailHtml(html) {
  if (!html) return "";
  return String(html)
    .replace(/<script[\s\S]*?<\/script>/gi, "")
    .replace(/<iframe[\s\S]*?<\/iframe>/gi, "")
    .replace(/<object[\s\S]*?<\/object>/gi, "")
    .replace(/<embed[\s\S]*?>/gi, "")
    .replace(/<applet[\s\S]*?<\/applet>/gi, "")
    .replace(/<form[\s\S]*?<\/form>/gi, "")
    .replace(/<meta[^>]*http-equiv[^>]*>/gi, "")
    .replace(/<base[^>]*>/gi, "")
    .replace(/\son[a-z]+\s*=\s*("[^"]*"|'[^']*'|[^\s>]+)/gi, "")
    .replace(/(href|src)\s*=\s*("|\')\s*(javascript:|vbscript:|data:text\/html)[^"']*\2/gi, '$1="#"');
}

export function parseGmailMessage(raw) {
  const headers = raw?.payload?.headers || [];
  const extracted = { htmlBody: "", textBody: "", attachments: [] };
  walkParts(raw?.payload, extracted);

  const labelIds = Array.isArray(raw?.labelIds) ? raw.labelIds : [];
  const dateHeader = getHeader(headers, "Date");
  const dateMs = dateHeader ? Date.parse(dateHeader) || Number(raw?.internalDate || Date.now()) : Number(raw?.internalDate || Date.now());

  return {
    id: raw.id,
    threadId: raw.threadId,
    historyId: raw.historyId || null,
    labelIds,
    isUnread: labelIds.includes("UNREAD"),
    isStarred: labelIds.includes("STARRED"),
    isImportant: labelIds.includes("IMPORTANT"),
    from: getHeader(headers, "From"),
    to: getHeader(headers, "To"),
    cc: getHeader(headers, "Cc"),
    bcc: getHeader(headers, "Bcc"),
    replyTo: getHeader(headers, "Reply-To"),
    subject: getHeader(headers, "Subject") || "(No subject)",
    date: dateHeader,
    dateMs,
    authResults: [getHeader(headers, "Authentication-Results"), getHeader(headers, "Received-SPF")].filter(Boolean).join(" ; "),
    snippet: raw.snippet || "",
    textBody: extracted.textBody || raw.snippet || "",
    htmlBody: sanitizeEmailHtml(extracted.htmlBody),
    attachments: extracted.attachments,
  };
}

export function buildRfc2822Reply({ to, subject, body, inReplyTo = "", references = "" }) {
  const safeSubject = subject.toLowerCase().startsWith("re:") ? subject : `Re: ${subject}`;
  const lines = [
    `To: ${to}`,
    `Subject: ${safeSubject}`,
    `Content-Type: text/plain; charset=UTF-8`,
    `MIME-Version: 1.0`,
  ];
  if (inReplyTo) lines.push(`In-Reply-To: ${inReplyTo}`);
  if (references) lines.push(`References: ${references}`);
  lines.push("", body);
  return Buffer.from(lines.join("\r\n"), "utf8").toString("base64url");
}
