-- Only a loan that is out and not overdue, to a later day, before the next reservation, and for a borrower without an overdue loan.
UPDATE loans
   SET end_on = :endOn
 WHERE id = :loanId
   AND status = 'lent'
   AND end_on >= :today
   AND end_on < :endOn
   AND NOT EXISTS (
       SELECT 1
         FROM loans other
        WHERE other.equipment_id = loans.equipment_id
          AND other.id <> loans.id
          AND other.status = 'reserved'
          AND other.start_on <= :endOn
          AND other.end_on >= loans.start_on
   )
   AND NOT EXISTS (
       SELECT 1 FROM loans late WHERE late.borrower_id = loans.borrower_id AND late.status = 'lent' AND late.end_on < :today
   );
