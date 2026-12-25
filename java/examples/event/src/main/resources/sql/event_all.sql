SELECT id AS event_id, title, starts_at, ends_at, place, description, capacity, taken, status
  FROM events
 ORDER BY starts_at DESC, id;
