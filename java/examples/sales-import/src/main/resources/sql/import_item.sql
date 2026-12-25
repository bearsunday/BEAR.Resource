SELECT
    i.id,
    i.file_name,
    i.uploaded_at,
    i.status,
    (SELECT COUNT(*) FROM sales s WHERE s.import_id = i.id) AS imported_count,
    (SELECT COUNT(*) FROM import_lines l WHERE l.import_id = i.id AND l.fail_reason IS NULL) AS duplicate_count,
    (SELECT COUNT(*) FROM import_lines l WHERE l.import_id = i.id AND l.fail_reason IS NOT NULL) AS failed_count
FROM imports i
WHERE i.id = :importId;
