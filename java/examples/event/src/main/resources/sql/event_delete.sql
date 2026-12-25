DELETE FROM events
 WHERE id = :eventId
   AND status = 'draft';
