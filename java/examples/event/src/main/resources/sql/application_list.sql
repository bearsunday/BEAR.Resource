SELECT attendee_name, email, applied_at
  FROM applications
 WHERE event_id = :eventId
 ORDER BY applied_at, id;
