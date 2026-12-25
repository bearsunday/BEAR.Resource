INSERT INTO bookings (id, doctor_id, patient_id, date, time, patient_name, phone, symptoms, medicine, status)
SELECT :bookingId, :doctorId, :patientId, :date, :time, :patientName, :phone, :symptoms, :medicine, 'booked'
 WHERE NOT EXISTS (
       SELECT 1 FROM bookings
        WHERE doctor_id = :doctorId AND date = :date AND time = :time AND status <> 'cancelled');
