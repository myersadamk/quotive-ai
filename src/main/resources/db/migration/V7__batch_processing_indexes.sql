-- Add indexes for batch processing and classification queries

-- Index for batch fetching quotes (supports LIMIT/OFFSET pagination)
-- Uses created_at for stable ordering in pagination
CREATE INDEX IF NOT EXISTS quote_created_at_idx ON quote(created_at DESC, id);

-- Index for filtering active quotes (most common query pattern)
CREATE INDEX IF NOT EXISTS quote_is_active_idx ON quote(is_active) WHERE is_active = true;

-- Index for finding quotes by author (common search pattern)
CREATE INDEX IF NOT EXISTS quote_author_name_idx ON quote(author_name) WHERE author_name IS NOT NULL;

-- Composite index for quote_label queries by quote_id with confidence filtering
-- Supports finding labels for a quote and filtering by confidence threshold
CREATE INDEX IF NOT EXISTS quote_label_quote_id_confidence_idx ON quote_label(quote_id, confidence DESC);

-- Index for finding all quotes with a specific label (reverse lookup)
CREATE INDEX IF NOT EXISTS quote_label_label_id_quote_id_idx ON quote_label(label_id, quote_id);

-- Index for model provenance queries (finding all classifications by a model)
CREATE INDEX IF NOT EXISTS quote_label_model_idx ON quote_label(model_name, model_version);

-- Index for recent classifications (monitoring/debugging)
CREATE INDEX IF NOT EXISTS quote_label_created_at_idx ON quote_label(created_at DESC);

-- Analyze tables to update statistics for query planner
ANALYZE quote;
ANALYZE quote_label;
ANALYZE label;
