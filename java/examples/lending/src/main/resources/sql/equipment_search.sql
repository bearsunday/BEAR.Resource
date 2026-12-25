-- An overdue loan keeps the equipment until today.
SELECT * FROM (
    SELECT id AS equipment_id, name, category, note, max_days, trouble,
           EXISTS (
               SELECT 1
                 FROM loans
                WHERE loans.equipment_id = equipments.id
                  AND (status = 'reserved' OR status = 'lent')
                  AND start_on <= :endOn
                  AND CASE WHEN status = 'lent' THEN MAX(end_on, :today) ELSE end_on END >= :startOn
           ) AS taken
      FROM equipments
     WHERE (:keyword IS NULL OR INSTR(LOWER(name || ' ' || note), LOWER(:keyword)) > 0)
       AND (:category IS NULL OR category = :category)
)
 WHERE (:free = 0 OR (taken = 0 AND trouble IS NULL))
 ORDER BY name, equipment_id
