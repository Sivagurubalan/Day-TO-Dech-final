-- Day-2-Dech: Local News Generator & Stories Ecosystem Schema (Supabase / Postgres)
-- Includes Row Level Security (RLS) so each user can only access their own personal data.

CREATE TABLE IF NOT EXISTS user_locations (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL,
  state text NOT NULL,
  district text NOT NULL,
  preferred_language text DEFAULT 'en',
  updated_at timestamptz DEFAULT now(),
  UNIQUE (user_id)
);

CREATE TABLE IF NOT EXISTS news_categories (
  id serial PRIMARY KEY,
  name text UNIQUE NOT NULL
);

CREATE TABLE IF NOT EXISTS news_sources (
  id serial PRIMARY KEY,
  name text UNIQUE NOT NULL,
  domain text,
  reliability_tier text DEFAULT 'verified'
);

CREATE TABLE IF NOT EXISTS news_articles (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  title text NOT NULL,
  summary text,
  url text UNIQUE NOT NULL,
  image_url text,
  image_attribution text,
  source_name text,
  category text,
  state text,
  district text,
  scope text CHECK (scope IN ('district', 'state', 'national')),
  relevance_score int DEFAULT 0,
  published_at timestamptz,
  created_at timestamptz DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_news_loc_date ON news_articles (state, district, published_at DESC);

CREATE TABLE IF NOT EXISTS story_categories (
  id serial PRIMARY KEY,
  name text UNIQUE NOT NULL
);

CREATE TABLE IF NOT EXISTS stories (
  id text PRIMARY KEY,
  title text NOT NULL,
  author text,
  category text NOT NULL,
  body text NOT NULL,
  moral text,
  characters text[] DEFAULT '{}',
  keywords text[] DEFAULT '{}',
  cover_url text,
  is_fiction boolean DEFAULT true,
  read_minutes int DEFAULT 3,
  source text DEFAULT 'original',
  popularity int DEFAULT 0,
  created_at timestamptz DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_stories_cat ON stories (category);
CREATE INDEX IF NOT EXISTS idx_stories_fts ON stories USING gin (to_tsvector('english', title || ' ' || body || ' ' || coalesce(moral, '')));

CREATE TABLE IF NOT EXISTS generated_stories (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL,
  title text NOT NULL,
  body text NOT NULL,
  moral text,
  category text,
  genre text,
  writing_style text,
  length text,
  language text DEFAULT 'English',
  target_audience text,
  keywords text[] DEFAULT '{}',
  created_at timestamptz DEFAULT now()
);

CREATE TABLE IF NOT EXISTS user_bookmarks (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL,
  item_type text CHECK (item_type IN ('news', 'story')),
  item_id text NOT NULL,
  payload jsonb,
  created_at timestamptz DEFAULT now(),
  UNIQUE (user_id, item_type, item_id)
);

CREATE TABLE IF NOT EXISTS user_favourites (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL,
  story_id text NOT NULL,
  payload jsonb,
  created_at timestamptz DEFAULT now(),
  UNIQUE (user_id, story_id)
);

CREATE TABLE IF NOT EXISTS reading_history (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL,
  story_id text NOT NULL,
  progress_pct int DEFAULT 0 CHECK (progress_pct BETWEEN 0 AND 100),
  last_read_at timestamptz DEFAULT now(),
  UNIQUE (user_id, story_id)
);

CREATE TABLE IF NOT EXISTS user_preferences (
  user_id uuid PRIMARY KEY,
  theme_mode text DEFAULT 'dark',
  reader_font_size int DEFAULT 18,
  reader_theme text DEFAULT 'dark',
  notifications jsonb DEFAULT '{"suspicious":true,"highRisk":true,"sync":true,"general":true}',
  updated_at timestamptz DEFAULT now()
);

-- Enable Row Level Security on all user-scoped tables
ALTER TABLE user_locations ENABLE ROW LEVEL SECURITY;
ALTER TABLE generated_stories ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_bookmarks ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_favourites ENABLE ROW LEVEL SECURITY;
ALTER TABLE reading_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_preferences ENABLE ROW LEVEL SECURITY;

CREATE POLICY "own_locations" ON user_locations FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "own_gen_stories" ON generated_stories FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "own_bookmarks" ON user_bookmarks FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "own_favourites" ON user_favourites FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "own_history" ON reading_history FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "own_prefs" ON user_preferences FOR ALL USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- Public read access for shared catalogs
ALTER TABLE news_articles ENABLE ROW LEVEL SECURITY;
ALTER TABLE stories ENABLE ROW LEVEL SECURITY;
CREATE POLICY "read_news" ON news_articles FOR SELECT USING (true);
CREATE POLICY "read_stories" ON stories FOR SELECT USING (true);
