SELECT bookings.id AS booking_id, doctor_id, doctors.name AS doctor_name, date, time, patient_name, phone, symptoms, medicine, status
  FROM bookings
  JOIN doctors ON doctors.id = doctor_id
 WHERE patient_id = :patientId
 ORDER BY date DESC, time DESC;
