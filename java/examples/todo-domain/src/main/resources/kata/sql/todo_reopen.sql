UPDATE todos SET completed_at = NULL WHERE id = :todoId AND completed_at IS NOT NULL
