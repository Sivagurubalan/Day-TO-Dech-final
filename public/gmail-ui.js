/**
 * AI-Powered Gmail Analyzer, Smart Categorization & Phishing Detection UI.
 * - Uses official backend Google OAuth 2.0 endpoints (/api/auth/*) — never touches secrets or tokens.
 * - Syncs real Gmail messages via /api/gmail/messages (pagination + incremental History API).
 * - Renders a realistic Gmail-like email reader with sandboxed HTML iframe isolation.
 * - Includes Threat Score (0–100), SPF/DKIM/DMARC panel, AI Email Assistant,
 *   explicit-approval Reply composer, and suspicious-link confirmation modal.
 */

export const GMAIL_CATEGORIES = [
  { key: "all", label: "All Mail" },
  { key: "primary", label: "Primary" },
  { key: "promotions", label: "Promotions" },
  { key: "social", label: "Social" },
  { key: "updates", label: "Updates" },
  { key: "forums", label: "Forums" },
  { key: "work", label: "Work" },
  { key: "education", label: "Education" },
  { key: "finance", label: "Finance and Banking" },
  { key: "shopping", label: "Shopping" },
  { key: "personal", label: "Personal" },
  { key: "important", label: "Important" },
  { key: "spam", label: "Spam" },
  { key: "phishing", label: "Suspicious / Potential Phishing" },
];

function esc(s) {
  return String(s ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function catLabel(k) {
  return GMAIL_CATEGORIES.find((c) => c.key === k)?.label || k || "Primary";
}

function initials(raw) {
  const clean = String(raw || "?").replace(/<[^>]+>/g, "").replace(/["']/g, "").trim();
  const parts = clean.split(/\s+/).filter(Boolean);
  if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
  return clean.slice(0, 2).toUpperCase() || "?";
}

function senderDisplay(raw) {
  const s = String(raw || "").trim();
  const m = s.match(/^"?([^"<]+)"?\s*<([^>]+)>/);
  if (m) return { name: m[1].trim(), email: m[2].trim() };
  return { name: s.replace(/@.*/, "") || "Unknown", email: s };
}

function formatBytes(n) {
  const bytes = Number(n || 0);
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function threatBadgeClass(level) {
  if (level === "Confirmed malicious" || level === "High Risk") return "badge-red";
  if (level === "Suspicious") return "badge-amber";
  return "badge-green";
}

function threatBarColor(score) {
  if (score >= 60) return "var(--red)";
  if (score >= 30) return "var(--amber)";
  return "var(--green)";
}

/**
 * Builds isolated HTML for the sandboxed iframe email reader.
 * Zero JavaScript execution is allowed because the iframe uses sandbox="".
 */
function buildSandboxedSrcDoc(msg) {
  const rawHtml = msg.htmlBody || "";
  const safeBody = rawHtml
    ? rawHtml
        .replace(/<script[\s\S]*?<\/script>/gi, "")
        .replace(/<iframe[\s\S]*?<\/iframe>/gi, "")
        .replace(/<object[\s\S]*?<\/object>/gi, "")
        .replace(/<form[\s\S]*?<\/form>/gi, "")
        .replace(/\son[a-z]+\s*=\s*("[^"]*"|'[^']*'|[^\s>]+)/gi, "")
    : `<pre style="white-space:pre-wrap;font-family:Inter,-apple-system,sans-serif;font-size:14px;line-height:1.65;margin:0;color:#18181b">${esc(msg.textBody || msg.snippet || "")}</pre>`;

  return `<!doctype html><html><head><meta charset="utf-8"><meta name="referrer" content="no-referrer"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data: https:; style-src 'unsafe-inline'; font-src https: data:;"><base target="_blank"><style>body{margin:0;padding:18px;background:#ffffff;color:#18181b;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;font-size:14px;line-height:1.6;word-break:break-word;}img{max-width:100%;height:auto;}a{color:#2563eb;}table{max-width:100%!important;}</style></head><body>${safeBody}</body></html>`;
}

export class GmailSecurityController {
  constructor({ onRender, onToast, onAuthChange }) {
    this.onRender = onRender;
    this.onToast = onToast;
    this.onAuthChange = onAuthChange || (() => {});
    this.auth = { loading: true, configured: false, connected: false, aiEnabled: false, profile: null, requiredEnvVars: [] };
    this.messages = [];
    this.nextPageToken = null;
    this.latestHistoryId = null;
    this.syncing = false;
    this.syncError = null;
    this.activeCategory = "all";
    this.search = "";
    this.selectedId = null;
    this.lastFocusedId = null;
    this.closingReader = false;
    this.selectedIds = new Set();
    this.showDetails = false;
    this.assistantBusy = false;
    this.assistantAnswer = null;
    this.assistantEngine = "";
    this.replyDraft = null; // { to, subject, body, threadId, mode }
    this.sendingReply = false;
    this.pendingLinkWarning = null; // { url, reasons }
  }

  async checkStatus() {
    this.auth.loading = true;
    try {
      const res = await fetch("/api/auth/status", { credentials: "same-origin" });
      if (!res.ok) throw new Error("Backend API unavailable");
      const data = await res.json();
      this.auth = { loading: false, ...data };
      if (data.connected && !this.messages.length) {
        await this.syncMessages({ reset: true });
      }
    } catch {
      this.auth = {
        loading: false,
        configured: false,
        connected: false,
        aiEnabled: false,
        backendUnavailable: true,
        requiredEnvVars: ["GOOGLE_CLIENT_ID", "GOOGLE_CLIENT_SECRET", "TOKEN_ENCRYPTION_KEY"],
      };
    }
    this.onRender();
    this.onAuthChange(this.auth);
  }

  connectGmail() {
    window.location.href = "/api/auth/google";
  }

  async disconnectGmail() {
    try {
      await fetch("/api/auth/disconnect", { method: "POST", credentials: "same-origin" });
      this.auth.connected = false;
      this.auth.profile = null;
      this.messages = [];
      this.selectedId = null;
      this.selectedIds.clear();
      this.nextPageToken = null;
      this.latestHistoryId = null;
      this.onToast("Gmail account disconnected and access revoked");
    } catch {
      this.onToast("Failed to disconnect cleanly");
    }
    this.onRender();
    this.onAuthChange(this.auth);
  }

  async syncMessages({ reset = false, loadMore = false, incremental = false } = {}) {
    if (this.syncing || !this.auth.connected) return;
    this.syncing = true;
    this.syncError = null;
    this.onRender();
    try {
      const params = new URLSearchParams({ maxResults: "15" });
      if (loadMore && this.nextPageToken) params.set("pageToken", this.nextPageToken);
      if (incremental && this.latestHistoryId) params.set("startHistoryId", this.latestHistoryId);
      if (this.search.trim()) params.set("q", this.search.trim());

      const res = await fetch(`/api/gmail/messages?${params.toString()}`, { credentials: "same-origin" });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Sync failed");

      const incoming = Array.isArray(data.messages) ? data.messages : [];
      if (reset) {
        this.messages = incoming;
      } else {
        const byId = new Map(this.messages.map((m) => [m.id, m]));
        for (const m of incoming) byId.set(m.id, m);
        this.messages = [...byId.values()].sort((a, b) => (b.dateMs || 0) - (a.dateMs || 0));
      }
      this.nextPageToken = loadMore || reset ? data.nextPageToken : this.nextPageToken;
      if (data.latestHistoryId) this.latestHistoryId = data.latestHistoryId;
      this.onToast(
        data.incremental
          ? `Checked for new mail (${incoming.length} added)`
          : `Synced & analyzed ${incoming.length} Gmail message(s)`
      );
    } catch (err) {
      this.syncError = err.message || "Failed to sync Gmail";
    } finally {
      this.syncing = false;
      this.onRender();
    }
  }

  async performAction(messageId, action) {
    try {
      const res = await fetch("/api/gmail/action", {
        method: "POST",
        credentials: "same-origin",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ messageId, action }),
      });
      if (!res.ok) {
        const d = await res.json().catch(() => ({}));
        throw new Error(d.error || "Action failed");
      }
      const msg = this.messages.find((m) => m.id === messageId);
      if (action === "trash" || action === "delete" || action === "archive") {
        this.messages = this.messages.filter((m) => m.id !== messageId);
        if (this.selectedId === messageId) this.selectedId = null;
      } else if (msg) {
        if (action === "mark_read") msg.isUnread = false;
        if (action === "mark_unread") msg.isUnread = true;
        if (action === "star") msg.isStarred = true;
        if (action === "unstar") msg.isStarred = false;
        if (action === "important") msg.isImportant = true;
        if (action === "unimportant") msg.isImportant = false;
        if (action === "spam" && msg.analysis) msg.analysis.category = "spam";
      }
      this.onToast(`Updated Gmail: ${action.replace("_", " ")}`);
    } catch (err) {
      this.onToast(err.message || "Failed to sync action with Gmail");
    }
    this.onRender();
    this.onAuthChange(this.auth);
  }

  async runAssistant(task) {
    const msg = this.messages.find((m) => m.id === this.selectedId);
    if (!msg) return;
    this.assistantBusy = true;
    this.assistantAnswer = null;
    this.onRender();
    try {
      const res = await fetch("/api/gmail/assistant", {
        method: "POST",
        credentials: "same-origin",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ task, email: msg }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Assistant error");
      this.assistantAnswer = data.answer;
      this.assistantEngine = data.engine || "";
    } catch (err) {
      this.assistantAnswer = err.message || "AI Assistant unavailable right now.";
    } finally {
      this.assistantBusy = false;
      this.onRender();
    }
  }

  openReplyComposer(mode = "reply") {
    const msg = this.messages.find((m) => m.id === this.selectedId);
    if (!msg) return;
    const fromInfo = senderDisplay(msg.replyTo || msg.from);
    const to = mode === "reply_all" && msg.to ? `${fromInfo.email}, ${msg.to}` : mode === "forward" ? "" : fromInfo.email;
    const prefix = mode === "forward" ? "Fwd: " : msg.subject.toLowerCase().startsWith("re:") ? "" : "Re: ";
    const starter = mode === "forward" ? `\n\n---------- Forwarded message ---------\nFrom: ${msg.from}\nDate: ${msg.date}\nSubject: ${msg.subject}\n\n${msg.textBody || msg.snippet}` : "";
    this.replyDraft = { to, subject: `${prefix}${msg.subject}`, body: starter, threadId: mode === "forward" ? null : msg.threadId, mode };
    this.onRender();
    this.onAuthChange(this.auth);
  }

  async sendApprovedReply() {
    if (!this.replyDraft) return;
    this.sendingReply = true;
    this.onRender();
    try {
      const res = await fetch("/api/gmail/reply", {
        method: "POST",
        credentials: "same-origin",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ...this.replyDraft, approved: true }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Failed to send");
      this.replyDraft = null;
      this.onToast("Reply sent via Gmail API");
    } catch (err) {
      this.onToast(err.message || "Could not send reply");
    } finally {
      this.sendingReply = false;
      this.onRender();
    }
  }

  render() {
    if (this.auth.loading) {
      return `<div class="card"><div class="empty-state">Checking secure Google OAuth session…</div></div>`;
    }

    // Disconnected or unconfigured state — official Google OAuth 2.0 Sign-In card (zero fake auth!)
    if (!this.auth.connected) {
      const oauthErr = new URLSearchParams(window.location.search).get("oauth_error");
      const errMap = {
        access_denied: "Google denied access (403). Make sure your Gmail address is added to Test users in Google Cloud Console.",
        invalid_state: "Security verification failed (invalid OAuth state). Please try again.",
        token_exchange_failed: "Google token exchange failed. Check GOOGLE_CLIENT_SECRET and redirect URI in Vercel.",
        not_configured: "Google OAuth is not configured on the backend yet.",
      };
      const googleG = `<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="#4285F4" d="M23.49 12.27c0-.79-.07-1.54-.19-2.27H12v4.51h6.47c-.29 1.48-1.14 2.73-2.4 3.58v3h3.86c2.26-2.09 3.56-5.17 3.56-8.82z"/><path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.86-3c-1.08.72-2.45 1.16-4.07 1.16-3.13 0-5.78-2.11-6.73-4.96H1.29v3.09C3.26 21.3 7.31 24 12 24z"/><path fill="#FBBC05" d="M5.27 14.29A7.12 7.12 0 0 1 4.9 12c0-.8.14-1.56.37-2.29V6.62H1.29A11.96 11.96 0 0 0 0 12c0 1.92.46 3.74 1.29 5.38l3.98-3.09z"/><path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.98 3.09c.95-2.85 3.6-4.96 6.73-4.96z"/></svg>`;

      return `
        <div class="google-auth-card">
          <img src="/icons/icon-192.png" alt="Day-2-Dech" width="52" height="52" style="border-radius:14px;margin-bottom:16px;border:1px solid var(--border-strong)" />
          <p class="eyebrow" style="justify-content:center">AI Gmail Security Platform</p>
          <h2 class="hero-heading" style="font-size:2rem;margin-bottom:10px">Your Inbox. <span class="serif-italic gold-shimmer">Smarter. Safer.</span></h2>
          <p class="card-sub" style="max-width:380px;margin:0 auto 24px">Experience intelligent email management with AI-powered security and phishing detection.</p>
          ${oauthErr ? `<div class="card card-tight" style="margin-bottom:18px;border-color:rgba(220,38,38,0.45);text-align:left"><span class="badge badge-red">Sign-In Error</span><div class="card-sub" style="margin-top:6px;color:var(--text-soft)">${esc(errMap[oauthErr] || oauthErr)}</div></div>` : ""}
          <button class="google-signin-btn" data-gmail-action="connect" ${!this.auth.configured ? "disabled" : ""}>
            ${googleG}
            <span>Continue with Google</span>
          </button>
          <p class="card-sub" style="margin-top:16px;font-size:0.76rem">Official Google OAuth 2.0 • Read-only &amp; modify access only • Tokens encrypted server-side with AES-256-GCM • Passwords never requested.</p>
          ${!this.auth.configured ? `
            <div class="gmail-setup-box" style="text-align:left">
              <div style="font-weight:700;margin-bottom:6px">Backend Google Cloud Configuration Required</div>
              <div class="card-sub" style="margin-bottom:10px">No simulated authentication is used. Set these environment variables in Vercel (or local <code>.env</code> with <code>vercel dev</code>):</div>
              <div class="chips">
                <span class="badge mono">GOOGLE_CLIENT_ID</span>
                <span class="badge mono">GOOGLE_CLIENT_SECRET</span>
                <span class="badge mono">TOKEN_ENCRYPTION_KEY</span>
              </div>
            </div>` : ""}
        </div>`;
    }

    // Dashboard KPIs
    const total = this.messages.length;
    const safeCount = this.messages.filter((m) => m.analysis?.threatLevel === "Safe").length;
    const suspiciousCount = this.messages.filter((m) => m.analysis?.threatLevel === "Suspicious").length;
    const highRiskCount = this.messages.filter((m) => ["High Risk", "Confirmed malicious"].includes(m.analysis?.threatLevel)).length;
    const unreadCount = this.messages.filter((m) => m.isUnread).length;
    const importantCount = this.messages.filter((m) => m.isImportant).length;

    const q = this.search.trim().toLowerCase();
    const filtered = this.messages.filter((m) => {
      const cat = m.analysis?.category || "primary";
      const matchCat = this.activeCategory === "all" || cat === this.activeCategory;
      const matchQ = !q || `${m.from} ${m.subject} ${m.snippet} ${cat}`.toLowerCase().includes(q);
      return matchCat && matchQ;
    });

    const selected = this.messages.find((m) => m.id === this.selectedId) || null;
    const prof = this.auth.profile || {};

    return `
      <!-- Account Header Bar -->
      <div class="card card-tight" style="margin-bottom:16px;display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap">
        <div style="display:flex;align-items:center;gap:12px">
          ${prof.picture ? `<img src="${esc(prof.picture)}" alt="" style="width:38px;height:38px;border-radius:50%;border:1px solid var(--border-strong)" />` : `<div class="gmail-avatar">${esc(initials(prof.name || prof.email))}</div>`}
          <div>
            <div style="font-weight:700;font-size:0.95rem">${esc(prof.name || "Gmail Account")} <span class="badge badge-green">Connected via OAuth 2.0</span></div>
            <div class="card-sub">${esc(prof.email || "")}${this.auth.aiEnabled ? " • Gemini AI active" : " • Forensic DNS + Header Engine"}</div>
          </div>
        </div>
        <div class="btn-row">
          <button class="btn btn-sm btn-primary" data-gmail-action="sync-new" ${this.syncing ? "disabled" : ""}>${this.syncing ? "Syncing…" : "Sync New"}</button>
          <button class="btn btn-sm" data-gmail-action="sync-reset" ${this.syncing ? "disabled" : ""}>Refresh Inbox</button>
          <button class="btn btn-sm btn-danger" data-gmail-action="disconnect">Disconnect</button>
        </div>
      </div>

      ${this.syncError ? `<div class="card card-tight" style="margin-bottom:14px;border-color:rgba(248,113,113,0.45)"><span class="badge badge-red">${esc(this.syncError)}</span></div>` : ""}

      <!-- Smart Email Dashboard KPIs -->
      <div class="grid grid-3" style="margin-bottom:16px;grid-template-columns:repeat(auto-fit,minmax(145px,1fr))">
        <div class="card card-tight"><div class="kpi-label">Analyzed</div><div class="kpi-value">${total}</div></div>
        <div class="card card-tight"><div class="kpi-label">Safe</div><div class="kpi-value" style="color:var(--green)">${safeCount}</div></div>
        <div class="card card-tight"><div class="kpi-label">Suspicious</div><div class="kpi-value" style="color:var(--amber)">${suspiciousCount}</div></div>
        <div class="card card-tight"><div class="kpi-label">High Risk</div><div class="kpi-value" style="color:var(--red)">${highRiskCount}</div></div>
        <div class="card card-tight"><div class="kpi-label">Unread</div><div class="kpi-value">${unreadCount}</div></div>
        <div class="card card-tight"><div class="kpi-label">Important</div><div class="kpi-value">${importantCount}</div></div>
      </div>

      <!-- Gmail-Style Workspace (recedes with depth-of-field when reading) -->
      <div class="gmail-layout ${selected ? "receded" : ""}">
        <!-- Category Sidebar -->
        <aside class="gmail-cats card card-tight">
          ${GMAIL_CATEGORIES.map((c) => {
            const count = c.key === "all" ? total : this.messages.filter((m) => (m.analysis?.category || "primary") === c.key).length;
            return `<button class="gmail-cat-btn ${this.activeCategory === c.key ? "active" : ""}" data-gmail-cat="${c.key}">
              <span>${esc(c.label)}</span>
              ${count > 0 ? `<span class="badge">${count}</span>` : ""}
            </button>`;
          }).join("")}
        </aside>

        <!-- Lightweight Apple Mail / Superhuman Email List -->
        <section class="card card-tight gmail-list-pane">
          <form id="gmail-search-form" style="display:flex;gap:8px;margin-bottom:12px">
            <input class="input" name="q" placeholder="Search Gmail (sender, subject, phishing)…" value="${esc(this.search)}" />
            <button class="btn btn-sm" type="submit">Search</button>
          </form>
          <div class="gmail-mail-list">
            ${filtered.map((m) => {
              const s = senderDisplay(m.from);
              const a = m.analysis || { threatLevel: "Safe", threatScore: 0, category: "primary" };
              const active = m.id === this.selectedId || m.id === this.lastFocusedId;
              return `<div class="gmail-row ${m.isUnread ? "unread" : ""} ${active ? "focused" : ""}" data-gmail-open="${esc(m.id)}">
                <div class="gmail-avatar">${esc(initials(s.name))}</div>
                <div class="list-main">
                  <div style="display:flex;justify-content:space-between;gap:8px;align-items:baseline">
                    <span class="list-title" style="margin:0;font-weight:${m.isUnread ? "700" : "500"}">${esc(s.name)}</span>
                    <span class="card-sub" style="margin:0;white-space:nowrap">${esc(new Date(m.dateMs || Date.now()).toLocaleDateString())}</span>
                  </div>
                  <div style="font-size:0.89rem;font-weight:${m.isUnread ? "600" : "400"};margin:2px 0">${esc(m.subject)}</div>
                  <div class="list-meta" style="display:-webkit-box;-webkit-line-clamp:1;-webkit-box-orient:vertical;overflow:hidden">${esc(m.snippet)}</div>
                  <div class="btn-row" style="margin-top:6px">
                    <span class="badge ${threatBadgeClass(a.threatLevel)}">${esc(a.threatLevel)} (${a.threatScore})</span>
                    <span class="badge">${esc(catLabel(a.category))}</span>
                    ${m.isStarred ? `<span class="badge badge-amber">★ Starred</span>` : ""}
                    ${(m.attachments || []).length ? `<span class="badge">📎 ${m.attachments.length}</span>` : ""}
                  </div>
                </div>
              </div>`;
            }).join("") || `<div class="empty-state">${this.syncing ? "Syncing & analyzing Gmail…" : "No emails match this filter."}</div>`}
          </div>
          ${this.nextPageToken ? `<button class="btn" style="width:100%;margin-top:12px" data-gmail-action="load-more" ${this.syncing ? "disabled" : ""}>Load More Emails</button>` : ""}
        </section>
      </div>

      <!-- Cinematic Sandboxed Email Reading Overlay -->
      ${selected ? this.renderReader(selected) : ""}

      <!-- Suspicious Link Warning Modal -->
      ${this.pendingLinkWarning ? `
        <div class="gmail-modal-backdrop">
          <div class="gmail-modal card">
            <h3 class="card-title" style="color:var(--red)">⚠ Warning: Suspicious External Link</h3>
            <p class="card-sub" style="margin:10px 0">This link was flagged by the threat detection engine:</p>
            <div class="badge badge-red mono" style="word-break:break-all;margin-bottom:10px">${esc(this.pendingLinkWarning.url)}</div>
            <div class="card-sub" style="margin-bottom:14px">Reasons: ${esc((this.pendingLinkWarning.reasons || []).join(", "))}</div>
            <div class="btn-row">
              <button class="btn btn-primary" data-gmail-action="cancel-link">Go Back Safely</button>
              <a class="btn btn-danger" href="${esc(this.pendingLinkWarning.url)}" target="_blank" rel="noopener noreferrer" data-gmail-action="cancel-link">Open Anyway (Risky)</a>
            </div>
          </div>
        </div>` : ""}
    `;
  }

  renderReader(msg) {
    const s = senderDisplay(msg.from);
    const a = msg.analysis || { threatLevel: "Safe", threatScore: 0, explanation: "", evidence: [], suspiciousLinks: [], auth: {} };
    const authInfo = a.auth || {};
    const srcDoc = esc(buildSandboxedSrcDoc(msg));

    return `
      <div class="cinematic-overlay-backdrop ${this.closingReader ? "closing" : ""}" data-gmail-backdrop="1">
      <section class="cinematic-reader-sheet" id="gmail-reader" role="dialog" aria-modal="true" aria-label="${esc(msg.subject)}">
        <div class="card-header" style="flex-wrap:wrap">
          <div style="min-width:0;flex:1">
            <h2 class="card-title" style="font-size:1.38rem;line-height:1.25">${esc(msg.subject)}</h2>
            <div class="btn-row" style="margin-top:8px">
              <span class="badge ${threatBadgeClass(a.threatLevel)}">${esc(a.threatLevel)} • Risk ${a.threatScore}/100</span>
              <span class="badge badge-blue">${esc(catLabel(a.category))}</span>
              <span class="badge">${esc(a.engine || "forensic")}</span>
            </div>
          </div>
          <div class="btn-row">
            <button class="btn btn-sm" data-gmail-msg-action="${msg.isStarred ? "unstar" : "star"}">${msg.isStarred ? "★ Unstar" : "☆ Star"}</button>
            <button class="btn btn-sm" data-gmail-msg-action="${msg.isImportant ? "unimportant" : "important"}">${msg.isImportant ? "Important ✓" : "Mark Important"}</button>
            <button class="btn btn-sm" data-gmail-msg-action="archive">Archive</button>
            <button class="btn btn-sm btn-danger" data-gmail-msg-action="spam">Spam</button>
            <button class="btn btn-sm btn-danger" data-gmail-msg-action="trash">Delete</button>
            <button class="btn btn-sm btn-primary" data-gmail-action="close-reader">← Back</button>
          </div>
        </div>

        <!-- Sender Row + Expandable Details -->
        <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;padding:12px 0;border-top:1px solid var(--border);border-bottom:1px solid var(--border)">
          <div style="display:flex;align-items:center;gap:12px">
            <div class="gmail-avatar">${esc(initials(s.name))}</div>
            <div>
              <div style="font-weight:700">${esc(s.name)} <span class="card-sub" style="font-weight:400">&lt;${esc(s.email)}&gt;</span></div>
              <div class="card-sub">To: ${esc(msg.to || "me")} • ${esc(msg.date || "")}</div>
            </div>
          </div>
          <button class="btn btn-sm" data-gmail-action="toggle-details">${this.showDetails ? "Hide Details" : "Show Details"}</button>
        </div>

        ${this.showDetails ? `
          <div class="gmail-details-box mono">
            <div><strong>From:</strong> ${esc(msg.from)}</div>
            ${msg.replyTo ? `<div><strong>Reply-To:</strong> ${esc(msg.replyTo)}</div>` : ""}
            <div><strong>To:</strong> ${esc(msg.to)}</div>
            ${msg.cc ? `<div><strong>CC:</strong> ${esc(msg.cc)}</div>` : ""}
            ${msg.bcc ? `<div><strong>BCC:</strong> ${esc(msg.bcc)}</div>` : ""}
            <div><strong>Auth Headers:</strong> SPF=${esc(authInfo.spf || "unknown")} | DKIM=${esc(authInfo.dkim || "unknown")} | DMARC=${esc(authInfo.dmarc || "unknown")}</div>
            ${authInfo.dns?.checked ? `<div><strong>DNS Check:</strong> MX=${authInfo.dns.hasMx} | SPF=${authInfo.dns.hasSpf} | DMARC=${authInfo.dns.hasDmarc}</div>` : ""}
          </div>` : ""}

        <!-- Threat Analysis Panel -->
        <div class="gmail-threat-box" style="margin:14px 0">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;margin-bottom:6px">
            <strong>Security Analysis &amp; Evidence</strong>
            <span class="mono" style="font-size:0.8rem">Threat Score: ${a.threatScore}/100</span>
          </div>
          <div class="progress-track" style="margin-bottom:10px">
            <div class="progress-fill" style="width:${a.threatScore}%;background:${threatBarColor(a.threatScore)}"></div>
          </div>
          <p class="card-sub" style="margin:0 0 8px;color:var(--text-soft)">${esc(a.explanation || "")}</p>
          ${(a.evidence || []).length ? `<ul class="gmail-evidence-list">${a.evidence.map((e) => `<li><span class="badge ${e.severity === "critical" || e.severity === "high" ? "badge-red" : "badge-amber"}">${esc(e.severity)}</span> ${esc(e.detail)}</li>`).join("")}</ul>` : ""}
          ${(a.suspiciousLinks || []).length ? `
            <div style="margin-top:8px">
              <div class="card-sub" style="color:var(--red);font-weight:600">Suspicious Links Detected (click to inspect warning):</div>
              <div class="chips" style="margin-top:6px">
                ${a.suspiciousLinks.map((l, idx) => `<button class="chip" style="border-color:var(--red);color:var(--red)" data-gmail-link-idx="${idx}">⚠ ${esc(l.host)}</button>`).join("")}
              </div>
            </div>` : ""}
        </div>

        <!-- Sandboxed HTML Email Content (Blocks ALL scripts & JS) -->
        <div class="gmail-iframe-wrap">
          <iframe
            title="Isolated email content"
            sandbox=""
            referrerpolicy="no-referrer"
            srcdoc="${srcDoc}"
            class="gmail-iframe"
          ></iframe>
        </div>

        <!-- Attachments -->
        ${(msg.attachments || []).length ? `
          <div style="margin-top:14px">
            <div class="card-sub" style="font-weight:700;margin-bottom:8px">Attachments (${msg.attachments.length}) — Do not open unexpected files</div>
            <div class="chips">
              ${msg.attachments.map((att) => `<span class="badge mono">📎 ${esc(att.filename)} (${formatBytes(att.size)})</span>`).join("")}
            </div>
          </div>` : ""}

        <!-- Reply Actions -->
        <div class="btn-row" style="margin-top:16px">
          <button class="btn btn-primary btn-sm" data-gmail-reply="reply">Reply</button>
          <button class="btn btn-sm" data-gmail-reply="reply_all">Reply All</button>
          <button class="btn btn-sm" data-gmail-reply="forward">Forward</button>
        </div>

        <!-- Explicit-Approval Reply Composer -->
        ${this.replyDraft ? `
          <form id="gmail-reply-form" class="card card-tight" style="margin-top:14px;background:var(--bg-elev)">
            <div class="card-title" style="margin-bottom:10px">Compose ${esc(this.replyDraft.mode.replace("_", " "))} (Requires Your Approval)</div>
            <div class="field"><label class="label">To</label><input class="input" name="to" value="${esc(this.replyDraft.to)}" required /></div>
            <div class="field"><label class="label">Subject</label><input class="input" name="subject" value="${esc(this.replyDraft.subject)}" required /></div>
            <div class="field"><label class="label">Message</label><textarea class="textarea" name="body" required>${esc(this.replyDraft.body)}</textarea></div>
            <div class="btn-row">
              <button class="btn btn-primary btn-sm" type="submit" ${this.sendingReply ? "disabled" : ""}>${this.sendingReply ? "Sending…" : "Approve & Send"}</button>
              <button class="btn btn-sm" type="button" data-gmail-action="cancel-reply">Cancel</button>
            </div>
          </form>` : ""}

        <!-- AI Email Assistant -->
        <div class="card card-tight" style="margin-top:16px;background:var(--bg-elev)">
          <div class="card-header" style="margin-bottom:10px">
            <div><strong>AI Email Assistant</strong><span class="card-sub" style="margin-left:8px">${this.assistantEngine ? `Engine: ${esc(this.assistantEngine)}` : "Never sends replies automatically"}</span></div>
          </div>
          <div class="chips" style="margin-bottom:10px">
            <button class="chip" data-gmail-ai="summarize">Summarize</button>
            <button class="chip" data-gmail-ai="suspicious">Explain Threat</button>
            <button class="chip" data-gmail-ai="deadlines">Extract Deadlines</button>
            <button class="chip" data-gmail-ai="payments">Payment Requests</button>
            <button class="chip" data-gmail-ai="reply">Suggest Reply</button>
          </div>
          ${this.assistantBusy ? `<div class="card-sub">Analyzing email safely…</div>` : ""}
          ${this.assistantAnswer ? `<div class="msg msg-assistant" style="max-width:100%">${esc(this.assistantAnswer)}</div>` : ""}
        </div>
      </section>
      </div>`;
  }

  closeReaderSmoothly() {
    if (!this.selectedId || this.closingReader) return;
    this.closingReader = true;
    this.onRender();
    setTimeout(() => {
      this.lastFocusedId = this.selectedId;
      this.selectedId = null;
      this.closingReader = false;
      this.assistantAnswer = null;
      this.replyDraft = null;
      this.onRender();
    }, 240);
  }

  handleClick(e) {
    if (e.target?.dataset?.gmailBackdrop === "1") { this.closeReaderSmoothly(); return true; }
    const gAction = e.target.closest("[data-gmail-action]")?.dataset.gmailAction;
    if (gAction === "connect") { this.connectGmail(); return true; }
    if (gAction === "disconnect") { this.disconnectGmail(); return true; }
    if (gAction === "sync-new") { this.syncMessages({ incremental: true }); return true; }
    if (gAction === "sync-reset") { this.syncMessages({ reset: true }); return true; }
    if (gAction === "load-more") { this.syncMessages({ loadMore: true }); return true; }
    if (gAction === "close-reader") { this.closeReaderSmoothly(); return true; }
    if (gAction === "toggle-details") { this.showDetails = !this.showDetails; this.onRender(); return true; }
    if (gAction === "cancel-reply") { this.replyDraft = null; this.onRender(); return true; }
    if (gAction === "cancel-link") { this.pendingLinkWarning = null; this.onRender(); return true; }

    const cat = e.target.closest("[data-gmail-cat]")?.dataset.gmailCat;
    if (cat) { this.activeCategory = cat; this.onRender(); return true; }

    const openId = e.target.closest("[data-gmail-open]")?.dataset.gmailOpen;
    if (openId) {
      this.selectedId = openId;
      this.lastFocusedId = openId;
      this.closingReader = false;
      this.assistantAnswer = null;
      this.replyDraft = null;
      this.showDetails = false;
      const msg = this.messages.find((m) => m.id === openId);
      if (msg && msg.isUnread) this.performAction(openId, "mark_read");
      this.onRender();
      return true;
    }

    const msgAction = e.target.closest("[data-gmail-msg-action]")?.dataset.gmailMsgAction;
    if (msgAction && this.selectedId) { this.performAction(this.selectedId, msgAction); return true; }

    const replyMode = e.target.closest("[data-gmail-reply]")?.dataset.gmailReply;
    if (replyMode) { this.openReplyComposer(replyMode); return true; }

    const aiTask = e.target.closest("[data-gmail-ai]")?.dataset.gmailAi;
    if (aiTask) { this.runAssistant(aiTask); return true; }

    const linkIdx = e.target.closest("[data-gmail-link-idx]")?.dataset.gmailLinkIdx;
    if (linkIdx !== undefined && this.selectedId) {
      const msg = this.messages.find((m) => m.id === this.selectedId);
      const link = msg?.analysis?.suspiciousLinks?.[Number(linkIdx)];
      if (link) { this.pendingLinkWarning = link; this.onRender(); }
      return true;
    }

    return false;
  }

  handleSubmit(e) {
    if (e.target.id === "gmail-search-form") {
      e.preventDefault();
      this.search = String(new FormData(e.target).get("q") || "");
      this.syncMessages({ reset: true });
      return true;
    }
    if (e.target.id === "gmail-reply-form") {
      e.preventDefault();
      const fd = new FormData(e.target);
      this.replyDraft = {
        ...this.replyDraft,
        to: String(fd.get("to") || "").trim(),
        subject: String(fd.get("subject") || "").trim(),
        body: String(fd.get("body") || ""),
      };
      this.sendApprovedReply();
      return true;
    }
    return false;
  }
}
