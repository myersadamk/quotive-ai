-- Index for efficient lookup by external reference (Auth0 user ID)
CREATE INDEX IF NOT EXISTS idx_user_profile_external_ref
    ON user_profile(external_ref);
