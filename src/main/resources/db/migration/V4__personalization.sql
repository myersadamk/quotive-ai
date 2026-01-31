-- USER_PROFILE: Basic user identity and preferences
CREATE TABLE user_profile (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  external_ref  TEXT UNIQUE,
  lang_pref     TEXT,
  created_at    TIMESTAMPTZ DEFAULT now()
);

-- USER_FEEDBACK: Capture user interactions with quotes
CREATE TABLE user_feedback (
  user_id    UUID NOT NULL REFERENCES user_profile(id) ON DELETE CASCADE,
  quote_id   UUID NOT NULL REFERENCES quote(id) ON DELETE CASCADE,
  event      TEXT   NOT NULL,     -- like|dislike|save|skip
  strength   REAL   NOT NULL DEFAULT 1,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, quote_id, event)
);

-- USER_EMBEDDING: Personalized taste vectors
CREATE TABLE user_embedding (
  user_id       UUID NOT NULL REFERENCES user_profile(id) ON DELETE CASCADE,
  kind          TEXT   NOT NULL, -- taste|mood:focus|context:work
  model_name    TEXT   NOT NULL,
  model_version TEXT   NOT NULL,
  dim           INT    NOT NULL,
  embedding     vector(384) NOT NULL,
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, kind, model_name, model_version)
);

-- HNSW index for user embeddings
CREATE INDEX user_embedding_hnsw_cosine
  ON user_embedding USING hnsw (embedding vector_cosine_ops);

-- USER_LABEL_WEIGHT: Explicit label preferences
CREATE TABLE user_label_weight (
  user_id   UUID NOT NULL REFERENCES user_profile(id) ON DELETE CASCADE,
  label_id  UUID NOT NULL REFERENCES label(id) ON DELETE CASCADE,
  weight    REAL   NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (user_id, label_id)
);

