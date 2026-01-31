SELECT ql.quote_id, ql.label_id, ql.model_name, ql.model_version, ql.confidence, ql.rationale, ql.created_at
FROM quote_label ql
WHERE ql.quote_id = :quote_id
ORDER BY ql.created_at DESC;

