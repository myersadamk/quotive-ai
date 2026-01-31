-- Add created_at to label table for lineage tracking
-- (Note: label table already has created_at from V6__add_audit_columns.sql)

-- Create label_suggestion audit table
CREATE TABLE label_suggestion (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  quote_id        UUID NOT NULL REFERENCES quote(id) ON DELETE CASCADE,
  pillar          TEXT NOT NULL,
  suggested_value TEXT NOT NULL,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Indexes for common queries
CREATE INDEX label_suggestion_pillar_idx ON label_suggestion(pillar);
CREATE INDEX label_suggestion_created_at_idx ON label_suggestion(created_at);
CREATE INDEX label_suggestion_quote_id_idx ON label_suggestion(quote_id);
