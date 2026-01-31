-- Semantic similarity search using pgvector cosine distance operator (<=>)
-- Returns quote IDs ordered by similarity (closest first)
SELECT qe.quote_id
FROM quote_embedding qe
WHERE qe.model_name = :model_name
  AND qe.model_version = :model_version
ORDER BY qe.embedding <=> :query_vector::vector
LIMIT :limit
