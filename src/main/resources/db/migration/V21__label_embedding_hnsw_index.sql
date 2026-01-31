-- =============================================================================
-- Switch Label Embedding Index from IVFFlat to HNSW
-- =============================================================================
--
-- WHY: IVFFlat requires tuning (probes) and sufficient data to work correctly.
-- With default probes=1 and lists=100, queries can miss results when data is
-- sparse. This caused flaky tests and could affect production recall.
--
-- HNSW (Hierarchical Navigable Small World) is more robust:
--   - Works correctly from the first vector (no minimum data requirement)
--   - No probes tuning needed
--   - Better recall by default
--   - Memory overhead is negligible for taxonomy-sized tables (<10k labels)
--
-- =============================================================================

-- Drop the IVFFlat index
DROP INDEX IF EXISTS label_embedding_ivfflat_cosine;

-- Create HNSW index for cosine similarity
-- Parameters:
--   m=16: Max connections per node (default, good balance of speed/recall)
--   ef_construction=64: Build-time search width (default, good quality)
CREATE INDEX label_embedding_hnsw_cosine
    ON label_embedding USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);

COMMENT ON INDEX label_embedding_hnsw_cosine IS 'HNSW index for semantic label similarity search';
