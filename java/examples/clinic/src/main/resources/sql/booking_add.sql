INSERT INTO bookings (id, date, time, patient_name, phone, status)
SELECT :bookingId, :date, :time, :patientName, :phone, 'booked'
 WHERE NOT EXISTS (SELECT 1 FROM bookings WHERE date = :date AND time = :time AND status <> 'cancelled');
