/* Day-2-Dech Web App — Complete Interactive Workspace */
import { GmailSecurityController } from "./gmail-ui.js";
import { INDIA_STATES_DISTRICTS, LOCAL_NEWS_CATEGORIES } from "./india-locations.js";
import { StoriesController } from "./stories-ui.js";
import {
  CATEGORIES,
  DAILY_QUOTES,
  EMAIL_CATEGORIES,
  analyzeEmailFull,
  buildInsights,
  classifyEmail,
  clearState,
  extractDomain,
  hashPin,
  loadState,
  saveState,
  uid,
} from "./store.js";

const TABS = [
  { key: "today", label: "Today", short: "Today", icon: "home" },
  { key: "news", label: "Smart News", short: "News", icon: "news" },
  { key: "stories", label: "Stories", short: "Stories", icon: "book" },
  { key: "inbox", label: "Email Vault", short: "Inbox", icon: "mail" },
  { key: "queries", label: "Queries", short: "Search", icon: "search" },
  { key: "companion", label: "AI Companion", short: "AI", icon: "bot" },
  { key: "alerts", label: "Alerts & Reminders", short: "Alerts", icon: "bell" },
  { key: "services", label: "Services", short: "Services", icon: "grid" },
  { key: "habits", label: "Rituals & Notes", short: "Rituals", icon: "check" },
  { key: "insights", label: "Insights", short: "Insights", icon: "chart" },
  { key: "profile", label: "Profile & Security", short: "Profile", icon: "user" },
  { key: "settings", label: "Settings", short: "Settings", icon: "gear" },
];

const BOTTOM_KEYS = ["today", "news", "inbox", "companion", "alerts"];

const ICONS = {
  home: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10.5 12 3l9 7.5"/><path d="M5 10v10h14V10"/></svg>`,
  news: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 5h16v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5Z"/><path d="M8 9h8M8 13h8M8 17h5"/></svg>`,
  book: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/></svg>`,
  mail: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/></svg>`,
  search: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>`,
  bot: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="8" width="16" height="12" rx="3"/><path d="M12 4v4M9 14h.01M15 14h.01M9 17h6"/></svg>`,
  bell: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>`,
  grid: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/></svg>`,
  check: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="m8.5 12.5 2.5 2.5 4.5-5"/></svg>`,
  chart: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20h16M7 16v-5M12 16V7M17 16v-8"/></svg>`,
  user: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 20c0-4 3.6-7 8-7s8 3 8 7"/></svg>`,
  gear: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c0 .66.39 1.26 1 1.51.16.07.33.1.51.1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1Z"/></svg>`,
  lock: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/></svg>`,
  unlock: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 7.6-1.7"/></svg>`,
  sun: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41"/></svg>`,
  moon: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79Z"/></svg>`,
  menu: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M4 6h16M4 12h16M4 18h16"/></svg>`,
};

let state = loadState();
let activeTab = "today";
let vaultUnlocked = false;
let quoteIndex = new Date().getDate() % DAILY_QUOTES.length;
let toastTimer = null;

// Focus timer runtime state
let timer = {
  category: "work",
  targetMinutes: 25,
  remainingSec: 25 * 60,
  running: false,
  intervalId: null,
};

// Live news & weather state
let weatherState = { loading: false, error: null, data: null, updatedAt: null };
let newsState = { loading: false, error: null, items: [], query: "India technology", category: "all", updatedAt: null, swapIndex: 0, swapPaused: false };
let swapTimer = null;
let emailFilter = "all";
let emailSearch = "";
let selectedEmailId = null;
let selectedEmailIds = new Set();
let emailAutoState = { running: false, progress: 0, total: 0, status: "" };
let gmailSyncBusy = false;
let globalQuery = "";
let calcExpr = "";
let unitValue = "10";
let unitMode = "km_to_mi";

// Cinematic Editorial Article Reader state
let articleReader = { open: false, item: null, index: -1, list: [], fontSize: 18, theme: "dark", savedScrollY: 0 };
// Command Palette state
let cmdOpen = false;
let cmdQuery = "";
let cmdIndex = 0;

function esc(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function catLabel(key) {
  return CATEGORIES.find((c) => c.key === key)?.label || key;
}

function emailCatLabel(key) {
  return EMAIL_CATEGORIES.find((c) => c.key === key)?.label || key;
}

function pendingAlertsCount() {
  return state.events.filter((e) => !e.choice).length;
}

function formatTimer(sec) {
  const m = Math.floor(sec / 60);
  const s = sec % 60;
  return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
}

function formatTimeAgo(ts) {
  if (!ts) return "";
  const diff = Math.max(0, Math.floor((Date.now() - ts) / 1000));
  if (diff < 60) return "Just now";
  if (diff < 3600) return `${Math.floor(diff / 60)}m ago`;
  if (diff < 86400) return `${Math.floor(diff / 3600)}h ago`;
  return new Date(ts).toLocaleDateString();
}

function applyTheme() {
  document.documentElement.setAttribute("data-theme", state.profile.themeMode || "dark");
}

function showToast(msg, actionLabel = null, onAction = null) {
  const el = document.getElementById("toast");
  if (!el) return;
  el.innerHTML = `<span>${esc(msg)}</span>${actionLabel ? `<button class="btn btn-sm" id="toast-action">${esc(actionLabel)}</button>` : ""}`;
  el.classList.remove("hidden");
  if (actionLabel && onAction) {
    document.getElementById("toast-action").onclick = () => {
      onAction();
      el.classList.add("hidden");
    };
  }
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add("hidden"), 3200);
}

function persistAndRender() {
  saveState(state);
  render();
}

function updateNetworkStatus() {
  const pill = document.getElementById("net-pill");
  if (!pill) return;
  const online = navigator.onLine;
  pill.innerHTML = `<span class="status-dot ${online ? "" : "offline"}"></span><span>${online ? "Online" : "Offline"}</span>`;
}

let pageSwitchTimer = null;
function openTab(key) {
  document.getElementById("sidebar")?.classList.remove("open");
  document.getElementById("drawer-backdrop")?.classList.remove("open");

  const meta = TABS.find((t) => t.key === key) || TABS[0];
  const loader = document.getElementById("page-loader");
  const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  const commitSwitch = () => {
    activeTab = key;
    if (key === "news" && !newsState.items.length && navigator.onLine && !newsState.loading) {
      fetchLiveWeather();
      fetchDistrictNews();
    }
    if (key === "stories" && !getStoriesCtrl().remoteStories.length && navigator.onLine) {
      getStoriesCtrl().fetchLibrary(true);
    }
    render();
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  if (key === activeTab || !loader || reducedMotion) {
    commitSwitch();
    return;
  }

  clearTimeout(pageSwitchTimer);
  const titleEl = document.getElementById("page-loader-title");
  if (titleEl) titleEl.textContent = `Opening ${meta.label}…`;

  loader.classList.remove("hidden");
  loader.setAttribute("aria-hidden", "false");
  requestAnimationFrame(() => loader.classList.add("show"));

  pageSwitchTimer = setTimeout(() => {
    commitSwitch();
    setTimeout(() => {
      loader.classList.remove("show");
      loader.setAttribute("aria-hidden", "true");
      setTimeout(() => loader.classList.add("hidden"), 200);
    }, 180);
  }, 190);
}

/* ---------- Live Online Features (Weather + News) ---------- */
function wmoCondition(code) {
  if (code === 0) return "Clear sky";
  if ([1, 2, 3].includes(code)) return "Partly cloudy";
  if ([45, 48].includes(code)) return "Foggy";
  if ([51, 53, 55, 61, 63, 65, 80, 81, 82].includes(code)) return "Rain";
  if ([71, 73, 75, 85, 86].includes(code)) return "Snow";
  if ([95, 96, 99].includes(code)) return "Thunderstorm";
  return "Variable";
}

async function fetchLiveWeather(cityOverride = null) {
  if (!navigator.onLine) {
    weatherState = { loading: false, error: "You are offline. Live weather requires internet.", data: weatherState.data, updatedAt: weatherState.updatedAt };
    render();
    return;
  }
  weatherState.loading = true;
  weatherState.error = null;
  render();
  try {
    let lat = state.profile.latitude ?? 12.9716;
    let lon = state.profile.longitude ?? 77.5946;
    let city = cityOverride || state.profile.city || "Bengaluru";

    if (cityOverride) {
      const geoRes = await fetch(`https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(cityOverride)}&count=1&language=en&format=json`);
      const geo = await geoRes.json();
      if (geo.results?.length) {
        const g = geo.results[0];
        lat = g.latitude;
        lon = g.longitude;
        city = g.name;
        state.profile.city = g.name;
        state.profile.country = g.country || "";
        state.profile.latitude = lat;
        state.profile.longitude = lon;
        saveState(state);
      }
    }

    const res = await fetch(
      `https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lon}&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m`
    );
    const json = await res.json();
    const cur = json.current;
    weatherState = {
      loading: false,
      error: null,
      updatedAt: new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }),
      data: {
        city,
        temp: Math.round(cur.temperature_2m),
        feelsLike: Math.round(cur.apparent_temperature),
        humidity: cur.relative_humidity_2m,
        wind: Math.round(cur.wind_speed_10m),
        condition: wmoCondition(cur.weather_code),
      },
    };
  } catch (err) {
    weatherState = { loading: false, error: "Could not load live weather right now.", data: weatherState.data, updatedAt: weatherState.updatedAt };
  }
  render();
}

async function fetchLiveNews(customQuery = null) {
  if (customQuery !== null) newsState.query = customQuery.trim() || state.profile.city || "world";
  if (!navigator.onLine) {
    newsState.loading = false;
    newsState.error = "You are offline. Live news generation requires internet — your Saved News tab still works offline.";
    render();
    return;
  }
  newsState.loading = true;
  newsState.error = null;
  render();
  try {
    const q = newsState.query || `${state.profile.city || "India"} news`;
    const rssUrl = `https://news.google.com/rss/search?q=${encodeURIComponent(q)}&hl=en-IN&gl=IN&ceid=IN:en`;
    const apiUrl = `https://api.rss2json.com/v1/api.json?rss_url=${encodeURIComponent(rssUrl)}`;
    const res = await fetch(apiUrl);
    if (!res.ok) throw new Error("Feed unavailable");
    const json = await res.json();
    if (json.status !== "ok" || !Array.isArray(json.items)) throw new Error("Invalid feed");
    newsState.items = json.items.slice(0, 15).map((item) => {
      const descRaw = String(item.description || "");
      const contentRaw = String(item.content || "");
      const imgFromHtml = (contentRaw + " " + descRaw).match(/<img[^>]+src=["']([^"']+)["']/i)?.[1] || "";
      const imageUrl = String(item.thumbnail || item.enclosure?.link || item.enclosure?.thumbnail || imgFromHtml || "").trim();
      const safeImage = /^https?:\/\//i.test(imageUrl) ? imageUrl : "";
      return {
        id: item.guid || item.link || uid(),
        title: String(item.title || "Untitled").replace(/\s+-\s+[^-]+$/, ""),
        source: item.author || (String(item.title || "").split(" - ").pop() || "News Desk"),
        url: item.link,
        imageUrl: safeImage,
        publishedAt: item.pubDate ? new Date(item.pubDate).toLocaleString() : "Recent",
        summary: descRaw.replace(/<[^>]+>/g, "").trim().slice(0, 260),
        category: q.toLowerCase().includes("tech") ? "technology" : q.toLowerCase().includes("sport") ? "sports" : "local",
      };
    });
    newsState.swapIndex = 0;
    startNewsSwapTimer();
    newsState.updatedAt = new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
    newsState.loading = false;
  } catch (err) {
    newsState.loading = false;
    newsState.error = "Unable to fetch live news feeds right now. Try another search or view your Saved News offline.";
  }
  render();
}

function logEmailAudit(action, detail) {
  if (!Array.isArray(state.emailAuditLog)) state.emailAuditLog = [];
  state.emailAuditLog.unshift({ ts: Date.now(), action, detail });
  state.emailAuditLog = state.emailAuditLog.slice(0, 20);
}

async function analyzeEmailsByIds(ids, label = "Auto-Analyze") {
  if (emailAutoState.running) return;
  const targets = state.emails.filter((e) => ids.includes(e.id));
  if (!targets.length) {
    showToast("Select at least one email first");
    return;
  }
  const total = targets.length;
  emailAutoState = {
    running: true,
    progress: 0,
    total,
    status: navigator.onLine
      ? `Analyzing ${total} selected email(s) online (DNS/SPF/DMARC + spam check)…`
      : `Analyzing ${total} selected email(s) with local rules…`,
  };
  render();

  let spamCount = 0;
  let verifiedCount = 0;
  let changedCount = 0;

  for (let idx = 0; idx < targets.length; idx++) {
    const em = targets[idx];
    const i = state.emails.findIndex((x) => x.id === em.id);
    if (i === -1) continue;
    const prevCat = em.categoryKey;
    const prevVerdict = em.verdict;
    const analysis = await analyzeEmailFull(
      em.sender,
      em.subject,
      em.body,
      state.emailRules,
      state.learnedDomains,
      state.profile.autoAnalyzeOnline !== false
    );
    state.emails[i] = { ...em, ...analysis };
    if (analysis.verdict === "fake_spam") spamCount++;
    if (analysis.dnsVerified === true) verifiedCount++;
    if (analysis.categoryKey !== prevCat || analysis.verdict !== prevVerdict) changedCount++;
    emailAutoState.progress = idx + 1;
    render();
  }

  const summary = `Analyzed ${total} email(s) • ${spamCount} marked fake/spam • ${verifiedCount} DNS-verified${changedCount ? ` • ${changedCount} recategorized` : ""}`;
  logEmailAudit(label, summary);
  emailAutoState = { running: false, progress: total, total, status: summary };
  persistAndRender();
  showToast(summary);
}

async function analyzeAllEmailsAutomation(silent = false) {
  if (emailAutoState.running || !state.emails.length) return;
  await analyzeEmailsByIds(state.emails.map((e) => e.id), "Auto-Analyze All");
  if (silent) return;
}

function loadGisScript() {
  return new Promise((resolve, reject) => {
    if (window.google?.accounts?.oauth2) { resolve(); return; }
    const s = document.createElement("script");
    s.src = "https://accounts.google.com/gsi/client";
    s.async = true;
    s.defer = true;
    s.onload = () => resolve();
    s.onerror = () => reject(new Error("Could not load Google Identity Services"));
    document.head.appendChild(s);
  });
}

async function syncGmailAndAutoAnalyze() {
  const clientId = String(state.profile.googleOAuthClientId || "").trim();
  if (!clientId) {
    showToast("Enter your Google OAuth Client ID first");
    return;
  }
  if (!navigator.onLine) {
    showToast("Gmail sync requires an internet connection");
    return;
  }
  gmailSyncBusy = true;
  render();
  try {
    await loadGisScript();
    const token = await new Promise((resolve, reject) => {
      const tokenClient = window.google.accounts.oauth2.initTokenClient({
        client_id: clientId,
        scope: "https://www.googleapis.com/auth/gmail.readonly",
        callback: (resp) => (resp.access_token ? resolve(resp.access_token) : reject(new Error(resp.error || "Sign-in cancelled"))),
      });
      tokenClient.requestAccessToken({ prompt: "consent" });
    });

    const listRes = await fetch("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=15", {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (!listRes.ok) throw new Error("Gmail API rejected request");
    const listJson = await listRes.json();
    const msgs = Array.isArray(listJson.messages) ? listJson.messages : [];
    let added = 0;

    for (const m of msgs) {
      if (state.emails.some((e) => e.externalId === m.id)) continue;
      const dRes = await fetch(`https://gmail.googleapis.com/gmail/v1/users/me/messages/${m.id}?format=full`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (!dRes.ok) continue;
      const d = await dRes.json();
      const hdr = (name) => d.payload?.headers?.find((h) => h.name?.toLowerCase() === name.toLowerCase())?.value || "";
      const sender = hdr("From") || "unknown@sender";
      const subject = hdr("Subject") || "(No subject)";
      const dateStr = hdr("Date") ? new Date(hdr("Date")).toLocaleString() : "Recent";
      const body = String(d.snippet || "").trim() || subject;
      const analysis = await analyzeEmailFull(sender, subject, body, state.emailRules, state.learnedDomains, true);
      state.emails.unshift({
        id: uid(),
        externalId: m.id,
        sender,
        subject,
        body,
        receivedAt: dateStr,
        read: !(d.labelIds || []).includes("UNREAD"),
        ...analysis,
      });
      added++;
    }

    logEmailAudit("Gmail Auto-Sync", `Imported ${added} new emails and categorized online`);
    showToast(`Synced ${added} Gmail messages & auto-categorized`);
    persistAndRender();
    if (added > 0) await analyzeAllEmailsAutomation(true);
  } catch (err) {
    showToast(err.message || "Gmail sync failed");
  } finally {
    gmailSyncBusy = false;
    render();
  }
}

/* ---------- Companion Local Intelligence ---------- */
function buildCompanionReply(question) {
  const q = question.toLowerCase();
  const ins = buildInsights(state);
  const unreadEmails = state.emails.filter((e) => !e.read);
  const urgentEmails = state.emails.filter((e) => e.priorityLevel === "critical" || e.priorityLevel === "high");
  const spamEmails = state.emails.filter((e) => e.verdict === "fake_spam");
  const pending = state.events.filter((e) => !e.choice);
  const todayStart = new Date(); todayStart.setHours(0, 0, 0, 0);
  const todayMin = state.sessions.filter((s) => s.createdAt >= todayStart.getTime()).reduce((a, b) => a + b.minutes, 0);
  const todayHabits = state.habits.filter((h) => h.createdAt >= todayStart.getTime()).length;

  if (q.includes("email") || q.includes("inbox") || q.includes("spam") || q.includes("mail")) {
    return `Email Vault snapshot (on-device):\n• Total messages: ${state.emails.length} (${unreadEmails.length} unread)\n• High/Critical priority: ${urgentEmails.length}\n• Flagged spam/phishing: ${spamEmails.length}\n\n${urgentEmails.length ? `Top item: "${urgentEmails[0].subject}" from ${urgentEmails[0].sender} (${emailCatLabel(urgentEmails[0].categoryKey)}).` : "No urgent emails right now."}`;
  }
  if (q.includes("alert") || q.includes("reminder") || q.includes("pending")) {
    return `Alerts & Reminders:\n• Enabled reminders: ${state.reminders.filter((r) => r.enabled).length} / ${state.reminders.length}\n• Pending alerts: ${pending.length}\n• Adherence rate: ${ins.adherencePct}%\n\n${state.reminders.slice(0, 3).map((r) => `• ${r.time} — ${r.title} (${r.tier})`).join("\n")}`;
  }
  if (q.includes("focus") || q.includes("session") || q.includes("insight") || q.includes("habit") || q.includes("today") || q.includes("summary")) {
    return `Here is your live workspace summary:\n• Focus logged today: ${todayMin} min (${ins.totalMinutes} min total)\n• Habits logged today: ${todayHabits} (${state.habits.length} total)\n• Saved notes: ${state.notes.length}\n• Saved news articles: ${state.savedNews.length}\n• Pending alerts: ${pending.length}\n• Unread emails: ${unreadEmails.length}`;
  }
  if (q.includes("news") || q.includes("weather")) {
    return weatherState.data
      ? `Latest cached weather for ${weatherState.data.city}: ${weatherState.data.temp}°C (${weatherState.data.condition}), humidity ${weatherState.data.humidity}%. You have ${state.savedNews.length} bookmarked news articles available offline.`
      : `You have ${state.savedNews.length} bookmarked news articles available offline. Open Smart News while online to fetch live weather and publisher feeds.`;
  }
  return `I'm running completely offline inside your browser using your live Day-2-Dech data:\n• ${todayMin} min focused today\n• ${state.reminders.filter((r) => r.enabled).length} active reminders (${pending.length} pending alerts)\n• ${state.emails.length} emails analyzed (${unreadEmails.length} unread, ${spamEmails.length} spam)\n• ${state.notes.length} notes & ${state.savedNews.length} saved articles\n\nTry asking: "summarize my day", "email status", "pending alerts", or "weather".`;
}

/* ---------- Screen Renderers ---------- */
function renderToday() {
  const quote = DAILY_QUOTES[quoteIndex % DAILY_QUOTES.length];
  const isFav = state.profile.favoriteQuoteIds.includes(quote.id);
  const todayStart = new Date(); todayStart.setHours(0, 0, 0, 0);
  const todayMin = state.sessions.filter((s) => s.createdAt >= todayStart.getTime()).reduce((a, b) => a + b.minutes, 0);
  const todayHabits = state.habits.filter((h) => h.createdAt >= todayStart.getTime()).length;
  const pending = pendingAlertsCount();
  const hour = new Date().getHours();
  const greeting = hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";
  const pct = Math.min(100, Math.round(((timer.targetMinutes * 60 - timer.remainingSec) / (timer.targetMinutes * 60)) * 100));

  return `
    <div class="hero-card">
      <div class="hero-aperture" aria-hidden="true"><i></i><i></i><i></i><b></b></div>
      <p class="eyebrow">One Life, One Ecosystem</p>
      <h1 class="hero-heading">${greeting}, <span class="serif-italic gold-shimmer">${esc(state.profile.displayName)}</span></h1>
      <p class="card-sub">Offline-first personal workspace. Only live Smart News and online Email analysis need internet.</p>
      ${state.profile.dailyQuoteEnabled ? `
        <div class="quote-box" style="margin-top:16px">
          <p class="quote-text">“${esc(quote.text)}”</p>
          <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap">
            <span class="quote-author">— ${esc(quote.author)}</span>
            <div class="btn-row">
              <button class="btn btn-sm" data-action="shuffle-quote">Shuffle</button>
              <button class="btn btn-sm" data-action="fav-quote">${isFav ? "Saved ★" : "Favorite ☆"}</button>
              <button class="btn btn-sm" data-action="note-quote">Save to Notes</button>
            </div>
          </div>
        </div>` : ""}
    </div>

    <div class="grid grid-4" style="margin-bottom:16px">
      <div class="card card-tight tilt-card"><div class="kpi-label">Focus Today</div><div class="kpi-value">${todayMin}m</div><div class="card-sub">${state.sessions.length} total sessions</div></div>
      <div class="card card-tight tilt-card"><div class="kpi-label">Habits Logged</div><div class="kpi-value">${todayHabits}</div><div class="card-sub">${state.habits.length} all time</div></div>
      <div class="card card-tight tilt-card"><div class="kpi-label">Pending Alerts</div><div class="kpi-value" style="color:${pending ? "var(--red)" : "var(--green)"}">${pending}</div><div class="card-sub">${state.reminders.filter((r) => r.enabled).length} active reminders</div></div>
      <div class="card card-tight tilt-card"><div class="kpi-label">Unread Emails</div><div class="kpi-value">${state.emails.filter((e) => !e.read).length}</div><div class="card-sub">${state.emails.filter((e) => e.verdict === "fake_spam").length} spam flagged</div></div>
    </div>

    <div class="grid grid-2">
      <div class="card">
        <div class="card-header">
          <div><h2 class="card-title">Focus Timer</h2><p class="card-sub">Log deep work sessions straight to local storage.</p></div>
          <span class="badge badge-blue">${esc(catLabel(timer.category))}</span>
        </div>
        <div class="chips" style="margin-bottom:10px">
          ${CATEGORIES.map((c) => `<button class="chip ${timer.category === c.key ? "active" : ""}" data-timer-cat="${c.key}">${esc(c.label)}</button>`).join("")}
        </div>
        <div class="chips" style="justify-content:center;margin-top:8px">
          ${[15, 25, 45, 60].map((m) => `<button class="chip ${timer.targetMinutes === m ? "active" : ""}" data-timer-min="${m}">${m} min</button>`).join("")}
        </div>
        <div class="timer-display" id="timer-display">${formatTimer(timer.remainingSec)}</div>
        <div class="progress-track"><div class="progress-fill" id="timer-progress" style="width:${pct}%"></div></div>
        <div class="btn-row" style="justify-content:center">
          <button class="btn btn-primary" data-action="timer-toggle">${timer.running ? "Pause" : "Start Focus"}</button>
          <button class="btn" data-action="timer-complete">Finish & Log</button>
          <button class="btn" data-action="timer-reset">Reset</button>
        </div>
      </div>

      <div class="card">
        <div class="card-header">
          <div><h2 class="card-title">Quick Ritual Check-in</h2><p class="card-sub">Tap a category to record a completed habit instantly.</p></div>
        </div>
        <div class="grid grid-2" style="gap:10px">
          ${CATEGORIES.map((c) => `<button class="btn" style="justify-content:flex-start" data-quick-habit="${c.key}"><span style="width:10px;height:10px;border-radius:50%;background:${c.color};display:inline-block"></span>${esc(c.label)}</button>`).join("")}
        </div>
        <div style="margin-top:18px;border-top:1px solid var(--border);padding-top:14px">
          <div class="card-sub" style="margin-bottom:8px;font-weight:600">Recent Sessions</div>
          <div class="list">
            ${state.sessions.slice(0, 3).map((s) => `<div class="list-item" style="padding:9px 12px"><div class="list-main"><div class="list-title" style="font-size:0.86rem">${esc(catLabel(s.category))}</div><div class="list-meta">${formatTimeAgo(s.createdAt)}</div></div><span class="badge badge-teal">${s.minutes}m</span></div>`).join("") || `<div class="empty-state">No sessions logged yet.</div>`}
          </div>
        </div>
      </div>
    </div>`;
}

function estimateReadMin(item) {
  const words = `${item.title || ""} ${item.summary || ""}`.trim().split(/\s+/).length;
  return Math.max(1, Math.round(words / 45) + 1);
}

function updateSwapClasses() {
  const stage = document.getElementById("news-swap-stage");
  if (!stage) return;
  const cards = [...stage.querySelectorAll(".card-swap-item")];
  const n = cards.length;
  if (!n) return;
  cards.forEach((card, i) => {
    const rel = (i - newsState.swapIndex + n) % n;
    card.classList.remove("pos-0", "pos-1", "pos-2", "pos-3", "pos-hidden");
    card.classList.add(rel <= 3 ? `pos-${rel}` : "pos-hidden");
  });
  document.querySelectorAll(".swap-dot").forEach((d, i) => d.classList.toggle("active", i === newsState.swapIndex));
  const cur = newsState.items[newsState.swapIndex];
  const metaEl = document.getElementById("swap-active-meta");
  if (cur && metaEl) {
    metaEl.innerHTML = `<span class="eyebrow">${esc(cur.source)} • ${estimateReadMin(cur)} min read</span><h2 class="card-title" style="font-family:var(--font-serif);font-size:1.45rem;line-height:1.25">${esc(cur.title)}</h2><p class="card-sub">${esc(cur.summary || "")}</p>`;
  }
}

function startNewsSwapTimer() {
  clearInterval(swapTimer);
  swapTimer = setInterval(() => {
    if (activeTab !== "news" || newsState.swapPaused || articleReader.open) return;
    const n = Math.min(5, newsState.items.length);
    if (n <= 1) return;
    newsState.swapIndex = (newsState.swapIndex + 1) % n;
    updateSwapClasses();
  }, 5200);
}

function renderNews() {
  const w = weatherState.data;
  const deck = newsState.items.slice(0, 5);
  const activeCard = deck[newsState.swapIndex] || deck[0] || null;
  const rest = newsState.items.slice(5);
  return `
    <div class="grid grid-2" style="margin-bottom:18px">
      <div class="card tilt-card">
        <div class="card-header">
          <div><h2 class="card-title">Live Weather</h2><p class="card-sub">${w ? `${esc(w.city)} • Updated ${esc(weatherState.updatedAt)}` : "Powered by Open-Meteo (online feature)"}</p></div>
          <button class="btn btn-sm" data-action="refresh-weather">${weatherState.loading ? "Loading…" : "Refresh"}</button>
        </div>
        ${weatherState.error ? `<div class="badge badge-amber" style="margin-bottom:10px">${esc(weatherState.error)}</div>` : ""}
        ${w ? `<div style="display:flex;align-items:baseline;gap:14px;margin-bottom:10px">
          <div style="font-size:2.4rem;font-weight:800">${w.temp}°C</div>
          <div><div style="font-weight:600">${esc(w.condition)}</div><div class="card-sub">Feels like ${w.feelsLike}°C • Humidity ${w.humidity}% • Wind ${w.wind} km/h</div></div>
        </div>` : `<div class="card-sub" style="margin-bottom:10px">Tap Refresh while online to load real-time local weather.</div>`}
        <form id="city-form" style="display:flex;gap:8px;margin-top:8px">
          <input class="input" name="city" placeholder="Change city (e.g. Chennai, London)" value="${esc(state.profile.city)}" />
          <button class="btn btn-primary" type="submit">Set</button>
        </form>
      </div>

      <div class="card tilt-card">
        <div class="card-header">
          <div><h2 class="card-title">Editorial News Desk</h2><p class="card-sub">Requires internet. Bookmarked stories stay readable offline.</p></div>
          <span class="badge ${navigator.onLine ? "badge-green" : "badge-amber"}">${navigator.onLine ? "Online" : "Offline"}</span>
        </div>
        <form id="news-form" style="display:flex;gap:8px;margin-bottom:10px">
          <input class="input" name="q" placeholder="Search topic or city…" value="${esc(newsState.query)}" />
          <button class="btn btn-primary" type="submit">${newsState.loading ? "Fetching…" : "Generate"}</button>
        </form>
        <div class="chips">
          ${["Technology", "Artificial Intelligence", "Robotics", "Science", "Cybersecurity", "Business", "World News", "Education", "Latest Developments"].map((q) => `<button class="chip" data-news-preset="${esc(q)}">${esc(q)}</button>`).join("")}
        </div>
      </div>
    </div>

    ${renderLocationSelectorCard()}
    ${newsState.error ? `<div class="card" style="margin-bottom:16px;border-color:rgba(245,158,11,0.4)"><div class="badge badge-amber">${esc(newsState.error)}</div></div>` : ""}

    ${deck.length ? `
      <div class="card" style="margin-bottom:20px;overflow:visible">
        <div class="news-swap-section">
          <div class="news-swap-meta">
            <div id="swap-active-meta">
              <span class="eyebrow">${esc(activeCard.source)} • ${estimateReadMin(activeCard)} min read</span>
              <h2 class="card-title" style="font-family:var(--font-serif);font-size:1.45rem;line-height:1.25">${esc(activeCard.title)}</h2>
              <p class="card-sub">${esc(activeCard.summary || "")}</p>
            </div>
            <div class="btn-row" style="margin-top:6px">
              <button class="btn btn-sm btn-primary" data-open-article-src="live" data-open-article-idx="${newsState.swapIndex}">Read Story</button>
              <button class="btn btn-sm" data-swap-dir="-1" aria-label="Previous card">←</button>
              <button class="btn btn-sm" data-swap-dir="1" aria-label="Next card">→</button>
            </div>
            <div class="swap-dots">
              ${deck.map((_, i) => `<button class="swap-dot ${i === newsState.swapIndex ? "active" : ""}" data-swap-to="${i}" aria-label="Show story ${i + 1}"></button>`).join("")}
            </div>
          </div>

          <div class="news-swap-stage" id="news-swap-stage">
            ${deck.map((item, i) => {
              const rel = (i - newsState.swapIndex + deck.length) % deck.length;
              const posCls = rel <= 3 ? `pos-${rel}` : "pos-hidden";
              return `<article class="card-swap-item ${posCls}" data-open-article-src="live" data-open-article-idx="${i}">
                <div class="swap-media">
                  ${item.imageUrl ? `<img src="${esc(item.imageUrl)}" alt="${esc(item.title)}" loading="lazy" referrerpolicy="no-referrer" />` : ""}
                </div>
                <div class="swap-scrim"></div>
                <div class="swap-content">
                  <span class="badge badge-blue" style="width:fit-content">${esc(item.source)} • ${estimateReadMin(item)} min</span>
                  <h3 class="swap-title">${esc(item.title)}</h3>
                  <div class="card-sub" style="margin:0;color:rgba(255,255,255,0.72)">${esc(item.publishedAt)}</div>
                </div>
              </article>`;
            }).join("")}
          </div>
        </div>
      </div>` : ""}

    <div class="card" style="margin-bottom:16px">
      <div class="card-header">
        <div><h2 class="card-title">${rest.length ? `More Headlines (${rest.length})` : `Live Headlines (${newsState.items.length})`}</h2><p class="card-sub">${newsState.updatedAt ? `Updated ${esc(newsState.updatedAt)} • Official images & distraction-free reader` : "Generate a feed above to fetch live stories"}</p></div>
      </div>
      <div class="list">
        ${rest.map((item, i) => {
          const idx = i + 5;
          const saved = state.savedNews.some((s) => s.url === item.url && s.title === item.title);
          return `<div class="list-item" style="cursor:pointer;align-items:center" data-open-article-src="live" data-open-article-idx="${idx}">
            ${item.imageUrl ? `<div class="news-thumb"><img src="${esc(item.imageUrl)}" alt="" loading="lazy" referrerpolicy="no-referrer" /></div>` : ""}
            <div class="list-main">
              <div class="list-title">${esc(item.title)}</div>
              <div class="list-meta">${esc(item.source)} • ${esc(item.publishedAt)} • ${estimateReadMin(item)} min read</div>
              ${item.summary ? `<div class="list-meta" style="margin-top:4px">${esc(item.summary)}</div>` : ""}
            </div>
            <button class="btn btn-sm ${saved ? "" : "btn-primary"}" data-save-news="${esc(item.id)}" ${saved ? "disabled" : ""}>${saved ? "Saved" : "Save"}</button>
          </div>`;
        }).join("") || (!deck.length ? `<div class="empty-state">${newsState.loading ? "Fetching live publisher headlines…" : "Tap Generate to fetch live news stories."}</div>` : "")}
      </div>
    </div>

    <div class="card">
      <div class="card-header"><div><h2 class="card-title">Saved News (Offline Ready • ${state.savedNews.length})</h2><p class="card-sub">Always available on your device without internet.</p></div></div>
      <div class="list">
        ${state.savedNews.map((n, i) => `<div class="list-item" style="cursor:pointer;align-items:center" data-open-article-src="saved" data-open-article-idx="${i}">
          ${n.imageUrl ? `<div class="news-thumb"><img src="${esc(n.imageUrl)}" alt="" loading="lazy" referrerpolicy="no-referrer" /></div>` : ""}
          <div class="list-main">
            <div class="list-title">${esc(n.title)}</div>
            <div class="list-meta">${esc(n.source)} • ${esc(n.publishedAt || "")}</div>
            ${n.summary ? `<div class="list-meta" style="margin-top:4px">${esc(n.summary)}</div>` : ""}
          </div>
          <button class="btn btn-sm btn-danger" data-del-saved-news="${esc(n.id)}">Remove</button>
        </div>`).join("") || `<div class="empty-state">Bookmark any headline above to keep it offline.</div>`}
      </div>
    </div>`;
}

async function fetchDistrictNews(refresh = false) {
  const selState = state.profile.indiaState || "Tamil Nadu";
  const selDist = state.profile.indiaDistrict || "Chengalpattu";
  const selCat = newsState.localCategory || "All";
  if (!navigator.onLine) {
    newsState.loading = false;
    newsState.error = "You are offline. Local news discovery requires internet — your Saved News stays readable offline.";
    render();
    return;
  }
  newsState.loading = true;
  newsState.error = null;
  render();
  try {
    const params = new URLSearchParams({ state: selState, district: selDist, category: selCat });
    if (refresh) params.set("refresh", "1");
    const res = await fetch(`/api/news/local?${params.toString()}`);
    if (!res.ok) throw new Error("Local news API unavailable");
    const json = await res.json();
    newsState.items = (json.articles || []).map((a) => ({
      ...a,
      imageUrl: a.imageUrl || "",
    }));
    newsState.swapIndex = 0;
    startNewsSwapTimer();
    newsState.updatedAt = new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
    newsState.loading = false;
    render();
  } catch {
    // Graceful fallback to general RSS search if backend route isn't running locally
    newsState.loading = false;
    await fetchLiveNews(`${selDist} ${selState} news`);
  }
}

function renderLocationSelectorCard() {
  const states = Object.keys(INDIA_STATES_DISTRICTS).sort();
  const selState = state.profile.indiaState || "Tamil Nadu";
  const districts = INDIA_STATES_DISTRICTS[selState] || [];
  const selDist = districts.includes(state.profile.indiaDistrict) ? state.profile.indiaDistrict : (districts[0] || "");
  return `
    <div class="card card-tight" style="margin-bottom:16px">
      <form id="india-loc-form" style="display:flex;gap:10px;align-items:flex-end;flex-wrap:wrap">
        <div class="field" style="flex:1;min-width:170px;margin:0">
          <label class="label">State</label>
          <select class="select" name="indiaState" id="india-state-select">
            ${states.map((st) => `<option value="${esc(st)}" ${st === selState ? "selected" : ""}>${esc(st)}</option>`).join("")}
          </select>
        </div>
        <div class="field" style="flex:1;min-width:170px;margin:0">
          <label class="label">District</label>
          <select class="select" name="indiaDistrict" id="india-district-select">
            ${districts.map((d) => `<option value="${esc(d)}" ${d === selDist ? "selected" : ""}>${esc(d)}</option>`).join("")}
          </select>
        </div>
        <button class="btn btn-primary" type="submit">${newsState.loading ? "Discovering…" : "Load District News"}</button>
      </form>
      <div class="chips" style="margin-top:12px">
        ${LOCAL_NEWS_CATEGORIES.slice(0, 8).map((c) => `<button class="chip ${(newsState.localCategory || "All") === c ? "active" : ""}" data-local-news-cat="${esc(c)}">${esc(c)}</button>`).join("")}
      </div>
    </div>`;
}

let storiesCtrl = null;
function getStoriesCtrl() {
  if (!storiesCtrl) {
    storiesCtrl = new StoriesController({
      onRender: () => render(),
      onToast: (m) => showToast(m),
    });
  }
  return storiesCtrl;
}

let gmailCtrl = null;
let profileDropdownOpen = false;

function getGmailCtrl() {
  if (!gmailCtrl) {
    gmailCtrl = new GmailSecurityController({
      onRender: () => render(),
      onToast: (m) => showToast(m),
      onAuthChange: () => renderProfileMenu(),
    });
    gmailCtrl.checkStatus();
  }
  return gmailCtrl;
}

function userInitials(name) {
  const parts = String(name || "M").trim().split(/\s+/).filter(Boolean);
  return parts.length >= 2 ? (parts[0][0] + parts[1][0]).toUpperCase() : parts[0].slice(0, 2).toUpperCase();
}

function avatarHtml(prof, fallbackName) {
  if (prof?.picture) {
    return `<img src="${esc(prof.picture)}" alt="${esc(prof.name || fallbackName)}" referrerpolicy="no-referrer" />`;
  }
  return `<span>${esc(userInitials(prof?.name || fallbackName))}</span>`;
}

function renderProfileMenu() {
  const btn = document.getElementById("profile-avatar-btn");
  const dd = document.getElementById("profile-dropdown");
  if (!btn || !dd) return;
  const auth = gmailCtrl?.auth || {};
  const prof = auth.connected ? auth.profile : null;
  const displayName = prof?.name || state.profile.displayName || "Member";
  const email = prof?.email || "Not connected to Google";

  btn.innerHTML = avatarHtml(prof, displayName);
  btn.setAttribute("aria-expanded", String(profileDropdownOpen));
  dd.classList.toggle("hidden", !profileDropdownOpen);

  dd.innerHTML = `
    <div class="profile-dd-head">
      <div class="profile-dd-avatar">${avatarHtml(prof, displayName)}</div>
      <div style="min-width:0;flex:1">
        <div style="font-weight:700;font-size:0.9rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(displayName)}</div>
        <div class="card-sub" style="margin:2px 0 0;font-size:0.75rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(email)}</div>
        ${auth.connected ? `<span class="badge badge-green" style="margin-top:4px">Google Verified</span>` : `<span class="badge" style="margin-top:4px">Local Workspace</span>`}
      </div>
    </div>
    <button class="profile-dd-item" data-dd-nav="profile"><span>Manage Account</span><span>→</span></button>
    <button class="profile-dd-item" data-dd-nav="inbox"><span>Gmail Connection Settings</span><span>→</span></button>
    <button class="profile-dd-item" data-dd-nav="profile"><span>Privacy &amp; Security</span><span>→</span></button>
    <button class="profile-dd-item" data-dd-nav="profile"><span>Notification Preferences</span><span>→</span></button>
    <button class="profile-dd-item" data-dd-action="toggle-theme"><span>Theme Settings</span><span class="badge">${esc(state.profile.themeMode)}</span></button>
    <button class="profile-dd-item" data-dd-nav="settings"><span>Settings &amp; Backup</span><span>→</span></button>
    <div class="profile-dd-sep"></div>
    ${auth.connected
      ? `<button class="profile-dd-item danger" data-dd-action="signout"><span>Sign Out &amp; Disconnect Gmail</span><span>⎋</span></button>`
      : `<button class="profile-dd-item" data-dd-action="connect-google"><span>Continue with Google</span><span>→</span></button>`}
  `;
}

function renderProfile() {
  const auth = getGmailCtrl().auth || {};
  const prof = auth.connected ? auth.profile : null;
  const displayName = state.profile.customDisplayName || prof?.name || state.profile.displayName || "Member";
  const email = prof?.email || "Not connected";
  const notif = state.profile.notifications || { suspicious: true, highRisk: true, sync: true, general: true };

  return `
    <!-- Unified Profile Card matching exact reference structure -->
    <form class="profile-ref-card" id="profile-display-name-form">
      <div class="profile-ref-top">
        <div class="profile-hero-avatar">
          <div class="profile-hero-avatar-inner">${avatarHtml(prof, displayName)}</div>
        </div>
        <div style="min-width:0;flex:1">
          <h2 class="profile-ref-name">${esc(displayName)}</h2>
          <p class="profile-ref-email">${esc(email)}</p>
          <div class="profile-ref-pills">
            <span class="profile-pill-outline">${auth.connected ? "Google Verified" : "Local Account"}</span>
            <span class="profile-pill-muted">${auth.connected ? "OAuth 2.0 Connected" : "Not Connected"}</span>
          </div>
        </div>
      </div>

      <div class="profile-ref-fields">
        <div>
          <label class="profile-ref-label" for="prof-display-name">Display Name</label>
          <input class="profile-ref-input" id="prof-display-name" name="displayName" value="${esc(displayName)}" placeholder="Your display name" required />
        </div>
        <div>
          <label class="profile-ref-label" for="prof-primary-email">Primary Email</label>
          <input class="profile-ref-input" id="prof-primary-email" value="${esc(email)}" readonly aria-readonly="true" style="cursor:default;opacity:0.9" />
        </div>
      </div>

      <div class="btn-row" style="justify-content:flex-end;margin-top:24px">
        ${auth.connected
          ? `<button class="btn btn-sm btn-danger" type="button" data-action="confirm-disconnect">Disconnect Google</button>`
          : `<button class="btn btn-sm" type="button" data-gmail-action="connect" ${!auth.configured ? "disabled" : ""}>Continue with Google</button>`}
        <button class="btn btn-sm btn-primary" type="submit">Save Changes</button>
      </div>
    </form>

    <div class="grid grid-2">
      <div class="card">
        <h3 class="card-title" style="margin-bottom:12px">Notification Preferences</h3>
        <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">Suspicious email alerts</div><div class="card-sub">Notify when phishing indicators are detected.</div></div><label class="switch"><input type="checkbox" data-notif-key="suspicious" ${notif.suspicious ? "checked" : ""} /><span class="slider"></span></label></div>
        <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">High-risk email warnings</div><div class="card-sub">Highlight critical SPF/DKIM/DMARC failures.</div></div><label class="switch"><input type="checkbox" data-notif-key="highRisk" ${notif.highRisk ? "checked" : ""} /><span class="slider"></span></label></div>
        <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">Synchronization updates</div><div class="card-sub">Show toast when new emails sync.</div></div><label class="switch"><input type="checkbox" data-notif-key="sync" ${notif.sync ? "checked" : ""} /><span class="slider"></span></label></div>
        <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">General app notifications</div><div class="card-sub">Focus timer and reminder updates.</div></div><label class="switch"><input type="checkbox" data-notif-key="general" ${notif.general ? "checked" : ""} /><span class="slider"></span></label></div>
      </div>

      <div class="card">
        <h3 class="card-title" style="margin-bottom:12px">Privacy &amp; Security</h3>
        <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">Online DNS/SPF/DMARC checks</div><div class="card-sub">Verify sender domains when connected.</div></div><label class="switch"><input type="checkbox" id="toggle-auto-dns" ${state.profile.autoAnalyzeOnline !== false ? "checked" : ""} /><span class="slider"></span></label></div>
        <div class="btn-row" style="margin-top:16px">
          <button class="btn btn-sm" data-action="export-data">Export Data JSON</button>
          <button class="btn btn-sm btn-danger" data-action="delete-email-history">Clear Email History</button>
          <button class="btn btn-sm btn-danger" data-action="reset-data">Delete All App Data</button>
        </div>
      </div>
    </div>`;
}

function renderInbox() {
  const oauthHtml = getGmailCtrl().render();
  if (!vaultUnlocked) {
    return `${oauthHtml}
      <div class="card pin-card" style="margin-top:20px">
        <div style="width:52px;height:52px;border-radius:16px;background:var(--surface-2);border:1px solid var(--border);display:grid;place-items:center;margin:0 auto 14px">${ICONS.lock}</div>
        <h2 class="card-title" style="font-size:1.25rem">Email Vault Locked</h2>
        <p class="card-sub" style="margin-bottom:18px">Enter your privacy PIN to view and analyze emails.<br/>Default PIN: <span class="mono">1234</span> (changeable in Settings).</p>
        <form id="pin-form">
          <input class="input mono" type="password" name="pin" maxlength="8" placeholder="Enter PIN" style="text-align:center;font-size:1.2rem;letter-spacing:0.25em;margin-bottom:12px" autofocus />
          <button class="btn btn-primary" type="submit" style="width:100%">Unlock Email Vault</button>
        </form>
      </div>`;
  }

  const filtered = state.emails.filter((e) => {
    const matchCat = emailFilter === "all" || (emailFilter === "spam" ? e.verdict === "fake_spam" : emailFilter === "unread" ? !e.read : e.categoryKey === emailFilter);
    const q = emailSearch.trim().toLowerCase();
    const matchQ = !q || `${e.sender} ${e.subject} ${e.body} ${e.categoryKey}`.toLowerCase().includes(q);
    return matchCat && matchQ;
  });
  const selected = state.emails.find((e) => e.id === selectedEmailId) || null;
  const verdictBadge = (v) => v === "fake_spam" ? `<span class="badge badge-red">Spam / Fake</span>` : v === "suspicious" ? `<span class="badge badge-amber">Suspicious</span>` : `<span class="badge badge-green">Verified</span>`;
  selectedEmailIds = new Set([...selectedEmailIds].filter((id) => state.emails.some((e) => e.id === id)));
  const selectedEmails = state.emails.filter((e) => selectedEmailIds.has(e.id));
  const allVisibleSelected = filtered.length > 0 && filtered.every((e) => selectedEmailIds.has(e.id));

  return `
    ${oauthHtml}
    <div class="card" style="margin-top:20px;margin-bottom:16px;border-color:var(--border-strong)">
      <div class="card-header" style="flex-wrap:wrap">
        <div>
          <h2 class="card-title">Automated Email Analysis &amp; Fake→Spam Engine</h2>
          <p class="card-sub">Checks sender domain MX / SPF / DMARC online via Google DNS-over-HTTPS, categorizes all emails into 23 categories, and quarantines fake/scam emails as Spam.</p>
        </div>
        <div class="btn-row">
          <button class="btn btn-primary" data-action="analyze-all-emails" ${emailAutoState.running ? "disabled" : ""}>
            ${emailAutoState.running ? `Analyzing ${emailAutoState.progress}/${emailAutoState.total}…` : "Auto-Analyze All Emails"}
          </button>
          <span class="badge ${navigator.onLine ? "badge-green" : "badge-amber"}">${navigator.onLine ? "Online DNS Check" : "Offline Rules"}</span>
        </div>
      </div>
      ${emailAutoState.status ? `<div class="card-sub" style="margin-bottom:10px;color:var(--teal)"><strong>Last run:</strong> ${esc(emailAutoState.status)}</div>` : ""}
      <div class="toggle-row">
        <div><div style="font-weight:600;font-size:0.88rem">Verify sender domains online automatically</div><div class="card-sub">Uses real MX/SPF/DMARC lookups to catch spoofed or non-existent domains.</div></div>
        <label class="switch"><input type="checkbox" id="toggle-auto-dns" ${state.profile.autoAnalyzeOnline !== false ? "checked" : ""} /><span class="slider"></span></label>
      </div>
      <form id="gmail-sync-form" style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px">
        <input class="input" name="clientId" placeholder="Optional: Google OAuth Client ID for live Gmail sync" value="${esc(state.profile.googleOAuthClientId || "")}" style="flex:1;min-width:240px" />
        <button class="btn" type="submit" ${gmailSyncBusy ? "disabled" : ""}>${gmailSyncBusy ? "Syncing Gmail…" : "Sync Gmail & Auto-Sort"}</button>
      </form>
      ${(state.emailAuditLog || []).length ? `<div style="margin-top:12px;border-top:1px solid var(--border);padding-top:10px"><div class="card-sub" style="font-weight:600;margin-bottom:6px">Automation Log</div>${state.emailAuditLog.slice(0, 3).map((a) => `<div class="card-sub">• <strong>${esc(a.action)}:</strong> ${esc(a.detail)} (${formatTimeAgo(a.ts)})</div>`).join("")}</div>` : ""}
    </div>

    <div class="grid grid-2" style="margin-bottom:16px">
      <div class="card">
        <div class="card-header">
          <div><h2 class="card-title">Add &amp; Analyze Email</h2><p class="card-sub">23-category classifier, DNS check, phishing &amp; priority scoring.</p></div>
          <button class="btn btn-sm" data-action="lock-vault">Lock Vault</button>
        </div>
        <form id="email-form">
          <div class="field"><label class="label">Sender Email</label><input class="input" name="sender" placeholder="e.g. alerts@bank.com" required /></div>
          <div class="field"><label class="label">Subject</label><input class="input" name="subject" placeholder="Email subject line" required /></div>
          <div class="field"><label class="label">Message Body</label><textarea class="textarea" name="body" placeholder="Paste email content to classify, detect spam/urgency, and generate action summary…" required></textarea></div>
          <div class="btn-row">
            <button class="btn btn-primary" type="submit">Analyze &amp; Save</button>
            <span class="badge ${navigator.onLine ? "badge-green" : "badge-amber"}">${navigator.onLine ? "Online DNS + Rules" : "Local Rules Active"}</span>
          </div>
        </form>
      </div>

      <div class="card">
        <div class="card-header"><div><h2 class="card-title">Custom Rules (${state.emailRules.length})</h2><p class="card-sub">Auto-route matching emails into your chosen category.</p></div></div>
        <form id="rule-form" style="display:grid;gap:8px;margin-bottom:12px">
          <input class="input" name="keyword" placeholder="Keyword (e.g. swiggy, payroll, github)" required />
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
            <select class="select" name="matchField"><option value="any">Match: Any</option><option value="sender">Sender</option><option value="subject">Subject</option></select>
            <select class="select" name="targetCategory">${EMAIL_CATEGORIES.map((c) => `<option value="${c.key}">${esc(c.label)}</option>`).join("")}</select>
          </div>
          <button class="btn" type="submit">Add Rule</button>
        </form>
        <div class="list">
          ${state.emailRules.map((r) => `<div class="list-item" style="padding:8px 12px"><div class="list-main"><div class="list-meta"><strong>${esc(r.keyword)}</strong> (${r.matchField}) → <span class="badge badge-blue">${esc(emailCatLabel(r.targetCategory))}</span></div></div><button class="btn btn-sm btn-danger" data-del-rule="${esc(r.id)}">✕</button></div>`).join("") || `<div class="card-sub">No custom rules yet.</div>`}
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-header" style="flex-wrap:wrap">
        <div>
          <h2 class="card-title">Vault Inbox (${filtered.length}/${state.emails.length})</h2>
          <p class="card-sub">Check one or more emails to analyze, categorize, or mark fake emails as spam.</p>
        </div>
        <div class="btn-row">
          <button class="btn btn-sm" data-action="toggle-select-all-emails">${allVisibleSelected ? "Unselect All" : "Select All Visible"}</button>
          <input class="input" id="email-search" placeholder="Search sender, subject, body…" value="${esc(emailSearch)}" style="max-width:240px" />
        </div>
      </div>
      <div class="chips" style="margin-bottom:14px">
        ${[["all", "All"], ["unread", "Unread"], ["spam", "Spam"], ["security", "Security"], ["bills", "Bills"], ["work", "Work"], ["finance", "Finance"], ["promotions", "Promotions"]].map(([k, l]) => `<button class="chip ${emailFilter === k ? "active" : ""}" data-email-filter="${k}">${l}</button>`).join("")}
      </div>

      ${selectedEmails.length ? `
        <div class="selection-bar">
          <div style="display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap">
            <div style="font-weight:700;font-size:0.9rem">
              ${selectedEmails.length} email${selectedEmails.length === 1 ? "" : "s"} selected
            </div>
            <button class="btn btn-sm" data-action="clear-email-selection">Clear Selection</button>
          </div>
          <div class="chips">
            ${selectedEmails.slice(0, 5).map((e) => `<span class="badge badge-blue">${esc(e.subject.slice(0, 34))}${e.subject.length > 34 ? "…" : ""}</span>`).join("")}
            ${selectedEmails.length > 5 ? `<span class="badge">+${selectedEmails.length - 5} more</span>` : ""}
          </div>
          <div class="btn-row" style="flex-wrap:wrap">
            <button class="btn btn-primary btn-sm" data-action="analyze-selected-emails" ${emailAutoState.running ? "disabled" : ""}>
              ${emailAutoState.running ? `Analyzing ${emailAutoState.progress}/${emailAutoState.total}…` : "Analyze Selected (Online)"}
            </button>
            <select class="select" id="bulk-category-select" style="max-width:200px;padding:6px 10px;font-size:0.82rem">
              ${EMAIL_CATEGORIES.map((c) => `<option value="${c.key}">${esc(c.label)}</option>`).join("")}
            </select>
            <button class="btn btn-sm" data-action="categorize-selected-emails">Apply Category</button>
            <button class="btn btn-sm btn-danger" data-action="spam-selected-emails">Mark as Spam</button>
          </div>
        </div>` : ""}

      ${selected ? `
        <div class="card card-tight" style="margin-bottom:14px;background:var(--bg-elev);border-color:var(--border-strong)">
          <div class="card-header">
            <div>
              <h3 class="card-title">${esc(selected.subject)}</h3>
              <div class="card-sub">From: ${esc(selected.sender)} • ${esc(selected.receivedAt || "")}</div>
            </div>
            <button class="btn btn-sm" data-action="close-email">Close</button>
          </div>
          <div class="btn-row" style="margin-bottom:10px">
            ${verdictBadge(selected.verdict)}
            <span class="badge badge-blue">${esc(emailCatLabel(selected.categoryKey))}</span>
            ${selected.dnsVerified === true ? `<span class="badge badge-green">DNS Verified</span>` : selected.dnsVerified === false ? `<span class="badge badge-red">Fake / No MX</span>` : ""}
            <span class="badge">Priority: ${esc(selected.priority)}</span>
            <span class="badge">Trust: ${selected.trustScore}%</span>
            <span class="badge">Importance: ${selected.importanceScore}%</span>
            <span class="badge">Engine: ${esc(selected.analysisEngine)}</span>
          </div>
          ${selected.dnsDetails ? `<div class="card-sub" style="margin-bottom:6px"><strong>Domain Check:</strong> ${esc(selected.dnsDetails)}</div>` : ""}
          <div class="card-sub" style="margin-bottom:6px"><strong>Summary:</strong> ${esc(selected.summary)}</div>
          <div class="card-sub" style="margin-bottom:6px"><strong>Recommended Action:</strong> ${esc(selected.recommendedAction)} (~${selected.estimatedMinutes}m)</div>
          ${selected.spamSignals?.length ? `<div class="card-sub" style="color:var(--red);margin-bottom:6px"><strong>Spam Signals:</strong> ${esc(selected.spamSignals.join(", "))}</div>` : ""}
          ${selected.urgentSignals?.length ? `<div class="card-sub" style="color:var(--amber);margin-bottom:6px"><strong>Urgent Signals:</strong> ${esc(selected.urgentSignals.join(", "))}</div>` : ""}
          <p style="font-size:0.9rem;line-height:1.55;white-space:pre-wrap;border-top:1px solid var(--border);padding-top:10px">${esc(selected.body)}</p>
          <div class="btn-row" style="margin-top:10px">
            <select class="select" id="reclassify-select" style="max-width:210px">
              ${EMAIL_CATEGORIES.map((c) => `<option value="${c.key}" ${c.key === selected.categoryKey ? "selected" : ""}>${esc(c.label)}</option>`).join("")}
            </select>
            <button class="btn btn-sm" data-reclassify="${esc(selected.id)}">Update & Learn Domain</button>
            <button class="btn btn-sm btn-danger" data-del-email="${esc(selected.id)}">Delete</button>
          </div>
        </div>` : ""}

      <div class="list">
        ${filtered.map((e) => {
          const isSel = selectedEmailIds.has(e.id);
          const isOpen = selectedEmailId === e.id;
          return `<div class="list-item ${e.read ? "" : "unread"} ${isSel ? "selected" : ""}">
          <input class="email-check" type="checkbox" data-select-email="${esc(e.id)}" ${isSel ? "checked" : ""} aria-label="Select ${esc(e.subject)}" />
          <div class="list-main" style="cursor:pointer" data-open-email="${esc(e.id)}">
            <div class="list-title">${esc(e.subject)} ${isSel ? `<span class="badge badge-blue">Selected</span>` : ""} ${isOpen ? `<span class="badge badge-teal">Viewing</span>` : ""}</div>
            <div class="list-meta">${esc(e.sender)} • ${esc(e.receivedAt || "")}</div>
            <div class="btn-row" style="margin-top:6px">${verdictBadge(e.verdict)}<span class="badge badge-blue">${esc(emailCatLabel(e.categoryKey))}</span>${e.dnsVerified === true ? `<span class="badge badge-green">DNS ✓</span>` : e.dnsVerified === false ? `<span class="badge badge-red">Fake Domain</span>` : ""}<span class="badge">Trust ${e.trustScore}%</span></div>
          </div>
          <div class="btn-row">
            <button class="btn btn-sm" data-toggle-read="${esc(e.id)}">${e.read ? "Unread" : "Read"}</button>
            <button class="btn btn-sm btn-danger" data-del-email="${esc(e.id)}">Delete</button>
          </div>
        </div>`;
        }).join("") || `<div class="empty-state">No emails match this filter.</div>`}
      </div>
    </div>`;
}

function renderQueries() {
  const q = globalQuery.trim().toLowerCase();
  const match = (str) => !q || String(str || "").toLowerCase().includes(q);
  const notes = state.notes.filter((n) => match(n.body) || match(n.category));
  const rems = state.reminders.filter((r) => match(r.title) || match(r.category));
  const emails = state.emails.filter((e) => match(e.subject) || match(e.sender) || match(e.body));
  const news = state.savedNews.filter((n) => match(n.title) || match(n.summary));

  return `
    <div class="card" style="margin-bottom:16px">
      <h2 class="card-title">Universal Local Search</h2>
      <p class="card-sub" style="margin-bottom:12px">Instantly search notes, reminders, emails, and saved news — 100% offline.</p>
      <input class="input" id="global-query-input" placeholder="Search across your entire workspace…" value="${esc(globalQuery)}" />
    </div>
    <div class="grid grid-2">
      <div class="card"><h3 class="card-title" style="margin-bottom:10px">Notes (${notes.length})</h3><div class="list">${notes.slice(0, 6).map((n) => `<div class="list-item"><div class="list-main"><div class="list-meta">${esc(n.body)}</div><span class="badge" style="margin-top:6px">${esc(catLabel(n.category))}</span></div></div>`).join("") || `<div class="empty-state">No matching notes.</div>`}</div></div>
      <div class="card"><h3 class="card-title" style="margin-bottom:10px">Reminders (${rems.length})</h3><div class="list">${rems.slice(0, 6).map((r) => `<div class="list-item"><div class="list-main"><div class="list-title">${esc(r.title)}</div><div class="list-meta">${esc(r.time)} • ${esc(r.tier)}</div></div></div>`).join("") || `<div class="empty-state">No matching reminders.</div>`}</div></div>
      <div class="card"><h3 class="card-title" style="margin-bottom:10px">Emails (${emails.length})</h3><div class="list">${emails.slice(0, 6).map((e) => `<div class="list-item"><div class="list-main"><div class="list-title">${esc(e.subject)}</div><div class="list-meta">${esc(e.sender)} • ${esc(emailCatLabel(e.categoryKey))}</div></div></div>`).join("") || `<div class="empty-state">No matching emails.</div>`}</div></div>
      <div class="card"><h3 class="card-title" style="margin-bottom:10px">Saved News (${news.length})</h3><div class="list">${news.slice(0, 6).map((n) => `<div class="list-item"><div class="list-main"><div class="list-title">${esc(n.title)}</div><div class="list-meta">${esc(n.source)}</div></div></div>`).join("") || `<div class="empty-state">No matching saved news.</div>`}</div></div>
    </div>`;
}

function renderCompanion() {
  return `
    <div class="card">
      <div class="card-header">
        <div><h2 class="card-title">Day-2-Dech Companion</h2><p class="card-sub">Workspace-aware local assistant powered by your live on-device data.</p></div>
        <button class="btn btn-sm" data-action="clear-chat">Clear Chat</button>
      </div>
      <div class="chat-log" id="chat-log">
        ${state.companionMessages.map((m) => `<div class="msg ${m.role === "user" ? "msg-user" : "msg-assistant"}">${esc(m.text)}</div>`).join("")}
      </div>
      <div class="chips" style="margin-bottom:10px">
        ${["Summarize my day", "Email status", "Pending alerts", "Weather update"].map((p) => `<button class="chip" data-chat-prompt="${esc(p)}">${esc(p)}</button>`).join("")}
      </div>
      <form id="chat-form" style="display:flex;gap:8px">
        <input class="input" name="msg" placeholder="Ask about your focus time, reminders, emails…" required />
        <button class="btn btn-primary" type="submit">Send</button>
      </form>
    </div>`;
}

function renderAlerts() {
  const pending = state.events.filter((e) => !e.choice);
  const resolved = state.events.filter((e) => Boolean(e.choice));
  return `
    <div class="grid grid-2" style="margin-bottom:16px">
      <div class="card">
        <h2 class="card-title" style="margin-bottom:12px">Add Reminder</h2>
        <form id="reminder-form">
          <div class="field"><label class="label">Title</label><input class="input" name="title" placeholder="e.g. Take evening medication" required /></div>
          <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:8px">
            <div class="field"><label class="label">Category</label><select class="select" name="category">${CATEGORIES.map((c) => `<option value="${c.key}">${esc(c.label)}</option>`).join("")}</select></div>
            <div class="field"><label class="label">Tier</label><select class="select" name="tier"><option value="critical">Critical</option><option value="important" selected>Important</option><option value="routine">Routine</option></select></div>
            <div class="field"><label class="label">Time</label><input class="input" type="time" name="time" value="09:00" /></div>
          </div>
          <button class="btn btn-primary" type="submit">Create Reminder</button>
        </form>
      </div>
      <div class="card">
        <h2 class="card-title" style="margin-bottom:12px">Trusted Contacts (${state.contacts.length})</h2>
        <form id="contact-form" style="display:grid;gap:8px;margin-bottom:12px">
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
            <input class="input" name="name" placeholder="Name" required />
            <input class="input" name="relation" placeholder="Relation (Family/Doctor)" />
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
            <input class="input" name="email" type="email" placeholder="Email" required />
            <input class="input" name="phone" placeholder="Phone (optional)" />
          </div>
          <button class="btn" type="submit">Add Contact</button>
        </form>
        <div class="list">
          ${state.contacts.map((c) => `<div class="list-item" style="padding:9px 12px"><div class="list-main"><div class="list-title" style="font-size:0.88rem">${esc(c.name)} <span class="badge">${esc(c.relation)}</span></div><div class="list-meta">${esc(c.email)}${c.phone ? ` • ${esc(c.phone)}` : ""}</div></div><button class="btn btn-sm btn-danger" data-del-contact="${esc(c.id)}">Remove</button></div>`).join("")}
        </div>
      </div>
    </div>

    <div class="card" style="margin-bottom:16px">
      <div class="card-header"><div><h2 class="card-title">Active Escalating Alerts (${pending.length})</h2><p class="card-sub">Resolve, snooze, or escalate pending reminder events.</p></div></div>
      <div class="list">
        ${pending.map((e) => `<div class="list-item ${e.tier}">
          <div class="list-main">
            <div class="list-title">${esc(e.title)}</div>
            <div class="list-meta">${esc(catLabel(e.category))} • Tier: ${esc(e.tier)} • Escalation L${e.escalationLevel} • ${formatTimeAgo(e.createdAt)}</div>
          </div>
          <div class="btn-row">
            <button class="btn btn-sm btn-primary" data-resolve-event="${esc(e.id)}" data-choice="done">Done</button>
            <button class="btn btn-sm" data-resolve-event="${esc(e.id)}" data-choice="snoozed">Snooze</button>
            <button class="btn btn-sm btn-danger" data-escalate-event="${esc(e.id)}">Escalate</button>
          </div>
        </div>`).join("") || `<div class="empty-state">All clear — no pending alerts.</div>`}
      </div>
    </div>

    <div class="card">
      <h2 class="card-title" style="margin-bottom:12px">Your Reminders (${state.reminders.length})</h2>
      <div class="list">
        ${state.reminders.map((r) => `<div class="list-item ${r.tier}">
          <div class="list-main">
            <div class="list-title">${esc(r.title)}</div>
            <div class="list-meta">${esc(r.time)} • ${esc(catLabel(r.category))} • <span class="badge ${r.tier === "critical" ? "badge-red" : r.tier === "important" ? "badge-amber" : ""}">${esc(r.tier)}</span></div>
          </div>
          <div class="btn-row">
            <button class="btn btn-sm" data-trigger-rem="${esc(r.id)}">Test Alert</button>
            <button class="btn btn-sm" data-toggle-rem="${esc(r.id)}">${r.enabled ? "Enabled" : "Paused"}</button>
            <button class="btn btn-sm btn-danger" data-del-rem="${esc(r.id)}">Delete</button>
          </div>
        </div>`).join("") || `<div class="empty-state">No reminders yet.</div>`}
      </div>
      ${resolved.length ? `<div style="margin-top:16px;border-top:1px solid var(--border);padding-top:12px"><div class="card-sub" style="font-weight:600;margin-bottom:8px">Recent History</div><div class="list">${resolved.slice(0, 5).map((e) => `<div class="list-item" style="padding:8px 12px"><div class="list-meta"><strong>${esc(e.title)}</strong> — ${esc(e.choice)} (${formatTimeAgo(e.resolvedAt || e.createdAt)})</div></div>`).join("")}</div></div>` : ""}
    </div>`;
}

function renderServices() {
  const num = parseFloat(unitValue) || 0;
  const converted = unitMode === "km_to_mi" ? `${(num * 0.621371).toFixed(2)} mi`
    : unitMode === "c_to_f" ? `${(num * 9 / 5 + 32).toFixed(1)} °F`
    : `${(num * 2.20462).toFixed(2)} lb`;
  let calcResult = "";
  if (calcExpr.trim()) {
    const safe = calcExpr.replace(/[^0-9+\-*/(). ]/g, "");
    try {
      calcResult = safe ? String(Function(`"use strict"; return (${safe})`)()) : "";
    } catch { calcResult = "Invalid expression"; }
  }

  return `
    <div class="grid grid-2">
      <div class="card">
        <h2 class="card-title">Quick Calculator</h2>
        <p class="card-sub" style="margin-bottom:10px">100% offline arithmetic helper.</p>
        <input class="input mono" id="calc-input" placeholder="e.g. (1250 * 0.18) + 45" value="${esc(calcExpr)}" />
        <div style="margin-top:12px;font-size:1.4rem;font-weight:700" class="mono" id="calc-out">${esc(calcResult || "—")}</div>
      </div>
      <div class="card">
        <h2 class="card-title">Unit Converter</h2>
        <p class="card-sub" style="margin-bottom:10px">Instant offline conversions.</p>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
          <input class="input mono" id="unit-input" type="number" value="${esc(unitValue)}" />
          <select class="select" id="unit-mode">
            <option value="km_to_mi" ${unitMode === "km_to_mi" ? "selected" : ""}>km → miles</option>
            <option value="c_to_f" ${unitMode === "c_to_f" ? "selected" : ""}>°C → °F</option>
            <option value="kg_to_lb" ${unitMode === "kg_to_lb" ? "selected" : ""}>kg → lb</option>
          </select>
        </div>
        <div style="margin-top:12px;font-size:1.4rem;font-weight:700" class="mono" id="unit-out">${esc(converted)}</div>
      </div>
      <div class="card">
        <h2 class="card-title">Emergency & Essential Numbers</h2>
        <p class="card-sub" style="margin-bottom:10px">Offline reference card (India defaults).</p>
        <div class="list">
          <div class="list-item"><span>Emergency (All-in-One)</span><strong class="mono">112</strong></div>
          <div class="list-item"><span>Ambulance</span><strong class="mono">108</strong></div>
          <div class="list-item"><span>Police</span><strong class="mono">100</strong></div>
          <div class="list-item"><span>Fire</span><strong class="mono">101</strong></div>
        </div>
      </div>
      <div class="card">
        <h2 class="card-title">Quick Shortcuts</h2>
        <p class="card-sub" style="margin-bottom:10px">Jump directly to your workspaces.</p>
        <div class="btn-row">
          <button class="btn" data-nav="today">Focus Timer</button>
          <button class="btn" data-nav="inbox">Email Vault</button>
          <button class="btn" data-nav="news">Smart News</button>
          <button class="btn" data-nav="alerts">Alerts</button>
          <button class="btn" data-nav="habits">Notes</button>
        </div>
      </div>
    </div>`;
}

function renderHabits() {
  return `
    <div class="grid grid-2">
      <div class="card">
        <h2 class="card-title" style="margin-bottom:12px">Add Note</h2>
        <form id="note-form">
          <div class="field"><label class="label">Category</label><select class="select" name="category">${CATEGORIES.map((c) => `<option value="${c.key}">${esc(c.label)}</option>`).join("")}</select></div>
          <div class="field"><label class="label">Note</label><textarea class="textarea" name="body" placeholder="Capture a thought, plan, or takeaway…" required></textarea></div>
          <button class="btn btn-primary" type="submit">Save Note</button>
        </form>
        <div class="list" style="margin-top:16px">
          ${state.notes.map((n) => `<div class="list-item"><div class="list-main"><div class="list-meta" style="color:var(--text);white-space:pre-wrap">${esc(n.body)}</div><div class="list-meta" style="margin-top:6px"><span class="badge">${esc(catLabel(n.category))}</span> • ${formatTimeAgo(n.createdAt)}</div></div><button class="btn btn-sm btn-danger" data-del-note="${esc(n.id)}">Delete</button></div>`).join("") || `<div class="empty-state">No notes yet.</div>`}
        </div>
      </div>
      <div class="card">
        <h2 class="card-title" style="margin-bottom:12px">Ritual & Habit Log (${state.habits.length})</h2>
        <div class="chips" style="margin-bottom:14px">
          ${CATEGORIES.map((c) => `<button class="chip" data-quick-habit="${c.key}">+ ${esc(c.label)}</button>`).join("")}
        </div>
        <div class="list">
          ${state.habits.slice(0, 20).map((h) => `<div class="list-item" style="padding:10px 12px"><div class="list-main"><div class="list-title" style="font-size:0.88rem">${esc(catLabel(h.category))}</div><div class="list-meta">${esc(h.source)} • ${formatTimeAgo(h.createdAt)}</div></div><button class="btn btn-sm btn-danger" data-del-habit="${esc(h.id)}">✕</button></div>`).join("") || `<div class="empty-state">Tap any category above to log a habit.</div>`}
        </div>
      </div>
    </div>`;
}

function renderInsights() {
  const ins = buildInsights(state);
  const maxMin = Math.max(30, ...ins.days.map((d) => d.minutes));
  return `
    <div class="grid grid-3" style="margin-bottom:16px">
      <div class="card card-tight"><div class="kpi-label">Total Focus Minutes</div><div class="kpi-value">${ins.totalMinutes}m</div></div>
      <div class="card card-tight"><div class="kpi-label">Alert Adherence</div><div class="kpi-value">${ins.adherencePct}%</div></div>
      <div class="card card-tight"><div class="kpi-label">Total Habits Logged</div><div class="kpi-value">${state.habits.length}</div></div>
    </div>
    <div class="grid grid-2">
      <div class="card">
        <h2 class="card-title">Last 7 Days Focus Minutes</h2>
        <div class="bar-chart">
          ${ins.days.map((d) => `<div class="bar-col"><div class="bar-val">${d.minutes}m</div><div class="bar-rect" style="height:${Math.max(4, Math.round((d.minutes / maxMin) * 115))}px"></div><div class="bar-label">${d.label}</div></div>`).join("")}
        </div>
      </div>
      <div class="card">
        <h2 class="card-title" style="margin-bottom:12px">Category Breakdown</h2>
        <div class="list">
          ${ins.byCategory.map((c) => {
            const pct = ins.totalMinutes > 0 ? Math.round((c.minutes / ins.totalMinutes) * 100) : 0;
            return `<div><div style="display:flex;justify-content:space-between;font-size:0.84rem;margin-bottom:4px"><span>${esc(c.label)}</span><span class="mono">${c.minutes}m • ${c.count} habits</span></div><div class="progress-track" style="margin-bottom:8px"><div class="progress-fill" style="width:${pct}%;background:${c.color}"></div></div></div>`;
          }).join("")}
        </div>
      </div>
    </div>`;
}

function renderSettings() {
  return `
    <div class="grid grid-2">
      <div class="card">
        <h2 class="card-title" style="margin-bottom:12px">Profile & Workspace</h2>
        <form id="profile-form">
          <div class="field"><label class="label">Display Name</label><input class="input" name="displayName" value="${esc(state.profile.displayName)}" /></div>
          <div class="field"><label class="label">Default City (News & Weather)</label><input class="input" name="city" value="${esc(state.profile.city)}" /></div>
          <button class="btn btn-primary" type="submit">Save Profile</button>
        </form>
        <div style="margin-top:16px">
          <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">Dark Theme</div><div class="card-sub">Switch between obsidian dark and crisp light mode.</div></div><label class="switch"><input type="checkbox" id="toggle-theme" ${state.profile.themeMode === "dark" ? "checked" : ""} /><span class="slider"></span></label></div>
          <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">Show Daily Quote</div><div class="card-sub">Display rotating focus quote on Today screen.</div></div><label class="switch"><input type="checkbox" id="toggle-quote" ${state.profile.dailyQuoteEnabled ? "checked" : ""} /><span class="slider"></span></label></div>
          <div class="toggle-row"><div><div style="font-weight:600;font-size:0.9rem">Quiet Hours</div><div class="card-sub">${esc(state.profile.quietHoursStart)} – ${esc(state.profile.quietHoursEnd)}</div></div><label class="switch"><input type="checkbox" id="toggle-quiet" ${state.profile.quietHoursEnabled ? "checked" : ""} /><span class="slider"></span></label></div>
        </div>
      </div>

      <div class="card">
        <h2 class="card-title" style="margin-bottom:12px">Security & Data Backup</h2>
        <form id="change-pin-form" style="margin-bottom:18px">
          <div class="field"><label class="label">New Email Vault PIN (4–8 digits)</label><input class="input mono" type="password" name="newPin" minlength="4" maxlength="8" placeholder="New PIN" required /></div>
          <button class="btn" type="submit">Update Vault PIN</button>
        </form>
        <div style="border-top:1px solid var(--border);padding-top:14px">
          <div class="card-sub" style="margin-bottom:10px">All data is stored locally in your browser (works 100% offline).</div>
          <div class="btn-row">
            <button class="btn" data-action="export-data">Export JSON Backup</button>
            <button class="btn btn-danger" data-action="reset-data">Reset All Data</button>
          </div>
        </div>
      </div>
    </div>`;
}

/* ---------- Shell Render & Event Delegation ---------- */
function render() {
  applyTheme();
  const pending = pendingAlertsCount();
  const activeMeta = TABS.find((t) => t.key === activeTab) || TABS[0];

  const navEl = document.getElementById("nav-list");
  if (navEl) {
    navEl.innerHTML = TABS.map((t) => `
      <button class="nav-item ${activeTab === t.key ? "active" : ""}" data-nav="${t.key}" title="${esc(t.label)}">
        ${ICONS[t.icon]}
        <span class="nav-label">${esc(t.label)}</span>
        ${t.key === "alerts" && pending > 0 ? `<span class="nav-badge">${pending}</span>` : ""}
      </button>`).join("");
  }

  const bottomEl = document.getElementById("bottombar");
  if (bottomEl) {
    bottomEl.innerHTML = BOTTOM_KEYS.map((k) => {
      const t = TABS.find((x) => x.key === k);
      return `<button class="bottom-btn ${activeTab === k ? "active" : ""}" data-nav="${t.key}">
        ${ICONS[t.icon]}
        <span>${esc(t.short)}</span>
        ${k === "alerts" && pending > 0 ? `<span class="bottom-badge">${pending}</span>` : ""}
      </button>`;
    }).join("");
  }

  const titleEl = document.getElementById("topbar-title");
  if (titleEl) titleEl.textContent = activeMeta.label;

  const vaultBtn = document.getElementById("vault-btn");
  if (vaultBtn) {
    vaultBtn.innerHTML = vaultUnlocked ? ICONS.unlock : ICONS.lock;
    vaultBtn.title = vaultUnlocked ? "Lock Email Vault" : "Open Email Vault";
  }
  const themeBtn = document.getElementById("theme-btn");
  if (themeBtn) {
    themeBtn.innerHTML = state.profile.themeMode === "dark" ? ICONS.sun : ICONS.moon;
    themeBtn.title = "Toggle light/dark theme";
  }

  const content = document.getElementById("content");
  if (!content) return;
  const views = {
    today: renderToday,
    news: renderNews,
    stories: () => getStoriesCtrl().render(),
    inbox: renderInbox,
    queries: renderQueries,
    companion: renderCompanion,
    alerts: renderAlerts,
    services: renderServices,
    habits: renderHabits,
    insights: renderInsights,
    profile: renderProfile,
    settings: renderSettings,
  };
  content.innerHTML = `<div class="view-enter">${(views[activeTab] || renderToday)()}</div>`;
  renderProfileMenu();
  updateNetworkStatus();

  if (activeTab === "companion") {
    const log = document.getElementById("chat-log");
    if (log) log.scrollTop = log.scrollHeight;
  }
  renderArticleReader();
}

/* ---------- Editorial Article Reader Overlay ---------- */
function openArticleReader(source, index) {
  const list = source === "saved" ? state.savedNews : newsState.items;
  const item = list[index];
  if (!item) return;
  articleReader = { ...articleReader, open: true, item, index, list, savedScrollY: window.scrollY };
  renderArticleReader();
}

function closeArticleReader() {
  if (!articleReader.open) return;
  const scrollY = articleReader.savedScrollY || 0;
  articleReader.open = false;
  articleReader.item = null;
  renderArticleReader();
  window.scrollTo({ top: scrollY, behavior: "instant" });
}

function renderArticleReader() {
  const root = document.getElementById("article-reader-root");
  if (!root) return;
  if (!articleReader.open || !articleReader.item) { root.innerHTML = ""; return; }
  const item = articleReader.item;
  const saved = state.savedNews.some((s) => s.url === item.url && s.title === item.title);
  const themeCls = articleReader.theme === "sepia" ? "theme-sepia" : articleReader.theme === "light" ? "theme-light" : "";
  const paragraphs = String(item.summary || "Open the original publisher link below to read the full story.").split(/\n+|(?<=[.!?])\s+(?=[A-Z])/).filter(Boolean);

  root.innerHTML = `
    <div class="article-progress" id="article-progress"></div>
    <div class="article-overlay ${themeCls}" id="article-overlay" role="dialog" aria-modal="true" aria-label="${esc(item.title)}">
      <div class="article-topbar">
        <button class="btn btn-sm" id="art-close">← Back to Feed</button>
        <div class="btn-row">
          <button class="btn btn-sm" id="art-font-dec" title="Smaller text">A-</button>
          <button class="btn btn-sm" id="art-font-inc" title="Larger text">A+</button>
          <button class="btn btn-sm" id="art-theme">${esc(articleReader.theme)}</button>
          <button class="btn btn-sm ${saved ? "" : "btn-primary"}" id="art-save" ${saved ? "disabled" : ""}>${saved ? "Saved" : "Bookmark"}</button>
          <button class="btn btn-sm" id="art-share">Share</button>
          ${articleReader.index > 0 ? `<button class="btn btn-sm" id="art-prev">Prev</button>` : ""}
          ${articleReader.index < articleReader.list.length - 1 ? `<button class="btn btn-sm" id="art-next">Next</button>` : ""}
        </div>
      </div>
      <article class="article-inner">
        <div class="eyebrow">${esc(item.category || "Editorial")} • ${estimateReadMin(item)} min read</div>
        <h1 class="article-headline">${esc(item.title)}</h1>
        <div class="btn-row" style="margin-bottom:22px">
          <span class="badge">${esc(item.source || "Publisher")}</span>
          <span class="badge">${esc(item.publishedAt || "")}</span>
        </div>
        ${item.imageUrl ? `<img class="article-hero-img" src="${esc(item.imageUrl)}" alt="${esc(item.title)}" referrerpolicy="no-referrer" />` : ""}
        <div class="article-body" style="font-size:${articleReader.fontSize}px">
          ${paragraphs.map((p) => `<p>${esc(p)}</p>`).join("")}
          ${item.url ? `<div style="margin-top:28px;padding-top:18px;border-top:1px solid var(--border)"><a class="btn btn-primary" href="${esc(item.url)}" target="_blank" rel="noopener noreferrer">Read Full Article at Publisher ↗</a></div>` : ""}
        </div>
      </article>
    </div>`;

  const ov = document.getElementById("article-overlay");
  const bar = document.getElementById("article-progress");
  ov.onscroll = () => {
    const max = Math.max(1, ov.scrollHeight - ov.clientHeight);
    bar.style.width = `${Math.min(100, Math.round((ov.scrollTop / max) * 100))}%`;
  };
  document.getElementById("art-close").onclick = closeArticleReader;
  document.getElementById("art-font-dec").onclick = () => { articleReader.fontSize = Math.max(14, articleReader.fontSize - 2); renderArticleReader(); };
  document.getElementById("art-font-inc").onclick = () => { articleReader.fontSize = Math.min(26, articleReader.fontSize + 2); renderArticleReader(); };
  document.getElementById("art-theme").onclick = () => {
    const order = ["dark", "sepia", "light"];
    articleReader.theme = order[(order.indexOf(articleReader.theme) + 1) % order.length];
    renderArticleReader();
  };
  document.getElementById("art-save").onclick = () => {
    if (!saved) { state.savedNews.unshift({ ...item, id: uid() }); persistAndRender(); showToast("Bookmarked for offline reading"); }
  };
  document.getElementById("art-share").onclick = () => {
    if (navigator.share && item.url) navigator.share({ title: item.title, url: item.url }).catch(() => {});
    else if (item.url) { navigator.clipboard?.writeText(item.url); showToast("Article link copied"); }
  };
  const prevBtn = document.getElementById("art-prev");
  if (prevBtn) prevBtn.onclick = () => openArticleReader(articleReader.list === state.savedNews ? "saved" : "live", articleReader.index - 1);
  const nextBtn = document.getElementById("art-next");
  if (nextBtn) nextBtn.onclick = () => openArticleReader(articleReader.list === state.savedNews ? "saved" : "live", articleReader.index + 1);
}

/* ---------- Command Palette (Ctrl+K) ---------- */
function getCommands() {
  return [
    ...TABS.map((t) => ({ label: `Go to ${t.label}`, tag: "Navigate", run: () => openTab(t.key) })),
    { label: "Toggle Dark / Light Theme", tag: "Action", run: () => { state.profile.themeMode = state.profile.themeMode === "dark" ? "light" : "dark"; persistAndRender(); } },
    { label: "Toggle Sidebar Collapse", tag: "Action", run: toggleSidebarCollapse },
    { label: "Start / Pause Focus Timer", tag: "Focus", run: () => { openTab("today"); timer.running ? pauseTimer() : startTimer(); } },
    { label: "Refresh Live News & Weather", tag: "News", run: () => { openTab("news"); fetchLiveWeather(); fetchLiveNews(); } },
    { label: "Sync Gmail Inbox", tag: "Gmail", run: () => { openTab("inbox"); getGmailCtrl().syncMessages({ incremental: true }); } },
    { label: "Lock / Open Email Vault", tag: "Security", run: () => { if (vaultUnlocked) { vaultUnlocked = false; render(); showToast("Vault locked"); } else openTab("inbox"); } },
  ];
}
function openCmdPalette() {
  cmdOpen = true; cmdQuery = ""; cmdIndex = 0;
  document.getElementById("cmd-backdrop")?.classList.remove("hidden");
  const inp = document.getElementById("cmd-input");
  if (inp) { inp.value = ""; inp.focus(); }
  renderCmdResults();
}
function closeCmdPalette() {
  cmdOpen = false;
  document.getElementById("cmd-backdrop")?.classList.add("hidden");
}
function renderCmdResults() {
  const el = document.getElementById("cmd-results");
  if (!el) return;
  const q = cmdQuery.trim().toLowerCase();
  const list = getCommands().filter((c) => !q || `${c.label} ${c.tag}`.toLowerCase().includes(q));
  if (cmdIndex >= list.length) cmdIndex = 0;
  el.innerHTML = list.map((c, i) => `<button class="cmd-item ${i === cmdIndex ? "active" : ""}" data-cmd-idx="${i}"><span>${esc(c.label)}</span><span class="badge">${esc(c.tag)}</span></button>`).join("") || `<div class="empty-state">No matching commands.</div>`;
  el.querySelectorAll("[data-cmd-idx]").forEach((btn) => {
    btn.onclick = () => { const c = list[Number(btn.dataset.cmdIdx)]; closeCmdPalette(); c?.run(); };
  });
}

function toggleSidebarCollapse() {
  const shell = document.getElementById("app-shell");
  if (!shell) return;
  const collapsed = shell.classList.toggle("sidebar-collapsed");
  localStorage.setItem("dtd_sidebar_collapsed", collapsed ? "1" : "0");
}

function updateLiveClock() {
  const el = document.getElementById("live-clock");
  if (!el) return;
  el.textContent = new Date().toLocaleString([], { weekday: "short", month: "short", day: "numeric", hour: "2-digit", minute: "2-digit" });
}

/* ---------- Timer Controls ---------- */
function startTimer() {
  if (timer.running) return;
  timer.running = true;
  timer.intervalId = setInterval(() => {
    timer.remainingSec -= 1;
    if (timer.remainingSec <= 0) {
      clearInterval(timer.intervalId);
      timer.intervalId = null;
      timer.running = false;
      logCompletedTimer(timer.targetMinutes);
      timer.remainingSec = timer.targetMinutes * 60;
      render();
      return;
    }
    const disp = document.getElementById("timer-display");
    const prog = document.getElementById("timer-progress");
    if (disp) disp.textContent = formatTimer(timer.remainingSec);
    if (prog) prog.style.width = `${Math.min(100, Math.round(((timer.targetMinutes * 60 - timer.remainingSec) / (timer.targetMinutes * 60)) * 100))}%`;
  }, 1000);
  render();
}

function pauseTimer() {
  if (timer.intervalId) clearInterval(timer.intervalId);
  timer.intervalId = null;
  timer.running = false;
  render();
}

function logCompletedTimer(minutes) {
  const safeMin = Math.max(1, Math.round(minutes));
  state.sessions.unshift({ id: uid(), category: timer.category, minutes: safeMin, createdAt: Date.now() });
  saveState(state);
  showToast(`Logged ${safeMin}m ${catLabel(timer.category)} session`);
}

/* ---------- Event Listeners ---------- */
document.addEventListener("click", (e) => {
  if (storiesCtrl && storiesCtrl.handleClick(e)) return;
  if (gmailCtrl && gmailCtrl.handleClick(e)) return;
  const lnc = e.target.closest("[data-local-news-cat]")?.dataset.localNewsCat;
  if (lnc) { newsState.localCategory = lnc; fetchDistrictNews(false); return; }
  const ddNav = e.target.closest("[data-dd-nav]")?.dataset.ddNav;
  if (ddNav) { profileDropdownOpen = false; renderProfileMenu(); openTab(ddNav); return; }
  const ddAct = e.target.closest("[data-dd-action]")?.dataset.ddAction;
  if (ddAct) {
    profileDropdownOpen = false;
    renderProfileMenu();
    if (ddAct === "toggle-theme") { state.profile.themeMode = state.profile.themeMode === "dark" ? "light" : "dark"; persistAndRender(); }
    else if (ddAct === "signout") getGmailCtrl().disconnectGmail();
    else if (ddAct === "connect-google") getGmailCtrl().connectGmail();
    return;
  }
  if (!e.target.closest("#profile-menu-wrap") && profileDropdownOpen) {
    profileDropdownOpen = false;
    renderProfileMenu();
  }
  const nav = e.target.closest("[data-nav]");
  if (nav) { openTab(nav.dataset.nav); return; }

  const tCat = e.target.closest("[data-timer-cat]");
  if (tCat) { timer.category = tCat.dataset.timerCat; render(); return; }

  const tMin = e.target.closest("[data-timer-min]");
  if (tMin) {
    pauseTimer();
    timer.targetMinutes = Number(tMin.dataset.timerMin);
    timer.remainingSec = timer.targetMinutes * 60;
    render();
    return;
  }

  const qHabit = e.target.closest("[data-quick-habit]");
  if (qHabit) {
    const id = uid();
    state.habits.unshift({ id, category: qHabit.dataset.quickHabit, source: "quick", createdAt: Date.now() });
    saveState(state);
    showToast(`Logged ${catLabel(qHabit.dataset.quickHabit)} habit`, "Undo", () => {
      state.habits = state.habits.filter((h) => h.id !== id);
      persistAndRender();
    });
    render();
    return;
  }

  const action = e.target.closest("[data-action]")?.dataset.action;
  if (action === "confirm-disconnect") {
    if (confirm("Disconnect your Google account and revoke Gmail access?")) {
      getGmailCtrl().disconnectGmail();
    }
    return;
  }
  if (action === "delete-email-history") {
    state.emailAuditLog = [];
    if (gmailCtrl) gmailCtrl.messages = [];
    persistAndRender();
    showToast("Email analysis history cleared");
    return;
  }
  if (action === "timer-toggle") { timer.running ? pauseTimer() : startTimer(); return; }
  if (action === "timer-reset") { pauseTimer(); timer.remainingSec = timer.targetMinutes * 60; render(); return; }
  if (action === "timer-complete") {
    const elapsed = Math.max(1, Math.round((timer.targetMinutes * 60 - timer.remainingSec) / 60) || timer.targetMinutes);
    pauseTimer();
    timer.remainingSec = timer.targetMinutes * 60;
    logCompletedTimer(elapsed);
    render();
    return;
  }
  if (action === "shuffle-quote") { quoteIndex = (quoteIndex + 1) % DAILY_QUOTES.length; render(); return; }
  if (action === "fav-quote") {
    const q = DAILY_QUOTES[quoteIndex % DAILY_QUOTES.length];
    const has = state.profile.favoriteQuoteIds.includes(q.id);
    state.profile.favoriteQuoteIds = has ? state.profile.favoriteQuoteIds.filter((i) => i !== q.id) : [...state.profile.favoriteQuoteIds, q.id];
    persistAndRender();
    showToast(has ? "Removed from favorites" : "Saved to favorite quotes");
    return;
  }
  if (action === "note-quote") {
    const q = DAILY_QUOTES[quoteIndex % DAILY_QUOTES.length];
    state.notes.unshift({ id: uid(), category: "focus", body: `“${q.text}” — ${q.author}`, createdAt: Date.now() });
    persistAndRender();
    showToast("Quote saved to Notes");
    return;
  }
  if (action === "refresh-weather") { fetchLiveWeather(); return; }
  if (action === "analyze-all-emails") { analyzeAllEmailsAutomation(false); return; }
  if (action === "analyze-selected-emails") { analyzeEmailsByIds([...selectedEmailIds], "Analyze Selected"); return; }
  if (action === "clear-email-selection") { selectedEmailIds.clear(); render(); return; }
  if (action === "toggle-select-all-emails") {
    const visible = state.emails.filter((e) => {
      const matchCat = emailFilter === "all" || (emailFilter === "spam" ? e.verdict === "fake_spam" : emailFilter === "unread" ? !e.read : e.categoryKey === emailFilter);
      const q = emailSearch.trim().toLowerCase();
      return matchCat && (!q || `${e.sender} ${e.subject} ${e.body} ${e.categoryKey}`.toLowerCase().includes(q));
    });
    const allSel = visible.length > 0 && visible.every((e) => selectedEmailIds.has(e.id));
    if (allSel) visible.forEach((e) => selectedEmailIds.delete(e.id));
    else visible.forEach((e) => selectedEmailIds.add(e.id));
    render();
    return;
  }
  if (action === "categorize-selected-emails") {
    const newCat = document.getElementById("bulk-category-select")?.value;
    if (!newCat || !selectedEmailIds.size) return;
    let count = 0;
    state.emails.forEach((em) => {
      if (selectedEmailIds.has(em.id)) {
        em.categoryKey = newCat;
        const dom = extractDomain(em.sender);
        if (dom) state.learnedDomains[dom] = newCat;
        count++;
      }
    });
    logEmailAudit("Categorize Selected", `Moved ${count} email(s) → ${emailCatLabel(newCat)}`);
    persistAndRender();
    showToast(`Categorized ${count} selected email(s) → ${emailCatLabel(newCat)}`);
    return;
  }
  if (action === "spam-selected-emails") {
    if (!selectedEmailIds.size) return;
    let count = 0;
    state.emails.forEach((em) => {
      if (selectedEmailIds.has(em.id)) {
        em.categoryKey = "spam";
        em.verdict = "fake_spam";
        em.priority = "Low";
        em.priorityLevel = "low";
        em.trustScore = Math.min(em.trustScore || 15, 15);
        count++;
      }
    });
    logEmailAudit("Mark Selected Spam", `Marked ${count} email(s) as fake/spam`);
    persistAndRender();
    showToast(`Marked ${count} selected email(s) as Spam`);
    return;
  }
  if (action === "lock-vault") { vaultUnlocked = false; selectedEmailId = null; selectedEmailIds.clear(); render(); showToast("Email Vault locked"); return; }
  if (action === "close-email") { selectedEmailId = null; render(); return; }
  if (action === "clear-chat") { state.companionMessages = []; persistAndRender(); showToast("Chat cleared"); return; }
  if (action === "export-data") {
    const blob = new Blob([JSON.stringify(state, null, 2)], { type: "application/json" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = `day-2-dech-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    showToast("Backup exported");
    return;
  }
  if (action === "reset-data") {
    if (confirm("Reset all local Day-2-Dech data back to defaults?")) {
      state = clearState();
      vaultUnlocked = false;
      selectedEmailId = null;
      render();
      showToast("Local data reset");
    }
    return;
  }

  const newsPreset = e.target.closest("[data-news-preset]");
  if (newsPreset) { fetchLiveNews(newsPreset.dataset.newsPreset); return; }

  const saveNews = e.target.closest("[data-save-news]");
  if (saveNews) {
    e.stopPropagation();
    const item = newsState.items.find((n) => n.id === saveNews.dataset.saveNews);
    if (item) { state.savedNews.unshift({ ...item, id: uid() }); persistAndRender(); showToast("Saved for offline reading"); }
    return;
  }
  const delSaved = e.target.closest("[data-del-saved-news]");
  if (delSaved) { e.stopPropagation(); state.savedNews = state.savedNews.filter((n) => n.id !== delSaved.dataset.delSavedNews); persistAndRender(); return; }

  const openArt = e.target.closest("[data-open-article-idx]");
  if (openArt) {
    openArticleReader(openArt.dataset.openArticleSrc || "live", Number(openArt.dataset.openArticleIdx));
    return;
  }
  const swapDir = e.target.closest("[data-swap-dir]");
  if (swapDir) {
    const n = Math.min(5, newsState.items.length);
    if (n > 1) {
      newsState.swapIndex = (newsState.swapIndex + Number(swapDir.dataset.swapDir) + n) % n;
      updateSwapClasses();
      startNewsSwapTimer();
    }
    return;
  }
  const swapTo = e.target.closest("[data-swap-to]");
  if (swapTo) {
    newsState.swapIndex = Number(swapTo.dataset.swapTo);
    updateSwapClasses();
    startNewsSwapTimer();
    return;
  }

  const eFilter = e.target.closest("[data-email-filter]");
  if (eFilter) { emailFilter = eFilter.dataset.emailFilter; render(); return; }

  const openEmail = e.target.closest("[data-open-email]");
  if (openEmail) {
    selectedEmailId = openEmail.dataset.openEmail;
    const em = state.emails.find((x) => x.id === selectedEmailId);
    if (em) em.read = true;
    persistAndRender();
    return;
  }
  const tRead = e.target.closest("[data-toggle-read]");
  if (tRead) {
    const em = state.emails.find((x) => x.id === tRead.dataset.toggleRead);
    if (em) em.read = !em.read;
    persistAndRender();
    return;
  }
  const delEmail = e.target.closest("[data-del-email]");
  if (delEmail) {
    const id = delEmail.dataset.delEmail;
    state.emails = state.emails.filter((x) => x.id !== id);
    if (selectedEmailId === id) selectedEmailId = null;
    persistAndRender();
    showToast("Email deleted");
    return;
  }
  const reclass = e.target.closest("[data-reclassify]");
  if (reclass) {
    const id = reclass.dataset.reclassify;
    const newCat = document.getElementById("reclassify-select").value;
    const em = state.emails.find((x) => x.id === id);
    if (em) {
      em.categoryKey = newCat;
      const dom = extractDomain(em.sender);
      if (dom) state.learnedDomains[dom] = newCat;
      persistAndRender();
      showToast(`Learned ${dom || "sender"} → ${emailCatLabel(newCat)}`);
    }
    return;
  }
  const delRule = e.target.closest("[data-del-rule]");
  if (delRule) { state.emailRules = state.emailRules.filter((r) => r.id !== delRule.dataset.delRule); persistAndRender(); return; }

  const chatPrompt = e.target.closest("[data-chat-prompt]");
  if (chatPrompt) {
    const text = chatPrompt.dataset.chatPrompt;
    state.companionMessages.push({ id: uid(), role: "user", text, createdAt: Date.now() });
    state.companionMessages.push({ id: uid(), role: "assistant", text: buildCompanionReply(text), createdAt: Date.now() });
    persistAndRender();
    return;
  }

  const trigRem = e.target.closest("[data-trigger-rem]");
  if (trigRem) {
    const r = state.reminders.find((x) => x.id === trigRem.dataset.triggerRem);
    if (r) {
      state.events.unshift({ id: uid(), reminderId: r.id, title: r.title, category: r.category, tier: r.tier, escalationLevel: 0, choice: null, createdAt: Date.now() });
      persistAndRender();
      showToast(`Triggered alert: ${r.title}`);
    }
    return;
  }
  const togRem = e.target.closest("[data-toggle-rem]");
  if (togRem) {
    const r = state.reminders.find((x) => x.id === togRem.dataset.toggleRem);
    if (r) r.enabled = !r.enabled;
    persistAndRender();
    return;
  }
  const delRem = e.target.closest("[data-del-rem]");
  if (delRem) { state.reminders = state.reminders.filter((x) => x.id !== delRem.dataset.delRem); persistAndRender(); return; }
  const resEv = e.target.closest("[data-resolve-event]");
  if (resEv) {
    const ev = state.events.find((x) => x.id === resEv.dataset.resolveEvent);
    if (ev) { ev.choice = resEv.dataset.choice; ev.resolvedAt = Date.now(); }
    persistAndRender();
    showToast(`Alert marked ${resEv.dataset.choice}`);
    return;
  }
  const escEv = e.target.closest("[data-escalate-event]");
  if (escEv) {
    const ev = state.events.find((x) => x.id === escEv.dataset.escalateEvent);
    if (ev) ev.escalationLevel = Math.min(2, (ev.escalationLevel || 0) + 1);
    persistAndRender();
    showToast("Escalation level increased");
    return;
  }
  const delContact = e.target.closest("[data-del-contact]");
  if (delContact) { state.contacts = state.contacts.filter((c) => c.id !== delContact.dataset.delContact); persistAndRender(); return; }
  const delNote = e.target.closest("[data-del-note]");
  if (delNote) { state.notes = state.notes.filter((n) => n.id !== delNote.dataset.delNote); persistAndRender(); return; }
  const delHabit = e.target.closest("[data-del-habit]");
  if (delHabit) { state.habits = state.habits.filter((h) => h.id !== delHabit.dataset.delHabit); persistAndRender(); return; }
});

document.addEventListener("submit", (e) => {
  if (storiesCtrl && storiesCtrl.handleSubmit(e)) return;
  if (gmailCtrl && gmailCtrl.handleSubmit(e)) return;
  e.preventDefault();
  const fd = new FormData(e.target);

  if (e.target.id === "india-loc-form") {
    state.profile.indiaState = String(fd.get("indiaState") || "Tamil Nadu");
    state.profile.indiaDistrict = String(fd.get("indiaDistrict") || "");
    saveState(state);
    fetchDistrictNews(true);
    showToast(`Location saved: ${state.profile.indiaDistrict}, ${state.profile.indiaState}`);
    return;
  }

  if (e.target.id === "profile-display-name-form") {
    const val = String(fd.get("displayName") || "").trim();
    if (val) {
      state.profile.displayName = val;
      state.profile.customDisplayName = val;
      persistAndRender();
      showToast("Display name updated");
    }
    return;
  }
  if (e.target.id === "city-form") { fetchLiveWeather(String(fd.get("city") || "").trim()); return; }
  if (e.target.id === "news-form") { fetchLiveNews(String(fd.get("q") || "")); return; }
  if (e.target.id === "pin-form") {
    const pin = String(fd.get("pin") || "").trim();
    if (hashPin(pin) === state.profile.vaultPinHash) {
      vaultUnlocked = true;
      render();
      showToast("Email Vault unlocked");
    } else {
      showToast("Incorrect PIN (default is 1234)");
    }
    return;
  }
  if (e.target.id === "gmail-sync-form") {
    state.profile.googleOAuthClientId = String(fd.get("clientId") || "").trim();
    saveState(state);
    syncGmailAndAutoAnalyze();
    return;
  }
  if (e.target.id === "email-form") {
    const sender = String(fd.get("sender") || "").trim();
    const subject = String(fd.get("subject") || "").trim();
    const body = String(fd.get("body") || "").trim();
    const useOnline = state.profile.autoAnalyzeOnline !== false;
    (async () => {
      showToast(useOnline && navigator.onLine ? "Checking sender domain & analyzing…" : "Analyzing email…");
      const analysis = await analyzeEmailFull(sender, subject, body, state.emailRules, state.learnedDomains, useOnline);
      const id = uid();
      state.emails.unshift({ id, sender, subject, body, receivedAt: "Just now", read: false, ...analysis });
      logEmailAudit("Auto-Analyze", `${sender} → ${emailCatLabel(analysis.categoryKey)} (${analysis.verdict})`);
      selectedEmailId = id;
      persistAndRender();
      showToast(analysis.verdict === "fake_spam" ? "Fake/spam email detected & quarantined" : `Categorized → ${emailCatLabel(analysis.categoryKey)}`);
    })();
    return;
  }
  if (e.target.id === "rule-form") {
    state.emailRules.unshift({ id: uid(), keyword: String(fd.get("keyword")).trim(), matchField: String(fd.get("matchField")), targetCategory: String(fd.get("targetCategory")) });
    persistAndRender();
    showToast("Custom email rule added");
    return;
  }
  if (e.target.id === "chat-form") {
    const text = String(fd.get("msg") || "").trim();
    if (!text) return;
    state.companionMessages.push({ id: uid(), role: "user", text, createdAt: Date.now() });
    state.companionMessages.push({ id: uid(), role: "assistant", text: buildCompanionReply(text), createdAt: Date.now() });
    persistAndRender();
    return;
  }
  if (e.target.id === "reminder-form") {
    state.reminders.unshift({ id: uid(), title: String(fd.get("title")).trim(), category: String(fd.get("category")), tier: String(fd.get("tier")), time: String(fd.get("time") || "09:00"), enabled: true });
    persistAndRender();
    showToast("Reminder created");
    return;
  }
  if (e.target.id === "contact-form") {
    state.contacts.unshift({ id: uid(), name: String(fd.get("name")).trim(), relation: String(fd.get("relation") || "Trusted"), email: String(fd.get("email")).trim(), phone: String(fd.get("phone") || "").trim() });
    persistAndRender();
    showToast("Contact added");
    return;
  }
  if (e.target.id === "note-form") {
    state.notes.unshift({ id: uid(), category: String(fd.get("category")), body: String(fd.get("body")).trim(), createdAt: Date.now() });
    persistAndRender();
    showToast("Note saved");
    return;
  }
  if (e.target.id === "profile-form") {
    state.profile.displayName = String(fd.get("displayName") || "Member").trim() || "Member";
    state.profile.city = String(fd.get("city") || "").trim();
    persistAndRender();
    showToast("Profile updated");
    return;
  }
  if (e.target.id === "change-pin-form") {
    const np = String(fd.get("newPin") || "").trim();
    if (np.length >= 4 && np.length <= 8) {
      state.profile.vaultPinHash = hashPin(np);
      persistAndRender();
      showToast("Vault PIN updated");
    }
    return;
  }
});

document.addEventListener("input", (e) => {
  if (e.target.id === "email-search") { emailSearch = e.target.value; render(); document.getElementById("email-search")?.focus(); }
  if (e.target.id === "global-query-input") { globalQuery = e.target.value; render(); document.getElementById("global-query-input")?.focus(); }
  if (e.target.id === "calc-input") {
    calcExpr = e.target.value;
    const safe = calcExpr.replace(/[^0-9+\-*/(). ]/g, "");
    let res = "—";
    if (safe.trim()) { try { res = String(Function(`"use strict"; return (${safe})`)()); } catch { res = "Invalid"; } }
    const out = document.getElementById("calc-out");
    if (out) out.textContent = res;
  }
  if (e.target.id === "unit-input") {
    unitValue = e.target.value;
    const num = parseFloat(unitValue) || 0;
    const out = document.getElementById("unit-out");
    if (out) out.textContent = unitMode === "km_to_mi" ? `${(num * 0.621371).toFixed(2)} mi` : unitMode === "c_to_f" ? `${(num * 9 / 5 + 32).toFixed(1)} °F` : `${(num * 2.20462).toFixed(2)} lb`;
  }
});

document.addEventListener("change", (e) => {
  if (e.target.id === "india-state-select") {
    const st = e.target.value;
    const dists = INDIA_STATES_DISTRICTS[st] || [];
    state.profile.indiaState = st;
    state.profile.indiaDistrict = dists[0] || "";
    saveState(state);
    render();
    return;
  }
  if (e.target.id === "unit-mode") { unitMode = e.target.value; render(); }
  if (e.target.id === "toggle-theme") { state.profile.themeMode = e.target.checked ? "dark" : "light"; persistAndRender(); }
  if (e.target.id === "toggle-quote") { state.profile.dailyQuoteEnabled = e.target.checked; persistAndRender(); }
  if (e.target.id === "toggle-quiet") { state.profile.quietHoursEnabled = e.target.checked; persistAndRender(); }
  if (e.target.id === "toggle-auto-dns") { state.profile.autoAnalyzeOnline = e.target.checked; persistAndRender(); }
  if (e.target.dataset?.notifKey) {
    if (!state.profile.notifications) state.profile.notifications = { suspicious: true, highRisk: true, sync: true, general: true };
    state.profile.notifications[e.target.dataset.notifKey] = e.target.checked;
    saveState(state);
    showToast("Notification preference saved");
  }
  if (e.target.dataset?.selectEmail) {
    const id = e.target.dataset.selectEmail;
    if (e.target.checked) selectedEmailIds.add(id);
    else selectedEmailIds.delete(id);
    render();
  }
});

/* ---------- Boot ---------- */
window.addEventListener("DOMContentLoaded", () => {
  document.getElementById("menu-btn").onclick = () => {
    document.getElementById("sidebar").classList.toggle("open");
    document.getElementById("drawer-backdrop").classList.toggle("open");
  };
  document.getElementById("drawer-backdrop").onclick = () => {
    document.getElementById("sidebar").classList.remove("open");
    document.getElementById("drawer-backdrop").classList.remove("open");
  };
  document.getElementById("theme-btn").onclick = () => {
    state.profile.themeMode = state.profile.themeMode === "dark" ? "light" : "dark";
    persistAndRender();
  };
  document.getElementById("vault-btn").onclick = () => {
    if (vaultUnlocked) {
      vaultUnlocked = false;
      selectedEmailId = null;
      showToast("Email Vault locked");
      render();
    } else {
      openTab("inbox");
    }
  };
  document.getElementById("menu-btn").innerHTML = ICONS.menu;
  document.getElementById("sidebar-collapse-btn").onclick = toggleSidebarCollapse;
  if (localStorage.getItem("dtd_sidebar_collapsed") === "1") {
    document.getElementById("app-shell").classList.add("sidebar-collapsed");
  }
  document.getElementById("cmd-trigger").onclick = openCmdPalette;
  document.getElementById("cmd-backdrop").onclick = (ev) => { if (ev.target.id === "cmd-backdrop") closeCmdPalette(); };
  document.getElementById("cmd-input").oninput = (ev) => { cmdQuery = ev.target.value; cmdIndex = 0; renderCmdResults(); };

  // Global keyboard shortcuts (Ctrl+K Command Palette, Esc closes overlays)
  document.addEventListener("keydown", (ev) => {
    if ((ev.ctrlKey || ev.metaKey) && ev.key.toLowerCase() === "k") {
      ev.preventDefault();
      cmdOpen ? closeCmdPalette() : openCmdPalette();
      return;
    }
    if (ev.key === "Escape") {
      if (cmdOpen) { closeCmdPalette(); return; }
      if (articleReader.open) { closeArticleReader(); return; }
      if (gmailCtrl?.selectedId) { gmailCtrl.closeReaderSmoothly(); return; }
    }
    if (cmdOpen && (ev.key === "ArrowDown" || ev.key === "ArrowUp" || ev.key === "Enter")) {
      const q = cmdQuery.trim().toLowerCase();
      const list = getCommands().filter((c) => !q || `${c.label} ${c.tag}`.toLowerCase().includes(q));
      if (!list.length) return;
      if (ev.key === "ArrowDown") { ev.preventDefault(); cmdIndex = (cmdIndex + 1) % list.length; renderCmdResults(); }
      else if (ev.key === "ArrowUp") { ev.preventDefault(); cmdIndex = (cmdIndex - 1 + list.length) % list.length; renderCmdResults(); }
      else if (ev.key === "Enter") { ev.preventDefault(); const c = list[cmdIndex]; closeCmdPalette(); c?.run(); }
    }
  });

  // Cursor-tracking glow & click ripple on primary gold buttons
  document.addEventListener("pointermove", (ev) => {
    const btn = ev.target.closest?.(".btn-primary");
    if (!btn) return;
    const r = btn.getBoundingClientRect();
    btn.style.setProperty("--gx", `${ev.clientX - r.left}px`);
    btn.style.setProperty("--gy", `${ev.clientY - r.top}px`);
  }, { passive: true });
  document.addEventListener("click", (ev) => {
    const btn = ev.target.closest?.(".btn-primary");
    if (!btn) return;
    const r = btn.getBoundingClientRect();
    const rip = document.createElement("span");
    rip.className = "btn-ripple";
    rip.style.left = `${ev.clientX - r.left}px`;
    rip.style.top = `${ev.clientY - r.top}px`;
    btn.appendChild(rip);
    setTimeout(() => rip.remove(), 580);
  });

  // Subtle GPU-accelerated 3D tilt tracking on desktop only
  const canTilt = window.matchMedia("(hover: hover) and (pointer: fine)").matches && !window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (canTilt) {
    document.addEventListener("pointermove", (ev) => {
      const card = ev.target.closest?.(".tilt-card");
      if (!card) return;
      const r = card.getBoundingClientRect();
      const x = ev.clientX - r.left;
      const y = ev.clientY - r.top;
      const rx = ((y / r.height) - 0.5) * -4.2;
      const ry = ((x / r.width) - 0.5) * 4.2;
      card.style.setProperty("--mx", `${x}px`);
      card.style.setProperty("--my", `${y}px`);
      card.style.transform = `perspective(950px) rotateX(${rx.toFixed(2)}deg) rotateY(${ry.toFixed(2)}deg) translateY(-2px)`;
    });
    document.addEventListener("pointerout", (ev) => {
      const card = ev.target.closest?.(".tilt-card");
      if (card && !card.contains(ev.relatedTarget)) {
        card.style.transform = "";
      }
    });
  }

  document.getElementById("profile-avatar-btn").onclick = (ev) => {
    ev.stopPropagation();
    profileDropdownOpen = !profileDropdownOpen;
    renderProfileMenu();
  };
  getGmailCtrl(); // Preload OAuth profile status so real Google avatar shows immediately
  updateLiveClock();
  setInterval(updateLiveClock, 15000);

  window.addEventListener("online", () => { updateNetworkStatus(); showToast("Back online — live news & weather ready"); });
  window.addEventListener("offline", () => { updateNetworkStatus(); showToast("Offline mode — local workspace active"); });

  // Handle PWA shortcut deep links (?section=inbox)
  const section = new URLSearchParams(window.location.search).get("section");
  if (section && TABS.some((t) => t.key === section)) activeTab = section;

  // Register Service Worker for offline PWA support
  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("/service-worker.js", { scope: "/" }).catch(() => {});
  }

  render();
});
