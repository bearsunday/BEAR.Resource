SELECT id, name, is_approver
  FROM users
 WHERE provider = :provider
   AND subject = :subject;
