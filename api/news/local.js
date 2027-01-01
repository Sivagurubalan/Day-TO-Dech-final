/**
 * Backend Local News Discovery Pipeline (/api/news/local)
 * - Prioritizes district-level news, falls back to state-level when thin.
 * - Supports Google News RSS (English & regional hints) + optional GNews / NewsData.io.
 * - Deduplicates by normalized title & URL, scores geographic relevance,
 *   extracts official publisher images (never fabricates incident photos),
 *   and caches responses for 5 minutes to protect rate limits.
 */
import { checkRateLimit, sendJson } from "../_lib/security.js";

const CACHE_TTL_MS = 5 * 60_000;
const cache = new Map();

function categorizeArticle(title, summary) {
  const t = `${title} ${summary}`.toLowerCase();
  if (/\b(election|minister|assembly|parliament|party|mla|mp|bjp|dmk|congress|politics)\b/.test(t)) return "Politics";
  if (/\b(police|arrest|crime|accident|murder|theft|fraud|safety|fire)\b/.test(t)) return "Crime and Public Safety";
  if (/\b(school|college|university|exam|student|teacher|neet|education|cbse)\b/.test(t)) return "Education";
  if (/\b(ai |artificial intelligence|tech|software|startup|cyber|app|chip|robot)\b/.test(t)) return "Technology";
  if (/\b(market|stock|bank|economy|business|revenue|profit|investment|rupee)\b/.test(t)) return "Business";
  if (/\b(government|scheme|order|notification|collector|subsidy|cabinet|announcement)\b/.test(t)) return "Government Announcements";
  if (/\b(rain|cyclone|weather|flood|heatwave|monsoon|temperature|aqi|environment)\b/.test(t)) return "Weather and Environment";
  if (/\b(metro|bus|train|railway|highway|traffic|airport|flight|transport)\b/.test(t)) return "Transportation";
  if (/\b(hospital|health|doctor|virus|vaccine|medical|dengue|clinic)\b/.test(t)) return "Health";
  if (/\b(cricket|ipl|football|match|tournament|gold medal|sports|athlete)\b/.test(t)) return "Sports";
  if (/\b(film|movie|cinema|actor|music|release|box office|entertainment)\b/.test(t)) return "Entertainment";
  if (/\b(farmer|crop|agriculture|paddy|harvest|irrigation|mandi)\b/.test(t)) return "Agriculture";
  if (/\b(bridge|road|flyover|project|construction|port|infrastructure|development)\b/.test(t)) return "Infrastructure and Development";
  return "Local News";
}

function normKey(str) {
  return String(str || "").toLowerCase().replace(/[^a-z0-9]+/g, " ").trim().slice(0, 72);
}

function parseRssXml(xml, stateName, districtName, scope) {
  const items = [];
  const matches = String(xml || "").match(/<item[\s\S]*?<\/item>/gi) || [];
  for (const block of matches) {
    const tag = (name) => {
      const m = block.match(new RegExp(`<${name}[^>]*>([\\s\\S]*?)<\\/${name}>`, "i"));
      return m ? m[1].replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1").trim() : "";
    };
    const rawTitle = tag("title");
    const link = tag("link");
    const pubDate = tag("pubDate");
    const source = tag("source") || (rawTitle.includes(" - ") ? rawTitle.split(" - ").pop() : "News Desk");
    const title = rawTitle.replace(/\s+-\s+[^-]+$/, "").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#39;/g, "'");
    const descHtml = tag("description").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&amp;/g, "&");
    const imgMatch = block.match(/(?:media:content|enclosure)[^>]+url=["']([^"']+)["']/i)?.[1]
      || descHtml.match(/<img[^>]+src=["']([^"']+)["']/i)?.[1]
      || "";
    const summary = descHtml.replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim().slice(0, 260);
    if (!title || !link) continue;

    const hay = `${title} ${summary}`.toLowerCase();
    const distHit = districtName && hay.includes(districtName.toLowerCase());
    const stateHit = stateName && hay.includes(stateName.toLowerCase());
    const relevanceScore = (distHit ? 60 : 0) + (stateHit ? 25 : 0) + (scope === "district" ? 15 : 0);

    items.push({
      id: normKey(title) || link,
      title,
      summary: summary || `${source} report covering ${districtName || stateName}.`,
      source: source.replace(/<[^>]+>/g, "").trim(),
      url: link,
      imageUrl: /^https?:\/\//i.test(imgMatch) ? imgMatch : "",
      imageAttribution: /^https?:\/\//i.test(imgMatch) ? `Publisher image • ${source}` : "",
      publishedAt: pubDate ? new Date(pubDate).toLocaleString() : "Recent",
      publishedMs: pubDate ? Date.parse(pubDate) || Date.now() : Date.now(),
      state: stateName,
      district: districtName,
      scope: distHit ? "district" : "state",
      category: categorizeArticle(title, summary),
      relevanceScore,
    });
  }
  return items;
}

async function fetchRss(query) {
  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), 7000);
  try {
    const rssUrl = `https://news.google.com/rss/search?q=${encodeURIComponent(query)}&hl=en-IN&gl=IN&ceid=IN:en`;
    const res = await fetch(rssUrl, {
      signal: ctrl.signal,
      headers: { "User-Agent": "Day-2-Dech-NewsEngine/1.0" },
    });
    if (!res.ok) return [];
    return await res.text();
  } finally {
    clearTimeout(t);
  }
}

export default async function handler(req, res) {
  if (!checkRateLimit(req, "news_local", 40, 60_000)) {
    return sendJson(res, 429, { error: "Rate limit reached. Please retry in a moment." });
  }
  const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);
  const stateName = String(url.searchParams.get("state") || "Tamil Nadu").trim().slice(0, 60);
  const districtName = String(url.searchParams.get("district") || "").trim().slice(0, 60);
  const category = String(url.searchParams.get("category") || "All").trim();
  const topic = String(url.searchParams.get("q") || "").trim().slice(0, 80);

  const cacheKey = `${stateName}|${districtName}|${topic}`.toLowerCase();
  const cached = cache.get(cacheKey);
  if (cached && Date.now() - cached.ts < CACHE_TTL_MS && !url.searchParams.get("refresh")) {
    const list = category === "All" ? cached.articles : cached.articles.filter((a) => a.category === category);
    return sendJson(res, 200, { ...cached.meta, cached: true, articles: list });
  }

  try {
    const collected = [];
    // 1. Optional GNews API if key is configured
    if (process.env.GNEWS_API_KEY) {
      const q = [districtName, stateName, topic].filter(Boolean).join(" ");
      const gRes = await fetch(`https://gnews.io/api/v4/search?q=${encodeURIComponent(q)}&lang=en&country=in&max=10&apikey=${encodeURIComponent(process.env.GNEWS_API_KEY)}`);
      if (gRes.ok) {
        const gJson = await gRes.json();
        for (const a of gJson.articles || []) {
          collected.push({
            id: normKey(a.title) || a.url,
            title: a.title,
            summary: a.description || "",
            source: a.source?.name || "GNews",
            url: a.url,
            imageUrl: a.image || "",
            imageAttribution: a.image ? `Publisher image • ${a.source?.name || "GNews"}` : "",
            publishedAt: a.publishedAt ? new Date(a.publishedAt).toLocaleString() : "Recent",
            publishedMs: a.publishedAt ? Date.parse(a.publishedAt) || Date.now() : Date.now(),
            state: stateName,
            district: districtName,
            scope: districtName && `${a.title} ${a.description}`.toLowerCase().includes(districtName.toLowerCase()) ? "district" : "state",
            category: categorizeArticle(a.title, a.description),
            relevanceScore: 85,
          });
        }
      }
    }

    // 2. District-level Google News RSS
    const distQuery = topic ? `${districtName || stateName} ${topic}` : `${districtName} ${stateName}`.trim();
    const distXml = await fetchRss(distQuery);
    if (distXml) collected.push(...parseRssXml(distXml, stateName, districtName, "district"));

    // 3. Fallback to state-level when district returns fewer than 8 articles
    if (collected.length < 8 && districtName) {
      const stateXml = await fetchRss(topic ? `${stateName} ${topic}` : `${stateName} news`);
      if (stateXml) collected.push(...parseRssXml(stateXml, stateName, districtName, "state"));
    }

    // Deduplicate by normalized title & URL
    const seen = new Set();
    const unique = [];
    for (const a of collected) {
      const k1 = normKey(a.title);
      const k2 = a.url;
      if (seen.has(k1) || seen.has(k2)) continue;
      seen.add(k1);
      seen.add(k2);
      unique.push(a);
    }

    // Sort by relevance then recency
    unique.sort((a, b) => (b.relevanceScore - a.relevanceScore) || (b.publishedMs - a.publishedMs));
    const articles = unique.slice(0, 30);
    const meta = { state: stateName, district: districtName, total: articles.length, updatedAt: new Date().toISOString() };
    cache.set(cacheKey, { ts: Date.now(), articles, meta });

    const filtered = category === "All" ? articles : articles.filter((a) => a.category === category);
    return sendJson(res, 200, { ...meta, cached: false, articles: filtered });
  } catch (err) {
    return sendJson(res, 502, {
      error: "Live news providers are temporarily unreachable. Please retry or check your connection.",
      articles: [],
    });
  }
}
