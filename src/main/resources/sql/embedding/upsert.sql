INSERT INTO quote_embedding(quote_id, model_name, model_version, dim, embedding)
VALUES (:quote_id, :model_name, :model_version, :dim, :embedding)
ON CONFLICT (quote_id, model_name, model_version)
DO UPDATE SET embedding = EXCLUDED.embedding, dim = EXCLUDED.dim;




