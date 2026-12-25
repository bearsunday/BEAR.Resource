UPDATE todos
   SET title = :title, note = :note, due_date = :dueDate, priority = :priority
 WHERE id = :todoId
