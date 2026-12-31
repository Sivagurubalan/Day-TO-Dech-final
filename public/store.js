/* Day-2-Dech Offline-First Local Store & 23-Category Email Classification Engine */

const STORAGE_KEY = "daytodech_web_state_v1";

export const CATEGORIES = [
  { key: "health", label: "Health & Vitals", color: "#dc2626" },
  { key: "work", label: "Deep Work", color: "#2563eb" },
  { key: "focus", label: "Focus & Learning", color: "#0d9488" },
  { key: "chores", label: "Daily Chores", color: "#16a34a" },
  { key: "admin", label: "Admin & Life Ops", color: "#d97706" },
  { key: "social", label: "Social & Family", color: "#64748b" },
];

export const EMAIL_CATEGORIES = [
  { key: "important", label: "Important" },
  { key: "urgent", label: "Urgent" },
  { key: "work", label: "Work & Business" },
  { key: "personal", label: "Personal" },
  { key: "education", label: "Education & Studies" },
  { key: "finance", label: "Finance & Banking" },
  { key: "bills", label: "Bills & Payments" },
  { key: "shopping", label: "Shopping & Orders" },
  { key: "shipping", label: "Shipping & Deliveries" },
  { key: "travel", label: "Travel & Bookings" },
  { key: "promotions", label: "Promotions & Offers" },
  { key: "social", label: "Social Media" },
  { key: "newsletters", label: "Newsletters" },
  { key: "technology", label: "Technology & Software" },
  { key: "jobs", label: "Job Opportunities" },
  { key: "government", label: "Government & Official" },
  { key: "security", label: "Security Alerts" },
  { key: "subscriptions", label: "Subscriptions" },
  { key: "events", label: "Events & Invitations" },
  { key: "receipts", label: "Receipts & Invoices" },
  { key: "spam", label: "Spam & Suspicious" },
  { key: "needs_review", label: "Needs Review" },
  { key: "other", label: "Other" },
];

export const DAILY_QUOTES = [
  { id: 1, text: "Small consistent steps compound into remarkable calm.", author: "Day-2-Dech" },
  { id: 2, text: "Focus is saying no to a hundred good ideas so the right one can breathe.", author: "Steve Jobs" },
  { id: 3, text: "You do not rise to the level of your goals. You fall to the level of your systems.", author: "James Clear" },
  { id: 4, text: "Clarity precedes mastery.", author: "Robin Sharma" },
  { id: 5, text: "Protect your morning attention; it sets the tone for the entire ecosystem of your day.", author: "Day-2-Dech" },
  { id: 6, text: "Well-ordered habits free the mind for creative work.", author: "Seneca" },
  { id: 7, text: "Do less, with deeper care.", author: "Cal Newport" },
  { id: 8, text: "Quiet consistency outperforms bursts of urgency.", author: "Day-2-Dech" },
  { id: 9, text: "The secret of getting ahead is getting started.", author: "Mark Twain" },
  { id: 10, text: "Action cures anxiety faster than rumination.", author: "Day-2-Dech" },
];

export function uid() {
  return (crypto?.randomUUID?.() || ("id_" + Date.now() + "_" + Math.random().toString(36).slice(2, 8)));
}

export function hashPin(pin) {
  let h = 2166136261;
  const s = "dtd_salt_" + String(pin || "").trim();
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return (h >>> 0).toString(16);
}

export function defaultState() {
  const now = Date.now();
  return {
    profile: {
      displayName: "Member",
      themeMode: "dark",
      city: "Bengaluru",
      country: "India",
      latitude: 12.9716,
      longitude: 77.5946,
      quietHoursEnabled: false,
      quietHoursStart: "22:00",
      quietHoursEnd: "07:00",
      criticalBypass: true,
      dailyQuoteEnabled: true,
      vaultPinHash: hashPin("1234"),
      favoriteQuoteIds: [],
      autoAnalyzeOnline: true,
      googleOAuthClientId: "",
    },
    emailAuditLog: [],
    sessions: [
      { id: uid(), category: "work", minutes: 45, createdAt: now - 86400000 * 2 },
      { id: uid(), category: "focus", minutes: 25, createdAt: now - 86400000 * 1 },
      { id: uid(), category: "health", minutes: 20, createdAt: now - 3600000 * 3 },
    ],
    habits: [
      { id: uid(), category: "health", source: "quick", createdAt: now - 3600000 * 5 },
      { id: uid(), category: "focus", source: "quick", createdAt: now - 86400000 * 1 },
    ],
    notes: [
      {
        id: uid(),
        category: "focus",
        body: "Welcome to Day-2-Dech Web App! Everything except live Smart News and online Email analysis works 100% offline and stays stored privately in your browser.",
        createdAt: now - 3600000 * 2,
      },
    ],
    reminders: [
      { id: uid(), title: "Morning Hydration & Vitals", category: "health", tier: "critical", time: "08:00", enabled: true },
      { id: uid(), title: "Deep Work Block", category: "work", tier: "important", time: "10:00", enabled: true },
      { id: uid(), title: "Evening Inbox Review", category: "admin", tier: "routine", time: "18:30", enabled: true },
    ],
    events: [],
    contacts: [
      { id: uid(), name: "Trusted Contact", relation: "Family", email: "family@example.com", phone: "" },
    ],
    emails: [
      {
        id: uid(),
        sender: "security@github.com",
        subject: "New sign-in detected on your account",
        body: "We noticed a new sign-in to your GitHub account from Chrome on Windows. If this was you, no action is required. Otherwise review your security settings immediately.",
        receivedAt: "Today, 09:15",
        read: false,
        ...classifyEmail(
          "security@github.com",
          "New sign-in detected on your account",
          "We noticed a new sign-in to your GitHub account from Chrome on Windows. Review your security settings immediately.",
          [],
          {}
        ),
      },
      {
        id: uid(),
        sender: "billing@electricity.example",
        subject: "Invoice due: Monthly electricity bill",
        body: "Your electricity bill invoice #4482 for the current billing cycle is ready. Total due is $64.20. Please pay before the due date to avoid late fees.",
        receivedAt: "Yesterday",
        read: false,
        ...classifyEmail(
          "billing@electricity.example",
          "Invoice due: Monthly electricity bill",
          "Your electricity bill invoice #4482 for the current billing cycle is ready. Total due is $64.20.",
          [],
          {}
        ),
      },
      {
        id: uid(),
        sender: "winner-promo@free-gift-claim.xyz",
        subject: "URGENT: Claim your FREE $5000 lottery prize now!",
        body: "Congratulations! Click here immediately and send your bank password and OTP to verify and claim your guaranteed prize money today.",
        receivedAt: "Yesterday",
        read: false,
        ...classifyEmail(
          "winner-promo@free-gift-claim.xyz",
          "URGENT: Claim your FREE $5000 lottery prize now!",
          "Congratulations! Click here immediately and send your bank password and OTP to verify and claim your guaranteed prize money today.",
          [],
          {}
        ),
      },
    ],
    emailRules: [],
    learnedDomains: {},
    savedNews: [],
    companionMessages: [
      {
        id: uid(),
        role: "assistant",
        text: "Hi! I'm your Day-2-Dech local workspace companion. Ask me about your focus time, pending alerts, unread or spam emails, reminders, or habits — I answer straight from your live on-device data, even offline.",
        createdAt: now,
      },
    ],
  };
}

export function extractDomain(sender) {
  const m = String(sender || "").toLowerCase().match(/@([a-z0-9.-]+\.[a-z]{2,})/);
  return m ? m[1] : "";
}

/**
 * 23-category deterministic email classifier, spam/phishing detector & priority analyzer.
 */
export function classifyEmail(sender, subject, body, rules = [], learnedDomains = {}) {
  const s = String(sender || "").toLowerCase();
  const sub = String(subject || "").toLowerCase();
  const b = String(body || "").toLowerCase();
  const text = `${s} ${sub} ${b}`;
  const domain = extractDomain(s);

  const spamSignals = [];
  const urgentSignals = [];

  const spamPatterns = [
    ["urgent prize / lottery", /\b(lottery|winner|claim your prize|free gift|guaranteed money)\b/],
    ["credential request", /\b(send your password|share otp|verify bank password|wire transfer)\b/],
    ["suspicious TLD", /\.(xyz|top|click|gq|tk|ml)\b/],
    ["high-pressure lure", /\b(act now|limited time only|click here immediately|account suspended click)\b/],
  ];
  for (const [label, re] of spamPatterns) {
    if (re.test(text) || re.test(s)) spamSignals.push(label);
  }

  const urgentPatterns = [
    ["time-sensitive deadline", /\b(urgent|asap|immediately|due today|expires today|deadline)\b/],
    ["security action", /\b(unauthorized|new sign-in|password changed|suspicious login|2fa|two-factor)\b/],
    ["payment due", /\b(overdue|payment failed|final notice|due date)\b/],
  ];
  for (const [label, re] of urgentPatterns) {
    if (re.test(text)) urgentSignals.push(label);
  }

  // 1. Custom rule match
  let categoryKey = null;
  let analysisEngine = "local-rules";
  for (const r of rules) {
    const kw = String(r.keyword || "").toLowerCase().trim();
    if (!kw) continue;
    const hay = r.matchField === "sender" ? s : r.matchField === "subject" ? sub : text;
    if (hay.includes(kw)) {
      categoryKey = r.targetCategory;
      analysisEngine = "custom-rule";
      break;
    }
  }

  // 2. Learned sender domain
  if (!categoryKey && domain && learnedDomains[domain]) {
    categoryKey = learnedDomains[domain];
    analysisEngine = "learned-domain";
  }

  // 3. Heuristic 23-category mapping
  if (!categoryKey) {
    if (spamSignals.length >= 2) categoryKey = "spam";
    else if (/\b(sign-in|security alert|verification code|otp|two-factor|password reset)\b/.test(text)) categoryKey = "security";
    else if (/\b(invoice|bill due|electricity|water bill|broadband|autopay|due date)\b/.test(text)) categoryKey = "bills";
    else if (/\b(receipt|payment received|order confirmation|tax invoice)\b/.test(text)) categoryKey = "receipts";
    else if (/\b(shipped|out for delivery|tracking number|courier|package)\b/.test(text)) categoryKey = "shipping";
    else if (/\b(flight|hotel|itinerary|boarding pass|pnr|booking confirmed)\b/.test(text)) categoryKey = "travel";
    else if (/\b(job|interview|recruiter|hiring|offer letter|resume|application)\b/.test(text)) categoryKey = "jobs";
    else if (/\b(tax|government|passport|aadhaar|irs|ministry|official notice)\b/.test(text)) categoryKey = "government";
    else if (/\b(bank|statement|balance|credit card|loan|mutual fund|sip)\b/.test(text)) categoryKey = "finance";
    else if (/\b(subscription|renewal|membership|plan updated)\b/.test(text)) categoryKey = "subscriptions";
    else if (/\b(order|cart|checkout|amazon|flipkart|discount)\b/.test(text)) categoryKey = "shopping";
    else if (/\b(webinar|event|invitation|rsvp|calendar invite|meetup)\b/.test(text)) categoryKey = "events";
    else if (/\b(course|exam|university|assignment|lecture|scholarship|grade)\b/.test(text)) categoryKey = "education";
    else if (/\b(github|deploy|pull request|api|cloud|server|software|release)\b/.test(text)) categoryKey = "technology";
    else if (/\b(newsletter|digest|weekly roundup|edition|unsubscribe)\b/.test(text)) categoryKey = "newsletters";
    else if (/\b(sale|offer|promo|% off|coupon|deal)\b/.test(text)) categoryKey = "promotions";
    else if (/\b(liked your|commented|follower|linkedin|instagram|twitter)\b/.test(text)) categoryKey = "social";
    else if (/\b(meeting|project|sprint|deadline|client|proposal|quarterly)\b/.test(text)) categoryKey = "work";
    else if (urgentSignals.length > 0) categoryKey = "urgent";
    else if (/\b(important|action required|please review)\b/.test(text)) categoryKey = "important";
    else if (spamSignals.length === 1) categoryKey = "needs_review";
    else categoryKey = "personal";
  }

  let verdict = "authentic";
  let trustScore = 92;
  if (categoryKey === "spam" || spamSignals.length >= 2) {
    verdict = "fake_spam";
    trustScore = Math.max(8, 35 - spamSignals.length * 10);
  } else if (spamSignals.length === 1 || categoryKey === "needs_review") {
    verdict = "suspicious";
    trustScore = 54;
  } else if (categoryKey === "promotions" || categoryKey === "newsletters") {
    trustScore = 78;
  }

  let priorityLevel = "normal";
  let priority = "Medium";
  let importanceScore = 52;
  if (categoryKey === "security" || (urgentSignals.length >= 2 && verdict === "authentic")) {
    priorityLevel = "critical";
    priority = "Critical";
    importanceScore = 94;
  } else if (["urgent", "important", "bills", "finance", "government", "jobs"].includes(categoryKey)) {
    priorityLevel = "high";
    priority = "High";
    importanceScore = 80;
  } else if (["promotions", "newsletters", "social", "spam"].includes(categoryKey)) {
    priorityLevel = "low";
    priority = "Low";
    importanceScore = categoryKey === "spam" ? 10 : 28;
  }

  const needsReply = verdict === "authentic" && /\?|\b(please reply|let me know|confirm|schedule|can you|could you)\b/.test(text);
  const firstSentence = String(body || subject || "").trim().split(/(?<=[.!?])\s+/)[0] || "";
  const summary = firstSentence.slice(0, 180) || String(subject || "No summary available.");
  const recommendedAction =
    verdict === "fake_spam"
      ? "Do not click links or share credentials. Delete this message."
      : categoryKey === "security"
      ? "Verify the account activity directly in the official app."
      : categoryKey === "bills"
      ? "Check amount and schedule payment before the due date."
      : needsReply
      ? "Send a concise reply when you are in your admin block."
      : "Archive or keep for reference.";

  const estimatedMinutes = verdict === "fake_spam" ? 1 : priorityLevel === "critical" ? 5 : needsReply ? 4 : 2;
  const deadlineMatch = String(body || "").match(/\b(by|before|due)\s+([A-Za-z0-9 ,/-]{3,24})/i);

  return {
    categoryKey,
    verdict,
    priority,
    priorityLevel,
    trustScore,
    importanceScore,
    important: priorityLevel === "critical" || priorityLevel === "high",
    needsReply,
    summary,
    recommendedAction,
    estimatedMinutes,
    deadline: deadlineMatch ? deadlineMatch[0].slice(0, 40) : null,
    spamSignals,
    urgentSignals,
    analysisEngine,
  };
}

/**
 * Real online sender-domain authentication check via Google Public DNS-over-HTTPS (CORS-friendly).
 * Verifies MX record, SPF policy, and DMARC policy to catch fake/non-existent sender domains.
 */
const dnsCache = new Map();

export async function verifySenderDomainOnline(sender) {
  const domain = extractDomain(sender);
  if (!domain) {
    return { checked: false, domain: "", status: "missing-domain", hasMx: false, hasSpf: false, hasDmarc: false, signals: ["Missing or malformed sender domain"] };
  }
  if (dnsCache.has(domain)) return dnsCache.get(domain);
  if (!navigator.onLine) {
    return { checked: false, domain, status: "offline", hasMx: false, hasSpf: false, hasDmarc: false, signals: [] };
  }

  try {
    const [mxRes, txtRes, dmarcRes] = await Promise.all([
      fetch(`https://dns.google/resolve?name=${encodeURIComponent(domain)}&type=MX`),
      fetch(`https://dns.google/resolve?name=${encodeURIComponent(domain)}&type=TXT`),
      fetch(`https://dns.google/resolve?name=${encodeURIComponent("_dmarc." + domain)}&type=TXT`),
    ]);
    const mxJson = await mxRes.json();
    const txtJson = await txtRes.json();
    const dmarcJson = await dmarcRes.json();

    const nxDomain = mxJson.Status === 3;
    const hasMx = Array.isArray(mxJson.Answer) && mxJson.Answer.some((a) => a.type === 15);
    const hasSpf = Array.isArray(txtJson.Answer) && txtJson.Answer.some((a) => /v=spf1/i.test(String(a.data || "")));
    const hasDmarc = Array.isArray(dmarcJson.Answer) && dmarcJson.Answer.some((a) => /v=dmarc1/i.test(String(a.data || "")));

    const signals = [];
    if (nxDomain) signals.push(`Fake sender domain (${domain} does not exist)`);
    else if (!hasMx) signals.push(`No valid mail server (MX record missing for ${domain})`);
    if (hasSpf) signals.push("SPF verified");
    if (hasDmarc) signals.push("DMARC verified");

    const result = {
      checked: true,
      domain,
      nxDomain,
      hasMx,
      hasSpf,
      hasDmarc,
      signals,
      checkedAt: Date.now(),
    };
    dnsCache.set(domain, result);
    return result;
  } catch {
    return { checked: false, domain, status: "error", hasMx: false, hasSpf: false, hasDmarc: false, signals: [] };
  }
}

/**
 * Full automated analysis pipeline: local 23-category classifier + phishing rules + online DNS/SPF/DMARC check.
 * Automatically marks fake/non-existent/scam emails as spam.
 */
export async function analyzeEmailFull(sender, subject, body, rules = [], learnedDomains = {}, useOnline = true) {
  const base = classifyEmail(sender, subject, body, rules, learnedDomains);
  const spamSignals = [...(base.spamSignals || [])];
  let { categoryKey, verdict, trustScore, priority, priorityLevel, importanceScore, analysisEngine, recommendedAction } = base;
  let dnsInfo = null;

  if (useOnline && navigator.onLine) {
    dnsInfo = await verifySenderDomainOnline(sender);
    if (dnsInfo.checked) {
      analysisEngine = "online-dns+rules";
      if (dnsInfo.nxDomain || !dnsInfo.hasMx) {
        spamSignals.push(...dnsInfo.signals);
        verdict = "fake_spam";
        categoryKey = "spam";
        trustScore = Math.min(trustScore, dnsInfo.nxDomain ? 5 : 18);
        priority = "Low";
        priorityLevel = "low";
        importanceScore = Math.min(importanceScore, 12);
        recommendedAction = "Fake or unverified sender domain detected online. Quarantined as Spam — do not click links or reply.";
      } else {
        if (dnsInfo.hasSpf) trustScore = Math.min(99, trustScore + 4);
        if (dnsInfo.hasDmarc) trustScore = Math.min(99, trustScore + 4);
      }
    }
  }

  return {
    ...base,
    categoryKey,
    verdict,
    trustScore,
    priority,
    priorityLevel,
    importanceScore,
    important: priorityLevel === "critical" || priorityLevel === "high",
    spamSignals: [...new Set(spamSignals)],
    dnsVerified: dnsInfo?.checked ? (dnsInfo.hasMx && !dnsInfo.nxDomain) : null,
    dnsDetails: dnsInfo?.signals?.join(" • ") || "",
    recommendedAction,
    analysisEngine,
  };
}

export function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return defaultState();
    const parsed = JSON.parse(raw);
    return { ...defaultState(), ...parsed, profile: { ...defaultState().profile, ...(parsed.profile || {}) } };
  } catch {
    return defaultState();
  }
}

export function saveState(state) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch (err) {
    console.warn("Failed to persist state:", err);
  }
}

export function clearState() {
  localStorage.removeItem(STORAGE_KEY);
  return defaultState();
}

export function buildInsights(state) {
  const days = [];
  const dayNames = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
  const now = new Date();
  for (let i = 6; i >= 0; i--) {
    const d = new Date(now);
    d.setHours(0, 0, 0, 0);
    d.setDate(d.getDate() - i);
    const start = d.getTime();
    const end = start + 86400000;
    const minutes = state.sessions
      .filter((s) => s.createdAt >= start && s.createdAt < end)
      .reduce((sum, s) => sum + (Number(s.minutes) || 0), 0);
    const completions =
      state.habits.filter((h) => h.createdAt >= start && h.createdAt < end).length +
      state.events.filter((e) => e.choice === "done" && (e.resolvedAt || e.createdAt) >= start && (e.resolvedAt || e.createdAt) < end).length;
    days.push({ label: dayNames[d.getDay()], minutes, completions });
  }
  const byCategory = CATEGORIES.map((cat) => {
    const minutes = state.sessions.filter((s) => s.category === cat.key).reduce((sum, s) => sum + (Number(s.minutes) || 0), 0);
    const count = state.habits.filter((h) => h.category === cat.key).length;
    return { ...cat, minutes, count };
  });
  const totalMinutes = state.sessions.reduce((sum, s) => sum + (Number(s.minutes) || 0), 0);
  const resolved = state.events.filter((e) => Boolean(e.choice)).length;
  const doneEvents = state.events.filter((e) => e.choice === "done").length;
  const adherencePct = resolved > 0 ? Math.round((doneEvents / resolved) * 100) : 100;
  return { days, byCategory, totalMinutes, adherencePct };
}
