SELECT loans.id AS loan_id, equipment_id, equipments.name AS equipment_name, trouble, borrower_id, users.name AS borrower_name, phone,
       start_on, end_on, status, returned_on,
       EXISTS (SELECT 1 FROM loans other WHERE other.equipment_id = loans.equipment_id AND other.status = 'lent' AND other.id <> loans.id) AS with_another
  FROM loans
  JOIN equipments ON equipments.id = equipment_id
  JOIN users ON users.id = borrower_id
 WHERE borrower_id = :borrowerId
   AND (status IN ('returned', 'cancelled') OR (status = 'reserved' AND end_on < :today))
 ORDER BY start_on DESC, loans.id
