-- =============================================================================
-- Embedding Dimension Migration: 384 → 1024
-- =============================================================================
--
-- WHY: Switching from all-minilm (384-dim) to mxbai-embed-large (1024-dim)
-- for higher-quality semantic similarity in quote recommendations.
--
-- PGVECTOR BASICS:
-- - vector(N) is a fixed-dimension column type - all vectors must match N
-- - Changing dimension requires ALTER COLUMN, which invalidates existing data
-- - Safe here because embeddings-enabled was false; table should be empty
--
-- INDEX RECREATION:
-- - HNSW (Hierarchical Navigable Small World) is an approximate nearest-neighbor index
-- - Must drop/recreate when vector dimension changes
-- - Parameters: m=16 (connections per node), ef_construction=128 (build quality)
-- - These values balance query speed vs accuracy; good defaults for <100K vectors
-- =============================================================================

DROP INDEX IF EXISTS quote_embedding_hnsw_cosine;

ALTER TABLE quote_embedding
  ALTER COLUMN embedding TYPE vector(1024);

CREATE INDEX quote_embedding_hnsw_cosine
  ON quote_embedding USING hnsw (embedding vector_cosine_ops)
  WITH (m = 16, ef_construction = 128);
