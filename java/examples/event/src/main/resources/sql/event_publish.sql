UPDATE events
   SET status = 'published'
 WHERE id = :eventId
   AND status = 'draft'
   AND starts_at > :now
   AND starts_at <= :oneYearLater;
