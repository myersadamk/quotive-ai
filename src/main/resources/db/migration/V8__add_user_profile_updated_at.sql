-- Add updated_at column to user_profile table for audit tracking
ALTER TABLE user_profile
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- Create trigger to maintain updated_at timestamp
CREATE TRIGGER update_user_profile_updated_at BEFORE UPDATE ON user_profile
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
