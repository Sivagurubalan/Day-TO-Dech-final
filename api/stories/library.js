/**
 * Stories Library API (/api/stories/library)
 * - Primary: Project Gutenberg public-domain catalog via Gutendex (70,000+ works).
 * - Fallback: Open Library public search API when Gutendex is slow or unreachable.
 * - Server-side paginated and searchable.
 */
import { checkRateLimit, sendJson } from "../_lib/security.js";

const cache = new Map();
const CACHE_TTL_MS = 10 * 60_000;

const CATEGORY_TO_TOPIC = {
  "All": "classic literature",
  "Inspirational Stories": "inspiration",
  "Moral Stories": "ethics",
  "Motivational Stories": "success",
  "Life Lessons": "philosophy",
  "Emotional Stories": "drama",
  "Friendship Stories": "friendship",
  "Love and Relationships": "romance",
  "Mystery and Suspense": "mystery",
  "Adventure Stories": "adventure",
  "Science Fiction": "science fiction",
  "Historical Stories": "history",
  "Horror and Thriller": "horror",
  "Children's Stories": "children",
  "Success Stories": "biography",
  "Leadership Stories": "leadership",
  "Real-Life Inspired Stories": "biography",
  "Philosophical Stories": "philosophy",
  "Short Stories": "short stories",
  "Fantasy Stories": "fantasy",
  "Technology and Future Stories": "technology",
};

async function fetchGutendex(page, q, topic, category) {
  const params = new URLSearchParams({ page: String(page) });
  if (q) params.set("search", q);
  if (topic && topic !== "classic literature") params.set("topic", topic);

  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), 5000);
  try {
    const res = await fetch(`https://gutendex.com/books?${params.toString()}`, {
      signal: ctrl.signal,
      headers: { "User-Agent": "Day-2-Dech-Stories/1.0" },
    });
    if (!res.ok) throw new Error(`Gutendex HTTP ${res.status}`);
    const json = await res.json();
    const stories = (json.results || []).map((b) => ({
      id: `pg_${b.id}`,
      source: "Public Domain (Project Gutenberg)",
      isFiction: !(b.subjects || []).some((s) => /biography|history|autobiography/i.test(s)),
      title: b.title,
      author: (b.authors || []).map((a) => a.name).join(", ") || "Classic Author",
      category: category === "All" ? ((b.subjects || [])[0] || "Classic Literature").split(" -- ")[0] : category,
      coverUrl: b.formats?.["image/jpeg"] || "",
      readUrl: b.formats?.["text/html"] || b.formats?.["text/plain; charset=utf-8"] || `https://www.gutenberg.org/ebooks/${b.id}`,
      downloads: b.download_count || 0,
      keywords: (b.subjects || []).slice(0, 6),
      summary: `Public-domain work by ${(b.authors || []).map((a) => a.name).join(", ") || "Classic Author"}.`,
      readMinutes: Math.max(5, Math.min(40, Math.round(((b.download_count || 100) % 25) + 8))),
    }));
    return {
      totalCount: Number(json.count || stories.length),
      page,
      hasNext: Boolean(json.next),
      hasPrev: Boolean(json.previous),
      stories,
      provider: "gutendex",
    };
  } finally {
    clearTimeout(t);
  }
}

async function fetchOpenLibrary(page, q, topic, category) {
  const query = q || topic || "classic short stories";
  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), 6000);
  try {
    const res = await fetch(
      `https://openlibrary.org/search.json?q=${encodeURIComponent(query)}&page=${page}&limit=18&fields=key,title,author_name,cover_i,first_publish_year,subject`,
      { signal: ctrl.signal, headers: { "User-Agent": "Day-2-Dech-Stories/1.0" } }
    );
    if (!res.ok) throw new Error(`OpenLibrary HTTP ${res.status}`);
    const json = await res.json();
    const stories = (json.docs || []).map((d) => ({
      id: `ol_${String(d.key || "").replace(/[^a-zA-Z0-9]/g, "_")}`,
      source: "Open Library",
      isFiction: true,
      title: d.title,
      author: (d.author_name || []).slice(0, 2).join(", ") || "Author",
      category: category === "All" ? ((d.subject || [])[0] || "Literature") : category,
      coverUrl: d.cover_i ? `https://covers.openlibrary.org/b/id/${d.cover_i}-M.jpg` : "",
      readUrl: d.key ? `https://openlibrary.org${d.key}` : "https://openlibrary.org",
      keywords: (d.subject || []).slice(0, 6),
      summary: `${d.title} by ${(d.author_name || []).join(", ") || "Author"}${d.first_publish_year ? ` (${d.first_publish_year})` : ""}.`,
      readMinutes: 10,
    }));
    const totalCount = Number(json.numFound || stories.length);
    return {
      totalCount,
      page,
      hasNext: page * 18 < totalCount,
      hasPrev: page > 1,
      stories,
      provider: "openlibrary",
    };
  } finally {
    clearTimeout(t);
  }
}

export default async function handler(req, res) {
  if (!checkRateLimit(req, "stories_library", 45, 60_000)) {
    return sendJson(res, 429, { error: "Too many requests. Please wait a moment." });
  }
  const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  const page = Math.max(1, Number(url.searchParams.get("page") || 1));
  const q = String(url.searchParams.get("q") || "").trim().slice(0, 100);
  const category = String(url.searchParams.get("category") || "All").trim();
  const topic = CATEGORY_TO_TOPIC[category] ?? "classic literature";

  const cacheKey = `${page}|${q}|${topic}`.toLowerCase();
  const hit = cache.get(cacheKey);
  if (hit && Date.now() - hit.ts < CACHE_TTL_MS) {
    return sendJson(res, 200, { ...hit.data, cached: true });
  }

  let data;
  try {
    data = await fetchGutendex(page, q, topic, category);
  } catch {
    try {
      data = await fetchOpenLibrary(page, q, topic, category);
    } catch {
      return sendJson(res, 502, {
        error: "Public-domain story catalog is temporarily unavailable. Your offline built-in stories are still available.",
        stories: [],
      });
    }
  }

  cache.set(cacheKey, { ts: Date.now(), data });
  return sendJson(res, 200, { ...data, cached: false });
}
