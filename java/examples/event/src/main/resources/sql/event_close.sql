UPDATE events
   SET status = 'closed'
 WHERE id = :eventId
   AND status = 'published'
   AND starts_at > :now;
