-- Enable pgvector extension for vector similarity search
CREATE EXTENSION IF NOT EXISTS vector;

-- Enable pgcrypto for hashing functions (digest, encode)
CREATE EXTENSION IF NOT EXISTS pgcrypto;

