SELECT id, text, text_sha256, author_name, source_title, source_year, lang, is_active, created_at, updated_at
FROM quote
WHERE is_active = true
ORDER BY created_at DESC
LIMIT :limit OFFSET :offset;

