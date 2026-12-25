SELECT id, list_id, title, note, due_date, priority, completed_at
  FROM todos
 WHERE id = :todoId
