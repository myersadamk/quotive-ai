-- Drop the btree index on text_norm which cannot handle long quotes
-- (btree max row size is ~2704 bytes, some quotes exceed this)
-- Deduplication uses text_sha256 index instead, so this index is not needed
DROP INDEX IF EXISTS idx_quote_text_norm;
