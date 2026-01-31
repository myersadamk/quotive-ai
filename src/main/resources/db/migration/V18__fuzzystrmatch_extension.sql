-- Enable fuzzystrmatch for string similarity functions
-- Provides: levenshtein(), soundex(), metaphone(), dmetaphone()
-- Useful for typo detection in taxonomy labels
CREATE EXTENSION IF NOT EXISTS fuzzystrmatch;
