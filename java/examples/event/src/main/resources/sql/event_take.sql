UPDATE events
   SET taken = taken + 1
 WHERE id = :eventId
   AND status = 'published'
   AND starts_at > :now
   AND taken < capacity;
