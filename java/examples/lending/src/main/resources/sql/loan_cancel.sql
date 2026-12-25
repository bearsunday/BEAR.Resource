UPDATE loans
   SET status = 'cancelled'
 WHERE id = :loanId
   AND status = 'reserved'
   AND end_on >= :today;
