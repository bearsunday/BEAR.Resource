SELECT COUNT(*)
  FROM loans
 WHERE borrower_id = :id
   AND status = 'lent'
   AND end_on < :today;
