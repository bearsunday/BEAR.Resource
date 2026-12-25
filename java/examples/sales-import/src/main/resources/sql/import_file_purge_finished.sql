DELETE FROM import_files
WHERE import_id IN (SELECT id FROM imports WHERE status = 'finished');
