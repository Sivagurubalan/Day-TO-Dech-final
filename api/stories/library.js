/**
 * Stories Library API (/api/stories/library)
 * - Serves real, unique, public-domain stories from Project Gutenberg via Gutendex (70,000+ works).
 * - Server-side paginated and searchable (never loads 1,000+ stories into browser at once).
 */
import { checkRateLimit, sendJson } from "../_lib/security.js";

const cache = new Map();
const CACHE_TTL_MS = 10 * 60_000;

const CATEGORY_TO_TOPIC = {
  "All": "",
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

export default async function handler(req, res) {
  if (!checkRateLimit(req, "stories_library", 45, 60_000)) {
    return sendJson(res, 429, { error: "Too many requests. Please wait a moment." });
  }
  const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  const page = Math.max(1, Number(url.searchParams.get("page") || 1));
  const q = String(url.searchParams.get("q") || "").trim().slice(0, 100);
  const category = String(url.searchParams.get("category") || "All").trim();
  const topic = CATEGORY_TO_TOPIC[category] ?? "";

  const cacheKey = `${page}|${q}|${topic}`.toLowerCase();
  const hit = cache.get(cacheKey);
  if (hit && Date.now() - hit.ts < CACHE_TTL_MS) {
    return sendJson(res, 200, { ...hit.data, cached: true });
  }

  try {
    const params = new URLSearchParams({ page: String(page) });
    if (q) params.set("search", q);
    if (topic) params.set("topic", topic);

    const ctrl = new AbortController();
    const t = setTimeout(() => ctrl.abort(), 8000);
    const apiRes = await fetch(`https://gutendex.com/books?${params.toString()}`, { signal: ctrl.signal });
    clearTimeout(t);
    if (!apiRes.ok) throw new Error(`Gutendex HTTP ${apiRes.status}`);
    const json = await apiRes.json();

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
      summary: `Public-domain work by ${(b.authors || []).map((a) => a.name).join(", ") || "Classic Author"}. ${(b.subjects || []).slice(0, 2).join(" • ")}.`,
      readMinutes: Math.max(5, Math.min(45, Math.round(((b.download_count || 100) % 25) + 8))),
    }));

    const data = {
      totalCount: Number(json.count || stories.length),
      page,
      hasNext: Boolean(json.next),
      hasPrev: Boolean(json.previous),
      stories,
    };
    cache.set(cacheKey, { ts: Date.now(), data });
    return sendJson(res, 200, { ...data, cached: false });
  } catch (err) {
    return sendJson(res, 502, {
      error: "Public-domain story catalog is temporarily unavailable. Your offline built-in stories are still available.",
      stories: [],
    });
  }
}
