UPDATE imports SET status = 'running'
WHERE id = :importId AND status IN ('waiting', 'running');
