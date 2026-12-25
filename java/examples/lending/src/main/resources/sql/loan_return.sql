UPDATE loans
   SET status = 'returned', returned_on = :today
 WHERE id = :loanId
   AND status = 'lent';
