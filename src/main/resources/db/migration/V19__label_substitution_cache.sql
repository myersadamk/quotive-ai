-- Cache for label substitutions to avoid redundant embedding lookups
-- When the LLM suggests a non-canonical term (e.g., "ecstatic"), we find the
-- nearest canonical label (e.g., "happy") and cache the mapping.

CREATE TABLE label_substitution (
    pillar      TEXT NOT NULL,
    original    TEXT NOT NULL,
    canonical   TEXT NOT NULL,
    similarity  DOUBLE PRECISION NOT NULL,
    hit_count   INTEGER NOT NULL DEFAULT 1,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_hit_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    PRIMARY KEY (pillar, original)
);

-- Fast cache hit lookups
CREATE INDEX idx_label_substitution_lookup
    ON label_substitution(pillar, original);

-- Analytics: most common substitutions per pillar
CREATE INDEX idx_label_substitution_hits
    ON label_substitution(pillar, hit_count DESC);

COMMENT ON TABLE label_substitution IS
    'Cache of LLM output → canonical label mappings to avoid redundant embedding lookups';
COMMENT ON COLUMN label_substitution.hit_count IS
    'Number of times this substitution was used - reveals common LLM normalization needs';
COMMENT ON COLUMN label_substitution.last_hit_at IS
    'Last time this cache entry was used - enables TTL-based eviction';
