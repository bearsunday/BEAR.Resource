UPDATE loans
   SET status = 'lent'
 WHERE id = :loanId
   AND status = 'reserved'
   AND start_on <= :today
   AND end_on >= :today
   AND EXISTS (SELECT 1 FROM equipments WHERE equipments.id = loans.equipment_id AND trouble IS NULL)
   AND NOT EXISTS (SELECT 1 FROM loans other WHERE other.equipment_id = loans.equipment_id AND other.status = 'lent');
