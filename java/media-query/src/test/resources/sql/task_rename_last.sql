UPDATE tasks SET title = 'renamed' WHERE id = :id;
DELETE FROM tasks WHERE title = 'none'
