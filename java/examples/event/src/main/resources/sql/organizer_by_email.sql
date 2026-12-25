SELECT id, name
  FROM organizers
 WHERE email = :email
   AND subject IS NULL;
