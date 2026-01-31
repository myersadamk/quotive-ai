-- =============================================================================
-- Label Embedding Table for Semantic Deduplication
-- =============================================================================
--
-- PURPOSE: Store embeddings for label values to enable semantic similarity
-- matching during taxonomy growth. Prevents near-duplicates like "optimistic"
-- and "hopeful" from proliferating.
--
-- EMBEDDING MODEL: nomic-embed-text (768 dimensions via Ollama)
--
-- USAGE:
--   1. Backfill: Embed all existing labels during migration
--   2. Runtime: Embed new LLM suggestions, find nearest existing label
--   3. Dedupe: Find clusters above similarity threshold, merge to canonical
--
-- =============================================================================

CREATE TABLE label_embedding (
    label_id    UUID PRIMARY KEY REFERENCES label(id) ON DELETE CASCADE,
    embedding   vector(768) NOT NULL,
    model_name  TEXT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- IVFFlat index for approximate nearest neighbor search
-- Using IVFFlat over HNSW because:
--   - Label vocabulary is small (~1-2k values) - exact search would also work
--   - Faster index build time for frequent backfills
--   - Lower memory overhead
--
-- Parameters:
--   lists=100: Number of clusters (sqrt(n) rule of thumb)
--   Tunable via SET ivfflat.probes = N for recall vs speed tradeoff
CREATE INDEX label_embedding_ivfflat_cosine
    ON label_embedding USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

COMMENT ON TABLE label_embedding IS 'Embeddings for semantic label deduplication';
COMMENT ON COLUMN label_embedding.label_id IS 'FK to label table, cascades on delete';
COMMENT ON COLUMN label_embedding.embedding IS '768-dim vector from nomic-embed-text';
COMMENT ON COLUMN label_embedding.model_name IS 'Embedding model identifier for compatibility';
