SELECT
    i.id,
    i.file_name,
    i.uploaded_at,
    i.status,
    CASE WHEN i.status = 'finished' THEN (SELECT COUNT(*) FROM sales s WHERE s.import_id = i.id) END AS imported_count,
    CASE WHEN i.status = 'finished' THEN (SELECT COUNT(*) FROM import_lines l WHERE l.import_id = i.id AND l.fail_reason IS NULL) END AS duplicate_count,
    CASE WHEN i.status = 'finished' THEN (SELECT COUNT(*) FROM import_lines l WHERE l.import_id = i.id AND l.fail_reason IS NOT NULL) END AS failed_count
FROM imports i
ORDER BY i.uploaded_at DESC, i.id DESC
