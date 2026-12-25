SELECT a.id AS application_id, a.event_id, a.attendee_name, a.email, a.applied_at,
       e.title, e.starts_at, e.ends_at, e.place, e.capacity, e.taken, e.status
  FROM applications a
  JOIN events e ON e.id = a.event_id
 WHERE a.id = :applicationId;
