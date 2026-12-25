DELETE FROM todos WHERE list_id = :listId;
DELETE FROM lists WHERE id = :listId;
