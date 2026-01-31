INSERT INTO quote(text, text_sha256, author_name, source_title, source_year, lang)
VALUES (:text,
        encode(digest(lower(btrim(:text)), 'sha256'), 'hex'),
        :author_name,
        :source_title,
        :source_year,
        :lang)
ON CONFLICT (text_sha256) DO UPDATE
SET author_name = EXCLUDED.author_name,
    source_title = EXCLUDED.source_title,
    source_year = EXCLUDED.source_year
RETURNING id


