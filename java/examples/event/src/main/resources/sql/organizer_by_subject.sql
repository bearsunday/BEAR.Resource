SELECT id, name
  FROM organizers
 WHERE provider = :provider
   AND subject = :subject;
