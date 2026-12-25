SELECT row_number, 'imported' AS outcome, NULL AS row_text, NULL AS fail_reason
FROM sales
WHERE import_id = :importId
UNION ALL
SELECT row_number, CASE WHEN fail_reason IS NULL THEN 'duplicate' ELSE 'failed' END, row_text, fail_reason
FROM import_lines
WHERE import_id = :importId
ORDER BY row_number;
