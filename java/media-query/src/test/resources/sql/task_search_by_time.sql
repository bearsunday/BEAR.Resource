SELECT id FROM tasks
 WHERE (CAST(:from AS TIMESTAMP) IS NULL OR done_at >= :from)
   AND (CAST(:until AS TIMESTAMP) IS NULL OR done_at <= :until)
 ORDER BY id
