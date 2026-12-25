SELECT id
  FROM applications
 WHERE event_id = :eventId
   AND email = :email;
