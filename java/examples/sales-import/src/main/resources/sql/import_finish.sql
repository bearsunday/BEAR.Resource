UPDATE imports SET status = 'finished'
WHERE id = :importId AND status = 'running';
