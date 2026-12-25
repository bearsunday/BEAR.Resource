SELECT id AS event_id, title, starts_at, ends_at, place, description, capacity, taken, status
  FROM events
 WHERE status IN ('published', 'closed')
   AND starts_at > :now
 ORDER BY starts_at, id;
