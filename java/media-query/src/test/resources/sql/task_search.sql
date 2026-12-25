SELECT id FROM tasks
 WHERE (:id IS NULL OR id = :id)
   AND (:title IS NULL OR title = :title)
   AND (:priority IS NULL OR priority = :priority)
   AND (:dueDate IS NULL OR due_date = :dueDate)
 ORDER BY id
