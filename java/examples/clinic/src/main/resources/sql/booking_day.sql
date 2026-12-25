SELECT id AS booking_id, date, time, patient_name, phone, status
  FROM bookings
 WHERE date = :date
   AND status <> 'cancelled'
 ORDER BY time;
