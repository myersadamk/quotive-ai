-- Comprehensive indexing and foreign key constraints for query performance
-- Addresses N+1 query issues in GraphQL, particularly for quote.labels fetching

-- ==========================================
-- FOREIGN KEY CONSTRAINTS
-- ==========================================
-- These enforce referential integrity at the database level and enable cascading deletes

-- quote_embedding already has FK, just ensuring it's properly indexed
CREATE INDEX IF NOT EXISTS idx_quote_embedding_quote_id ON quote_embedding(quote_id);
CREATE INDEX IF NOT EXISTS idx_quote_embedding_model ON quote_embedding(model_name, model_version);

-- ==========================================
-- QUOTE TABLE INDEXES
-- ==========================================
-- Primary access patterns: pagination, filtering, author lookup

-- Composite index for efficient pagination with stable ordering
-- Already exists in V8: quote_created_at_idx
-- CREATE INDEX IF NOT EXISTS idx_quote_pagination ON quote(created_at DESC, id);

-- Text search support (for future full-text search)
CREATE INDEX IF NOT EXISTS idx_quote_text_norm ON quote(text_norm) WHERE text_norm IS NOT NULL;

-- Hash lookup for deduplication
CREATE INDEX IF NOT EXISTS idx_quote_text_sha256 ON quote(text_sha256);

-- ==========================================
-- QUOTE_LABEL INDEXES
-- ==========================================
-- Critical for GraphQL DataLoader batch fetching and label filtering

-- Composite index for efficient batch loading of labels per quote
-- Supports: SELECT * FROM quote_label WHERE quote_id IN (?, ?, ...) ORDER BY confidence DESC
CREATE INDEX IF NOT EXISTS idx_quote_label_batch_fetch ON quote_label(quote_id, label_id, confidence DESC);

-- Reverse lookup: find all quotes for a given label
-- Already exists in V2: quote_label_label_id_idx
-- Already exists in V8: quote_label_label_id_quote_id_idx

-- ==========================================
-- LABEL TABLE INDEXES
-- ==========================================
-- Category filtering and label lookup

-- Already exists in V2: label_category_idx
-- Index on key for fast label lookups
CREATE INDEX IF NOT EXISTS idx_label_key ON label(key);

-- Composite index for category + key lookups
CREATE INDEX IF NOT EXISTS idx_label_category_key ON label(category, key);

-- ==========================================
-- QUOTE_AUTHOR INDEXES
-- ==========================================
-- Junction table for many-to-many quote-author relationships

CREATE INDEX IF NOT EXISTS idx_quote_author_quote_id ON quote_author(quote_id);
CREATE INDEX IF NOT EXISTS idx_quote_author_author_id ON quote_author(author_id);

-- ==========================================
-- AUTHOR TABLE INDEXES
-- ==========================================
-- Name lookup and autocomplete

-- Unique constraint already provides index, but add prefix search support
CREATE INDEX IF NOT EXISTS idx_author_name_prefix ON author(name text_pattern_ops);

-- ==========================================
-- QUERY PLANNER STATISTICS
-- ==========================================
-- Update statistics for the query planner to make informed decisions

ANALYZE quote;
ANALYZE quote_label;
ANALYZE label;
ANALYZE quote_embedding;
ANALYZE quote_author;
ANALYZE author;

