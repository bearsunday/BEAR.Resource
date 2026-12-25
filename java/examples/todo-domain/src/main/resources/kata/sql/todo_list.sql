SELECT id, list_id, title, note, due_date, priority, completed_at
  FROM todos
 WHERE list_id = :listId
   AND (:done IS NULL OR (completed_at IS NOT NULL) = :done)
 ORDER BY completed_at IS NOT NULL, due_date IS NULL, due_date, id
