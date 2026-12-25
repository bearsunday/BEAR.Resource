UPDATE todos SET completed_at = :completedAt WHERE id = :todoId AND completed_at IS NULL
