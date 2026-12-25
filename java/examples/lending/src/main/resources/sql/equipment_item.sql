SELECT id AS equipment_id, name, category, note, max_days, trouble
  FROM equipments
 WHERE id = :equipmentId;
