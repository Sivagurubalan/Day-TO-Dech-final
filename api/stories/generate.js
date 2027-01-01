/**
 * AI Story Generator Endpoint (/api/stories/generate)
 * - Supports: generate, regenerate, expand, rewrite, translate.
 * - Uses server-side Gemini 2.0 Flash (GEMINI_API_KEY) — never exposes keys to frontend.
 * - Returns clear 503 setup message if GEMINI_API_KEY is not configured.
 */
import { checkRateLimit, readJsonBody, sendJson } from "../_lib/security.js";

const LENGTH_WORDS = { Short: 280, Medium: 600, Long: 1100 };

export default async function handler(req, res) {
  if (req.method !== "POST") return sendJson(res, 405, { error: "Method not allowed" });
  if (!checkRateLimit(req, "stories_generate", 20, 60_000)) {
    return sendJson(res, 429, { error: "Rate limit exceeded. Please wait a minute." });
  }
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    return sendJson(res, 503, {
      error: "AI Story Generator requires GEMINI_API_KEY configured on the backend (Vercel Environment Variables or local .env).",
      requiredEnvVars: ["GEMINI_API_KEY"],
    });
  }

  try {
    const body = await readJsonBody(req);
    const {
      action = "generate",
      title = "",
      keywords = "",
      category = "Inspirational Stories",
      genre = "Contemporary",
      style = "Warm & Vivid",
      length = "Medium",
      language = "English",
      audience = "General Readers",
      existingStory = "",
    } = body || {};

    if (action === "generate" && !String(keywords || title).trim()) {
      return sendJson(res, 400, { error: "Enter keywords or a story concept to generate a story." });
    }

    const targetWords = LENGTH_WORDS[length] || 600;
    const taskInstructions =
      action === "expand"
        ? "Expand the following story with deeper character moments, vivid scenes, and emotional resonance."
        : action === "rewrite"
        ? `Rewrite the following story in a fresh "${style}" writing style while preserving its core message.`
        : action === "translate"
        ? `Translate the following story naturally into ${language}, keeping its emotional tone and moral intact.`
        : `Write a completely original, meaningful ${category} story (~${targetWords} words) inspired by: "${String(keywords || title).slice(0, 400)}".`;

    const prompt = [
      "You are an acclaimed fiction author and storyteller.",
      taskInstructions,
      `Parameters: Category=${category}, Genre=${genre}, Style=${style}, Language=${language}, Audience=${audience}.`,
      title ? `Preferred title: ${String(title).slice(0, 120)}` : "",
      existingStory ? `Existing story:\n${String(existingStory).slice(0, 6000)}` : "",
      'Return strict JSON only: {"title":"...","characters":["..."],"story":"full story with paragraph breaks \\n\\n","moral":"meaningful takeaway","readMinutes":4,"keywords":["..."]}',
    ].filter(Boolean).join("\n\n");

    const aiRes = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${encodeURIComponent(apiKey)}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
          generationConfig: { responseMimeType: "application/json", temperature: 0.85 },
        }),
      }
    );

    if (!aiRes.ok) {
      return sendJson(res, aiRes.status, { error: "Gemini AI failed to generate the story. Please try again." });
    }

    const json = await aiRes.json();
    const rawText = json?.candidates?.[0]?.content?.parts?.[0]?.text || "{}";
    const parsed = JSON.parse(rawText);

    return sendJson(res, 200, {
      id: `ai_${Date.now()}`,
      title: parsed.title || title || "Untitled Story",
      story: parsed.story || "",
      moral: parsed.moral || "",
      characters: Array.isArray(parsed.characters) ? parsed.characters : [],
      keywords: Array.isArray(parsed.keywords) ? parsed.keywords : String(keywords).split(",").map((k) => k.trim()).filter(Boolean),
      category,
      genre,
      style,
      length,
      language,
      audience,
      readMinutes: Math.max(1, Number(parsed.readMinutes) || Math.round(targetWords / 200)),
      source: "AI Generated (Gemini 2.0 Flash)",
      isFiction: true,
      createdAt: Date.now(),
    });
  } catch {
    return sendJson(res, 500, { error: "Failed to generate story. Please try again." });
  }
}
