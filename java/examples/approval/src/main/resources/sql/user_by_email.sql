SELECT id, name, is_approver
  FROM users
 WHERE email = :email
   AND subject IS NULL;
