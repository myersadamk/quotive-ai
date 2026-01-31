-- Add standard audit columns (created_at, updated_at, is_active) to all tables
-- This ensures consistent metadata across all entities

-- Label table
ALTER TABLE label
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

-- Author table
ALTER TABLE author
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

-- Quote_author table (link table - only needs created_at)
-- Note: quote_label already has created_at from V2
ALTER TABLE quote_author
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- Create triggers to maintain updated_at timestamps
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ language 'plpgsql';

-- Apply triggers to tables with updated_at
CREATE TRIGGER update_label_updated_at BEFORE UPDATE ON label
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_author_updated_at BEFORE UPDATE ON author
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- Note: quote table already has updated_at trigger from V2

