DELETE FROM attachments
 WHERE request_id IN (SELECT id FROM requests WHERE id = :requestId AND status = 'draft');
DELETE FROM requests
 WHERE id = :requestId
   AND status = 'draft';
