-- Quote normalization table for audit trail
CREATE TABLE quote_normalization (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    run_id          UUID NOT NULL,
    quote_id        UUID NOT NULL REFERENCES quote(id) ON DELETE CASCADE,
    original_text   TEXT NOT NULL,
    corrected_text  TEXT NOT NULL,
    changes         JSONB NOT NULL DEFAULT '[]',
    confidence      DECIMAL(3,2),
    source          VARCHAR(100) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reviewed_at     TIMESTAMPTZ,
    applied_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Index for querying by run (bulk operations)
CREATE INDEX idx_normalization_run ON quote_normalization(run_id);

-- Index for querying by status
CREATE INDEX idx_normalization_status ON quote_normalization(status);

-- Partial index for pending normalizations by confidence (review queue)
CREATE INDEX idx_normalization_pending_confidence
    ON quote_normalization(confidence)
    WHERE status = 'PENDING';

-- Index for finding normalizations by quote
CREATE INDEX idx_normalization_quote ON quote_normalization(quote_id);

COMMENT ON TABLE quote_normalization IS 'Audit trail for quote text normalizations';
COMMENT ON COLUMN quote_normalization.run_id IS 'Groups normalizations by run for bulk operations';
COMMENT ON COLUMN quote_normalization.source IS 'Filter class name that generated this normalization (e.g., EmDashCorrectionFilter)';
COMMENT ON COLUMN quote_normalization.status IS 'PENDING, APPLIED, REJECTED, or REVERTED';
COMMENT ON COLUMN quote_normalization.confidence IS 'NULL for rule-based (implicit 1.0), 0.0-1.0 for LLM-based';
