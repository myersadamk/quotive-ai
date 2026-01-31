-- =============================================================================
-- Migrate Label Embeddings to mxbai-embed-large (1024 dimensions)
-- =============================================================================
--
-- PURPOSE: Unify embedding models - use mxbai-embed-large for both quote and
-- label embeddings. This simplifies operations (single model to manage) and
-- provides higher-quality similarity matching with 1024 dimensions.
--
-- PREVIOUS: nomic-embed-text (768 dimensions)
-- NEW: mxbai-embed-large (1024 dimensions)
--
-- NOTE: Existing label embeddings are truncated since dimension change makes
-- them incompatible. Labels will be re-embedded on next backfill run.
--
-- =============================================================================

-- Drop the IVFFlat index (required before altering column type)
DROP INDEX IF EXISTS label_embedding_ivfflat_cosine;

-- Truncate existing embeddings (incompatible dimensions)
TRUNCATE TABLE label_embedding;

-- Alter column to 1024 dimensions
ALTER TABLE label_embedding
    ALTER COLUMN embedding TYPE vector(1024);

-- Recreate IVFFlat index for 1024-dim vectors
CREATE INDEX label_embedding_ivfflat_cosine
    ON label_embedding USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

-- Update comment to reflect new model
COMMENT ON COLUMN label_embedding.embedding IS '1024-dim vector from mxbai-embed-large';
