UPDATE events
   SET title = COALESCE(:title, title),
       starts_at = COALESCE(:startsAt, starts_at),
       ends_at = COALESCE(:endsAt, ends_at),
       place = COALESCE(:place, place),
       description = COALESCE(:description, description),
       capacity = COALESCE(:capacity, capacity)
 WHERE id = :eventId
   AND status IN ('draft', 'published', 'closed')
   AND starts_at > :now
   AND taken <= COALESCE(:capacity, capacity)
   AND (status = 'draft'
        OR COALESCE(:startsAt, starts_at) = starts_at AND COALESCE(:endsAt, ends_at) = ends_at);
