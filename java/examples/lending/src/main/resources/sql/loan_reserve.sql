-- Only for equipment that works and is free in the period, and for a borrower without an overdue loan.
-- An overdue loan keeps the equipment until today.
INSERT INTO loans (id, equipment_id, borrower_id, start_on, end_on, status)
SELECT :loanId, id, :borrowerId, :startOn, :endOn, 'reserved'
  FROM equipments
 WHERE id = :equipmentId
   AND trouble IS NULL
   AND NOT EXISTS (
       SELECT 1
         FROM loans
        WHERE equipment_id = :equipmentId
          AND (status = 'reserved' OR status = 'lent')
          AND start_on <= :endOn
          AND CASE WHEN status = 'lent' THEN MAX(end_on, :today) ELSE end_on END >= :startOn
   )
   AND NOT EXISTS (SELECT 1 FROM loans WHERE borrower_id = :borrowerId AND status = 'lent' AND end_on < :today);
