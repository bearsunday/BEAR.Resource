UPDATE users
   SET provider = :provider,
       subject = :subject
 WHERE id = :userId
   AND subject IS NULL;
