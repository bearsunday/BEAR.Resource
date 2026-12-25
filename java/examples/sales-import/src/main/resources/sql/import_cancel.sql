DELETE FROM imports
WHERE id = :importId AND status = 'finished';
