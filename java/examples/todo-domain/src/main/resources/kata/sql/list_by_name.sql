SELECT l.id AS list_id,
       l.name AS list_name,
       (SELECT COUNT(*) FROM todos t WHERE t.list_id = l.id AND t.completed_at IS NULL) AS open_count
  FROM lists l
 WHERE l.name = :listName
