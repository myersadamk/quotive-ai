-- QUOTE: Core quote entity with deduplication
CREATE TABLE quote (
  id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  text         TEXT NOT NULL,
  text_norm    TEXT GENERATED ALWAYS AS (lower(btrim(text))) STORED,
  text_sha256  TEXT NOT NULL,
  author_name  TEXT,
  source_title TEXT,
  source_year  INT,
  lang         TEXT DEFAULT 'en',
  is_active    BOOLEAN NOT NULL DEFAULT TRUE,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT quote_text_sha256_unique UNIQUE (text_sha256)
);

-- Trigger to maintain updated_at timestamp
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;$$ LANGUAGE plpgsql;

CREATE TRIGGER quote_updated_at
BEFORE UPDATE ON quote
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- AUTHOR: Optional normalized author catalog
CREATE TABLE author (
  id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name TEXT NOT NULL UNIQUE
);

-- QUOTE_AUTHOR: Many-to-many relationship between quotes and authors
CREATE TABLE quote_author (
  quote_id  UUID NOT NULL REFERENCES quote(id) ON DELETE CASCADE,
  author_id UUID NOT NULL REFERENCES author(id) ON DELETE CASCADE,
  PRIMARY KEY(quote_id, author_id)
);

-- LABEL: Normalized label catalog for categorization
CREATE TABLE label (
  id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  key          TEXT NOT NULL,         -- e.g. mood.calm, topic.resilience
  display_name TEXT NOT NULL,
  category     TEXT NOT NULL,         -- mood|topic|tone|style|audience|season
  UNIQUE (key, category)
);

-- QUOTE_LABEL: Quote-to-label assignments with LLM provenance
CREATE TABLE quote_label (
  quote_id      UUID NOT NULL REFERENCES quote(id) ON DELETE CASCADE,
  label_id      UUID NOT NULL REFERENCES label(id) ON DELETE CASCADE,
  model_name    TEXT NOT NULL,        -- e.g., ollama-llama3.1:8b
  model_version TEXT NOT NULL,        -- e.g., 2025-10-01
  confidence    REAL CHECK (confidence BETWEEN 0 AND 1),
  rationale     TEXT,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (quote_id, label_id, model_name, model_version)
);

CREATE INDEX quote_label_label_id_idx ON quote_label(label_id);
CREATE INDEX label_category_idx       ON label(category);

