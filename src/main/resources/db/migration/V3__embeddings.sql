-- QUOTE_EMBEDDING: Versioned embeddings with pgvector support
-- Using dimension 384 for sentence-transformers/all-MiniLM-L6-v2
CREATE TABLE quote_embedding (
  quote_id      UUID NOT NULL REFERENCES quote(id) ON DELETE CASCADE,
  model_name    TEXT NOT NULL,
  model_version TEXT NOT NULL,
  dim           INT  NOT NULL,
  embedding     vector(384) NOT NULL,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (quote_id, model_name, model_version)
);

-- HNSW index for fast approximate nearest neighbor search using cosine distance
CREATE INDEX quote_embedding_hnsw_cosine
  ON quote_embedding USING hnsw (embedding vector_cosine_ops)
  WITH (m = 16, ef_construction = 128);

-- Optional: Uncomment for IVFFlat index instead
-- CREATE INDEX quote_embedding_ivf_cosine
--   ON quote_embedding USING ivfflat (embedding vector_cosine_ops) WITH (lists = 200);

