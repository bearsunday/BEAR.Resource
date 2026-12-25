INSERT INTO bookings (id, doctor_id, date, time, patient_name, phone, status)
SELECT :bookingId, :doctorId, :date, :time, :patientName, :phone, 'booked'
 WHERE NOT EXISTS (
       SELECT 1 FROM bookings
        WHERE doctor_id = :doctorId AND date = :date AND time = :time AND status <> 'cancelled');
