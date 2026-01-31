-- Fetch quotes with optional tag and user filters
-- Tags filter: When provided, returns quotes having ALL specified label keys
-- User filter: When provided, can be extended to filter by user feedback/preferences (future)
-- Uses subquery to handle DISTINCT with RANDOM() ordering
SELECT q.id, q.text, q.text_sha256, q.author_name, q.source_title, q.source_year, q.lang, q.is_active, q.created_at, q.updated_at
FROM quote q
WHERE q.is_active = true
  AND (:tag_count = 0 OR q.id IN (
    SELECT ql.quote_id
    FROM quote_label ql
    JOIN label l ON ql.label_id = l.id
    WHERE l.key = ANY(:tags)
    GROUP BY ql.quote_id
    HAVING COUNT(DISTINCT l.key) = :tag_count
  ))
ORDER BY RANDOM()
LIMIT :limit OFFSET :offset;
