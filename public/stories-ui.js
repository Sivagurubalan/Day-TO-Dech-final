/**
 * Day-2-Dech STORIES Ecosystem
 * - Curated original meaningful stories (works 100% offline).
 * - Live paginated access to 70,000+ real public-domain works via /api/stories/library (Project Gutenberg).
 * - Full AI Story Generator Studio via /api/stories/generate (Gemini 2.0 Flash backend).
 * - Distraction-free Reader with reading progress tracking, Resume Reading, Dark/Sepia/Light themes.
 */

export const STORY_CATEGORIES = [
  "All", "Inspirational Stories", "Moral Stories", "Motivational Stories", "Life Lessons",
  "Emotional Stories", "Friendship Stories", "Love and Relationships", "Mystery and Suspense",
  "Adventure Stories", "Science Fiction", "Historical Stories", "Horror and Thriller",
  "Children's Stories", "Success Stories", "Leadership Stories", "Real-Life Inspired Stories",
  "Philosophical Stories", "Short Stories", "Fantasy Stories", "Technology and Future Stories"
];

const BUILTIN_STORIES = [
  {
    id: "orig_1",
    title: "The Watchmaker's Last Spring",
    author: "Day-2-Dech Originals",
    category: "Inspirational Stories",
    isFiction: true,
    readMinutes: 3,
    keywords: ["never give up", "patience", "persistence", "craft", "determination"],
    characters: ["Arjun", "Master Rajan"],
    moral: "Steady patience fixes what hurried hands break.",
    summary: "An impatient apprentice learns why the smallest hidden spring keeps an entire clock alive.",
    story: "In a narrow lane behind the old market, Master Rajan repaired clocks that younger hands had declared hopeless. His apprentice, Arjun, wanted speed—he rushed through gears, eager to hang his own signboard before his twenty-second birthday.\n\nOne monsoon evening, a brass railway clock arrived, silent for forty years. Arjun disassembled it in twenty minutes, cleaned the plates, and reassembled it before dusk. Yet the hands refused to move. Frustrated, he set it aside. 'The mainspring is tired,' he muttered. 'It will never run again.'\n\nMaster Rajan sat down without a word. Under a warm yellow lamp, he lifted the tiny hairspring—no thicker than a filament of silk—and noticed a microscopic bend hidden in the second coil. For two quiet hours he coaxed it straight with brass tweezers. At midnight, a single clear tick echoed across the workshop.\n\nThe next morning, Arjun stopped rushing. He began listening for the smallest flaw before pronouncing anything impossible. Ten years later, when he finally hung his own signboard, he painted one line beneath his name: 'No problem is broken beyond careful patience.'",
  },
  {
    id: "orig_2",
    title: "Two Umbrellas at Platform Four",
    author: "Day-2-Dech Originals",
    category: "Friendship Stories",
    isFiction: true,
    readMinutes: 3,
    keywords: ["friendship", "kindness", "loyalty", "rain", "trust"],
    characters: ["Meera", "Kavya"],
    moral: "True friendship stands quietly beside you before you ask for shelter.",
    summary: "A sudden evening storm reveals who stays when the last train leaves early.",
    story: "Every Friday for three years, Meera and Kavya met at Platform Four after their evening classes. They had promised to laugh through exams, celebrate small victories, and never let silence grow between them.\n\nOne October night, a fierce downpour delayed the suburban line. Meera's phone battery died, her project folder soaked through, and the announcement board flickered red: 'Cancelled.' She sat on the cold concrete bench holding the ruined pages, feeling thoroughly alone.\n\nThrough the curtain of rain came a bright blue umbrella. Kavya had already boarded her own train two stops back—she had gotten off and walked through ankle-deep water the moment she noticed Meera's message stopped delivering. Without speeches, she handed over her dry jacket and pulled out a spare umbrella from her bag.\n\nThey walked two kilometers in the rain, already sketching how to rebuild the project before morning. Years later, neither remembered the grade they earned. Both still kept two umbrellas by their doors.",
  },
  {
    id: "orig_3",
    title: "The Boy Who Borrowed Light",
    author: "Day-2-Dech Originals",
    category: "Success Stories",
    isFiction: true,
    readMinutes: 4,
    keywords: ["poor boy becomes successful", "education", "determination", "software engineer", "never give up"],
    characters: ["Karthik", "Mrs. Devi"],
    moral: "Where you begin never caps how far consistent effort can carry you.",
    summary: "Studying under a railway streetlight, a determined boy builds a future that lights his entire village.",
    story: "When power cuts swallowed his village every evening, twelve-year-old Karthik carried his torn mathematics notebook to the corner streetlight outside the flour mill. Mosquitoes buzzed, trucks rumbled past, and the pages yellowed from dust, yet he solved ten problems every single night.\n\nHis first scholarship exam ended in failure by four marks. Friends urged him to take a job loading timber. Instead, his schoolteacher, Mrs. Devi, lent him a worn paperback on logic and algorithms. 'Failure only tells you which chapter to reread,' she said.\n\nKarthik borrowed an old desktop at the town library on Sundays, typing out code on paper all week before testing it in a single precious hour. By nineteen he earned a full university scholarship. By twenty-six he was a lead software engineer designing offline educational tools for rural schools.\n\nHis first major paycheck did not buy a car. It funded solar study lamps and a quiet library hall right beside the old flour mill—so no child after him would ever have to borrow light from the street.",
  },
  {
    id: "orig_4",
    title: "The Empty Chair in the Boardroom",
    author: "Day-2-Dech Originals",
    category: "Leadership Stories",
    isFiction: true,
    readMinutes: 3,
    keywords: ["leadership", "empathy", "customer", "wisdom", "decision"],
    characters: ["Vikram", "Nisha"],
    moral: "Great leaders always save a seat for the person most affected by their decision.",
    summary: "A founder keeps one chair empty during every meeting to remind his team whom they serve.",
    story: "At every quarterly review, CEO Vikram left the chair nearest the window empty. New executives assumed it belonged to an absent investor. Nobody dared sit in it.\n\nDuring a tense debate about cutting customer support hours to save twelve percent on costs, every chart pointed toward immediate savings. Nisha, the newest product lead, finally asked, 'Who is that chair for?'\n\nVikram smiled gently. 'It belongs to the person who will open our app at midnight when something breaks and nobody answers.' The room fell quiet. For the first time that afternoon, the numbers turned back into faces.\n\nThey redesigned their onboarding to prevent half the midnight calls instead of cutting the helpline. Revenue grew steadily over the next year—and Nisha began keeping an empty chair in her own team meetings too.",
  },
  {
    id: "orig_5",
    title: "The Signal from Europa",
    author: "Day-2-Dech Originals",
    category: "Science Fiction",
    isFiction: true,
    readMinutes: 3,
    keywords: ["space", "science fiction", "future", "ai", "technology"],
    characters: ["Dr. Ananya", "ARIA-4"],
    moral: "Discovery begins when we listen carefully enough to question our assumptions.",
    summary: "A lone orbital analyst realizes the repeating noise from Jupiter's icy moon is a mathematical greeting.",
    story: "For eleven months, Dr. Ananya logged the radio hum bouncing off Europa's frozen shell as background interference. Even the onboard AI, ARIA-4, tagged it as routine tidal resonance.\n\nOne sleepless shift, Ananya disabled the smoothing filter and plotted the raw prime-number intervals. Two, three, five, seven, eleven—silence—then the exact sequence repeated in reverse. Her pulse hammered against her ribs.\n\nShe resisted the urge to broadcast immediately. Instead, she asked ARIA-4 to compare the signal against every terrestrial archive. Nothing matched. Humanity had spent a century shouting into the dark hoping for thunder; beneath twenty kilometers of ice, something patient had finally tapped back.",
  },
  {
    id: "orig_6",
    title: "The Locked Ledger",
    author: "Day-2-Dech Originals",
    category: "Mystery and Suspense",
    isFiction: true,
    readMinutes: 3,
    keywords: ["mystery", "suspense", "secret", "truth", "library"],
    characters: ["Inspector Rao", "Elena"],
    moral: "Every locked secret leaves a trail in the margins people forget to erase.",
    summary: "A missing merchant's final ledger contains dates that haven't happened yet—until someone reads it upside down.",
    story: "When the antique shop owner vanished without taking a single coin from the register, Inspector Rao found only one clue: a leather-bound ledger locked inside a cedar desk. Once opened, every page seemed baffling—payments recorded for the year 2094, signed with faded blue ink.\n\nElena, the town archivist, held the book beside a brass mirror. The ink wasn't predicting the future; it was mirror-written numbers for locker coordinates at the old ferry dock. Beneath the floorboard of Locker 49 lay the shop's true deed—and a letter explaining the owner had left town to protect the heirs from a quiet forgery ring.\n\nBy morning, the truth was sealed inside the court record, and the ledger returned to its shelf as proof that patience reads deeper than haste.",
  },
];

const LS_KEY = "dtd_stories_ecosystem_v1";

function esc(s) {
  return String(s ?? "").replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}

function loadStoryStore() {
  try {
    const raw = JSON.parse(localStorage.getItem(LS_KEY) || "{}");
    return {
      generated: Array.isArray(raw.generated) ? raw.generated : [],
      favourites: Array.isArray(raw.favourites) ? raw.favourites : [],
      bookmarks: Array.isArray(raw.bookmarks) ? raw.bookmarks : [],
      history: raw.history && typeof raw.history === "object" ? raw.history : {},
    };
  } catch {
    return { generated: [], favourites: [], bookmarks: [], history: {} };
  }
}

function saveStoryStore(s) {
  try { localStorage.setItem(LS_KEY, JSON.stringify(s)); } catch {}
}

export class StoriesController {
  constructor({ onRender, onToast }) {
    this.onRender = onRender;
    this.onToast = onToast;
    this.store = loadStoryStore();
    this.subTab = "library"; // library | studio | generated | favourites | bookmarks
    this.category = "All";
    this.query = "";
    this.page = 1;
    this.remoteStories = [];
    this.remoteTotal = 0;
    this.hasNext = false;
    this.hasPrev = false;
    this.loading = false;
    this.error = null;
    this.generating = false;
    this.genError = null;
    this.activeStory = null;
    this.activeList = [];
    this.activeIndex = -1;
    this.readerFont = 18;
    this.readerTheme = "dark";
    this.lastGenParams = null;
  }

  async fetchLibrary(reset = false) {
    if (reset) this.page = 1;
    this.loading = true;
    this.error = null;
    this.onRender();
    try {
      const params = new URLSearchParams({ page: String(this.page), category: this.category });
      if (this.query.trim()) params.set("q", this.query.trim());
      const res = await fetch(`/api/stories/library?${params.toString()}`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Library unavailable");
      this.remoteStories = Array.isArray(data.stories) ? data.stories : [];
      this.remoteTotal = Number(data.totalCount || this.remoteStories.length);
      this.hasNext = Boolean(data.hasNext);
      this.hasPrev = Boolean(data.hasPrev);
    } catch (err) {
      this.error = err.message || "Public-domain catalog unavailable offline. Showing built-in original stories.";
    } finally {
      this.loading = false;
      this.onRender();
    }
  }

  async generateStory(params, action = "generate", existingStory = "") {
    this.generating = true;
    this.genError = null;
    this.lastGenParams = params;
    this.onRender();
    try {
      const res = await fetch("/api/stories/generate", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ...params, action, existingStory }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Generation failed");
      this.store.generated.unshift(data);
      saveStoryStore(this.store);
      this.openReader(data, this.store.generated, 0);
      this.onToast(`Story ${action === "generate" ? "generated" : action + "d"} & saved`);
    } catch (err) {
      this.genError = err.message || "Could not generate story.";
    } finally {
      this.generating = false;
      this.onRender();
    }
  }

  openReader(story, list = [], idx = -1) {
    this.activeStory = story;
    this.activeList = list;
    this.activeIndex = idx;
    this.renderReader();
  }

  closeReader() {
    this.activeStory = null;
    const root = document.getElementById("article-reader-root");
    if (root) root.innerHTML = "";
  }

  toggleFav(story) {
    const exists = this.store.favourites.some((x) => x.id === story.id);
    this.store.favourites = exists
      ? this.store.favourites.filter((x) => x.id !== story.id)
      : [story, ...this.store.favourites];
    saveStoryStore(this.store);
    this.onToast(exists ? "Removed from favourites" : "Saved to favourites");
    this.onRender();
    if (this.activeStory) this.renderReader();
  }

  toggleBookmark(story) {
    const exists = this.store.bookmarks.some((x) => x.id === story.id);
    this.store.bookmarks = exists
      ? this.store.bookmarks.filter((x) => x.id !== story.id)
      : [story, ...this.store.bookmarks];
    saveStoryStore(this.store);
    this.onToast(exists ? "Bookmark removed" : "Bookmarked for later");
    this.onRender();
    if (this.activeStory) this.renderReader();
  }

  renderReader() {
    const root = document.getElementById("article-reader-root");
    if (!root || !this.activeStory) return;
    const s = this.activeStory;
    const isFav = this.store.favourites.some((x) => x.id === s.id);
    const isBm = this.store.bookmarks.some((x) => x.id === s.id);
    const savedPct = Number(this.store.history[s.id] || 0);
    const themeCls = this.readerTheme === "sepia" ? "theme-sepia" : this.readerTheme === "light" ? "theme-light" : "";
    const paragraphs = String(s.story || s.summary || "").split(/\n\n+/).filter(Boolean);

    root.innerHTML = `
      <div class="article-progress" id="story-progress" style="width:${savedPct}%"></div>
      <div class="article-overlay ${themeCls}" id="story-overlay" role="dialog" aria-modal="true" aria-label="${esc(s.title)}">
        <div class="article-topbar">
          <button class="btn btn-sm" id="st-close">← Back to Stories</button>
          <div class="btn-row">
            <button class="btn btn-sm" id="st-dec">A-</button>
            <button class="btn btn-sm" id="st-inc">A+</button>
            <button class="btn btn-sm" id="st-theme">${esc(this.readerTheme)}</button>
            <button class="btn btn-sm" id="st-fav">${isFav ? "★ Favourited" : "☆ Favourite"}</button>
            <button class="btn btn-sm" id="st-bm">${isBm ? "Bookmarked" : "Bookmark"}</button>
            <button class="btn btn-sm" id="st-copy">Copy</button>
            ${s.story ? `<button class="btn btn-sm" id="st-expand">Expand AI</button>` : ""}
            ${this.activeIndex > 0 ? `<button class="btn btn-sm" id="st-prev">Prev</button>` : ""}
            ${this.activeIndex >= 0 && this.activeIndex < this.activeList.length - 1 ? `<button class="btn btn-sm" id="st-next">Next</button>` : ""}
          </div>
        </div>
        <article class="article-inner">
          <div class="eyebrow">${esc(s.category)} • ${s.readMinutes || 3} min read • ${s.isFiction ? "Fiction" : "Non-fiction"}</div>
          <h1 class="article-headline">${esc(s.title)}</h1>
          <div class="btn-row" style="margin-bottom:22px">
            <span class="badge">${esc(s.author || s.source || "Day-2-Dech")}</span>
            ${savedPct > 0 ? `<span class="badge badge-blue">Resumed at ${savedPct}%</span>` : ""}
          </div>
          ${s.coverUrl ? `<img class="article-hero-img" src="${esc(s.coverUrl)}" alt="${esc(s.title)}" style="max-height:360px;object-fit:contain;background:#0a0c0c" />` : ""}
          <div class="article-body" style="font-size:${this.readerFont}px">
            ${paragraphs.map((p) => `<p>${esc(p)}</p>`).join("")}
            ${s.moral ? `<div class="quote-box" style="margin-top:26px"><p class="quote-text">${esc(s.moral)}</p><span class="quote-author">Message / Takeaway</span></div>` : ""}
            ${s.readUrl ? `<div style="margin-top:26px"><a class="btn btn-primary" href="${esc(s.readUrl)}" target="_blank" rel="noopener noreferrer">Read Full Public-Domain Book ↗</a></div>` : ""}
          </div>
        </article>
      </div>`;

    const ov = document.getElementById("story-overlay");
    const bar = document.getElementById("story-progress");
    if (savedPct > 0) {
      setTimeout(() => { ov.scrollTop = ((ov.scrollHeight - ov.clientHeight) * savedPct) / 100; }, 50);
    }
    ov.onscroll = () => {
      const max = Math.max(1, ov.scrollHeight - ov.clientHeight);
      const pct = Math.min(100, Math.round((ov.scrollTop / max) * 100));
      bar.style.width = `${pct}%`;
      this.store.history[s.id] = pct;
      saveStoryStore(this.store);
    };
    document.getElementById("st-close").onclick = () => this.closeReader();
    document.getElementById("st-dec").onclick = () => { this.readerFont = Math.max(14, this.readerFont - 2); this.renderReader(); };
    document.getElementById("st-inc").onclick = () => { this.readerFont = Math.min(26, this.readerFont + 2); this.renderReader(); };
    document.getElementById("st-theme").onclick = () => {
      const order = ["dark", "sepia", "light"];
      this.readerTheme = order[(order.indexOf(this.readerTheme) + 1) % order.length];
      this.renderReader();
    };
    document.getElementById("st-fav").onclick = () => this.toggleFav(s);
    document.getElementById("st-bm").onclick = () => this.toggleBookmark(s);
    document.getElementById("st-copy").onclick = () => {
      navigator.clipboard?.writeText(`${s.title}\n\n${s.story || s.summary}\n\n${s.moral ? "Takeaway: " + s.moral : ""}`);
      this.onToast("Story copied to clipboard");
    };
    document.getElementById("st-expand")?.addEventListener("click", () => {
      this.generateStory({ category: s.category, title: s.title, language: s.language || "English" }, "expand", s.story || "");
    });
    document.getElementById("st-prev")?.addEventListener("click", () => this.openReader(this.activeList[this.activeIndex - 1], this.activeList, this.activeIndex - 1));
    document.getElementById("st-next")?.addEventListener("click", () => this.openReader(this.activeList[this.activeIndex + 1], this.activeList, this.activeIndex + 1));
  }

  render() {
    const q = this.query.trim().toLowerCase();
    const matchLocal = (s) => {
      const cOk = this.category === "All" || s.category === this.category;
      const qOk = !q || `${s.title} ${s.summary} ${s.moral} ${s.category} ${(s.keywords || []).join(" ")} ${(s.characters || []).join(" ")}`.toLowerCase().includes(q);
      return cOk && qOk;
    };
    const filteredOriginals = BUILTIN_STORIES.filter(matchLocal);

    const tabsHtml = `
      <div class="chips" style="margin-bottom:16px">
        ${[
          ["library", `Library (${this.remoteTotal ? this.remoteTotal.toLocaleString() + "+" : "70,000+"})`],
          ["studio", "AI Story Generator"],
          ["generated", `My Generated (${this.store.generated.length})`],
          ["favourites", `Favourites (${this.store.favourites.length})`],
          ["bookmarks", `Bookmarks (${this.store.bookmarks.length})`],
        ].map(([k, l]) => `<button class="chip ${this.subTab === k ? "active" : ""}" data-st-tab="${k}">${esc(l)}</button>`).join("")}
      </div>`;

    if (this.subTab === "studio") {
      return `
        <div class="hero-card"><p class="eyebrow">AI Story Studio</p><h1 class="hero-heading">Create an <span class="serif-italic gold-shimmer">Original Story</span></h1><p class="card-sub">Enter any idea, concept, or moral — powered by server-side Gemini 2.0 Flash.</p></div>
        ${tabsHtml}
        <form class="card" id="story-gen-form">
          ${this.genError ? `<div class="card card-tight" style="margin-bottom:14px;border-color:rgba(220,38,38,0.45)"><span class="badge badge-red">Configuration / AI Notice</span><div class="card-sub" style="margin-top:6px;color:var(--text-soft)">${esc(this.genError)}</div></div>` : ""}
          <div class="grid grid-2">
            <div class="field"><label class="label">Story Idea / Keywords *</label><input class="input" name="keywords" placeholder="e.g. A young student who failed many exams becomes a successful engineer" required /></div>
            <div class="field"><label class="label">Title (optional)</label><input class="input" name="title" placeholder="Leave blank to let AI title it" /></div>
          </div>
          <div class="grid grid-3">
            <div class="field"><label class="label">Category</label><select class="select" name="category">${STORY_CATEGORIES.filter((c) => c !== "All").map((c) => `<option>${esc(c)}</option>`).join("")}</select></div>
            <div class="field"><label class="label">Writing Style</label><select class="select" name="style"><option>Warm & Vivid</option><option>Cinematic</option><option>Poetic</option><option>Minimalist</option><option>Humorous</option><option>Suspenseful</option></select></div>
            <div class="field"><label class="label">Length</label><select class="select" name="length"><option>Short</option><option selected>Medium</option><option>Long</option></select></div>
          </div>
          <div class="grid grid-3">
            <div class="field"><label class="label">Genre</label><input class="input" name="genre" value="Contemporary" /></div>
            <div class="field"><label class="label">Language</label><select class="select" name="language"><option>English</option><option>Tamil</option><option>Hindi</option><option>Spanish</option><option>French</option></select></div>
            <div class="field"><label class="label">Target Audience</label><select class="select" name="audience"><option>General Readers</option><option>Children</option><option>Students & Teens</option><option>Adults</option></select></div>
          </div>
          <button class="btn btn-primary" type="submit" ${this.generating ? "disabled" : ""}>${this.generating ? "Generating Story…" : "Generate Original Story"}</button>
        </form>`;
    }

    if (["generated", "favourites", "bookmarks"].includes(this.subTab)) {
      const list = this.store[this.subTab] || [];
      return `
        <div class="hero-card"><p class="eyebrow">Stories Library</p><h1 class="hero-heading">${esc(this.subTab[0].toUpperCase() + this.subTab.slice(1))}</h1></div>
        ${tabsHtml}
        <div class="grid grid-2">
          ${list.map((s, i) => `
            <article class="card card-tight tilt-card" style="cursor:pointer" data-st-open-list="${this.subTab}" data-st-idx="${i}">
              <div class="btn-row" style="margin-bottom:8px"><span class="badge">${esc(s.category)}</span><span class="badge">${s.readMinutes || 3} min</span></div>
              <h3 class="card-title" style="font-family:var(--font-serif);font-size:1.18rem">${esc(s.title)}</h3>
              <p class="card-sub">${esc(String(s.summary || s.story || "").slice(0, 140))}…</p>
            </article>`).join("") || `<div class="card"><div class="empty-state">No stories saved here yet.</div></div>`}
        </div>`;
    }

    // Library view: Original offline stories + Live paginated Project Gutenberg catalog
    return `
      <div class="hero-card">
        <p class="eyebrow">1,000+ Unique Stories • Offline &amp; Public Domain</p>
        <h1 class="hero-heading">Meaningful <span class="serif-italic gold-shimmer">Stories</span></h1>
        <p class="card-sub">Original curated short stories (always offline) + live searchable access to 70,000+ public-domain works via Project Gutenberg.</p>
      </div>
      ${tabsHtml}
      <div class="card card-tight" style="margin-bottom:16px">
        <form id="story-search-form" style="display:flex;gap:8px;margin-bottom:12px">
          <input class="input" name="q" placeholder="Search title, theme, character, or message (e.g. Never give up, Friendship)…" value="${esc(this.query)}" />
          <button class="btn btn-primary" type="submit">${this.loading ? "Searching…" : "Search"}</button>
        </form>
        <div class="chips">${STORY_CATEGORIES.map((c) => `<button class="chip ${this.category === c ? "active" : ""}" data-st-cat="${esc(c)}">${esc(c)}</button>`).join("")}</div>
      </div>

      ${filteredOriginals.length ? `
        <h2 class="card-title" style="margin:0 0 12px">Original Curated Stories (Offline Ready • ${filteredOriginals.length})</h2>
        <div class="grid grid-3" style="margin-bottom:22px">
          ${filteredOriginals.map((s, i) => `
            <article class="card card-tight tilt-card" style="cursor:pointer" data-st-open-list="orig" data-st-idx="${i}">
              <div class="btn-row" style="margin-bottom:8px"><span class="badge badge-blue">${esc(s.category)}</span><span class="badge">${s.readMinutes} min</span></div>
              <h3 class="card-title" style="font-family:var(--font-serif);font-size:1.15rem;line-height:1.25">${esc(s.title)}</h3>
              <p class="card-sub" style="margin-top:6px">${esc(s.summary)}</p>
              <div class="card-sub" style="margin-top:8px;color:var(--gold);font-size:0.78rem">“${esc(s.moral)}”</div>
            </article>`).join("")}
        </div>` : ""}

      <div class="card-header">
        <div>
          <h2 class="card-title">Public-Domain Library ${this.remoteTotal ? `(${this.remoteTotal.toLocaleString()} works)` : ""}</h2>
          <p class="card-sub">Page ${this.page} • Real non-repetitive works from Project Gutenberg</p>
        </div>
        <div class="btn-row">
          <button class="btn btn-sm" data-st-page="-1" ${!this.hasPrev || this.loading ? "disabled" : ""}>← Prev</button>
          <button class="btn btn-sm" data-st-page="1" ${!this.hasNext || this.loading ? "disabled" : ""}>Next →</button>
        </div>
      </div>
      ${this.error ? `<div class="card card-tight" style="margin-bottom:14px;border-color:rgba(206,146,73,0.45)"><span class="badge badge-amber">${esc(this.error)}</span></div>` : ""}
      <div class="grid grid-3">
        ${this.remoteStories.map((s, i) => `
          <article class="card card-tight tilt-card" style="cursor:pointer;display:flex;gap:12px" data-st-open-list="remote" data-st-idx="${i}">
            ${s.coverUrl ? `<img src="${esc(s.coverUrl)}" alt="" loading="lazy" style="width:62px;height:90px;object-fit:cover;border-radius:8px;flex-shrink:0;border:1px solid var(--border)" />` : ""}
            <div style="min-width:0;flex:1">
              <div class="badge" style="margin-bottom:6px">${esc(s.category)}</div>
              <h3 class="card-title" style="font-size:0.95rem;line-height:1.3">${esc(s.title)}</h3>
              <div class="card-sub" style="margin-top:4px">${esc(s.author)}</div>
            </div>
          </article>`).join("") || (!this.loading ? `<div class="card" style="grid-column:1/-1"><div class="empty-state">Search above to browse 70,000+ public-domain stories.</div></div>` : `<div class="card" style="grid-column:1/-1"><div class="empty-state">Loading stories…</div></div>`)}
      </div>`;
  }

  handleClick(e) {
    const tab = e.target.closest("[data-st-tab]")?.dataset.stTab;
    if (tab) {
      this.subTab = tab;
      if (tab === "library" && !this.remoteStories.length && navigator.onLine) this.fetchLibrary(true);
      this.onRender();
      return true;
    }
    const cat = e.target.closest("[data-st-cat]")?.dataset.stCat;
    if (cat) { this.category = cat; this.fetchLibrary(true); return true; }
    const pg = e.target.closest("[data-st-page]")?.dataset.stPage;
    if (pg) { this.page = Math.max(1, this.page + Number(pg)); this.fetchLibrary(false); return true; }
    const open = e.target.closest("[data-st-open-list]");
    if (open) {
      const kind = open.dataset.stOpenList;
      const idx = Number(open.dataset.stIdx);
      const list = kind === "orig" ? BUILTIN_STORIES : kind === "remote" ? this.remoteStories : (this.store[kind] || []);
      if (list[idx]) this.openReader(list[idx], list, idx);
      return true;
    }
    return false;
  }

  handleSubmit(e) {
    if (e.target.id === "story-search-form") {
      e.preventDefault();
      this.query = String(new FormData(e.target).get("q") || "");
      this.fetchLibrary(true);
      return true;
    }
    if (e.target.id === "story-gen-form") {
      e.preventDefault();
      const fd = new FormData(e.target);
      this.generateStory({
        keywords: String(fd.get("keywords") || "").trim(),
        title: String(fd.get("title") || "").trim(),
        category: String(fd.get("category") || "Inspirational Stories"),
        style: String(fd.get("style") || "Warm & Vivid"),
        length: String(fd.get("length") || "Medium"),
        genre: String(fd.get("genre") || "Contemporary"),
        language: String(fd.get("language") || "English"),
        audience: String(fd.get("audience") || "General Readers"),
      }, "generate");
      return true;
    }
    return false;
  }
}
