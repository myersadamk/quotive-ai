-- V16__quote_attribution.sql
-- Attribution sanitization: extract author and source from combined author_name values

-- Attribution extraction results (created only when source data exists)
CREATE TABLE quote_attribution (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quote_id        UUID NOT NULL REFERENCES quote(id) ON DELETE CASCADE,

    -- Extracted fields
    author          TEXT,           -- Extracted author name (if any)
    source          TEXT,           -- Extracted source title (if any)

    -- Provenance
    raw_value       TEXT NOT NULL,  -- Original author_name value (preserved before destructive update)

    created_at      TIMESTAMPTZ DEFAULT now(),

    UNIQUE(quote_id)  -- One attribution per quote
);

CREATE INDEX idx_quote_attribution_quote_id ON quote_attribution(quote_id);
CREATE INDEX idx_quote_attribution_source ON quote_attribution(source) WHERE source IS NOT NULL;

COMMENT ON TABLE quote_attribution IS 'Author attribution sanitization results - extracts source data from author_name before cleanup';
COMMENT ON COLUMN quote_attribution.author IS 'Extracted author name (if any)';
COMMENT ON COLUMN quote_attribution.source IS 'Extracted source title (if any)';
COMMENT ON COLUMN quote_attribution.raw_value IS 'Original author_name value (preserved before destructive update)';
