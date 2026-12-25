SELECT id
FROM imports
WHERE status IN ('running', 'waiting')
ORDER BY uploaded_at, id;
