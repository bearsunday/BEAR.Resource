UPDATE tasks SET open = 0, done_at = :doneAt WHERE id = :id AND done_at IS NULL
