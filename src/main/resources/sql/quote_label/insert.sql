INSERT INTO quote_label(quote_id, label_id, model_name, model_version, confidence, rationale)
VALUES (:quote_id, :label_id, :model_name, :model_version, :confidence, :rationale)
ON CONFLICT (quote_id, label_id, model_name, model_version) DO NOTHING;




