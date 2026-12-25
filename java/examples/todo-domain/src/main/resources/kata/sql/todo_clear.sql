DELETE FROM todos WHERE list_id = :listId AND completed_at IS NOT NULL
