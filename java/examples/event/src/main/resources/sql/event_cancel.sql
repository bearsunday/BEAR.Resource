UPDATE events
   SET status = 'cancelled'
 WHERE id = :eventId
   AND status IN ('published', 'closed')
   AND starts_at > :now;
