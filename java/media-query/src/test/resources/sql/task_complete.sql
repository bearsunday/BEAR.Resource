UPDATE tasks SET open = FALSE, done_at = :doneAt WHERE id = :id AND done_at IS NULL
