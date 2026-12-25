SELECT bookings.id AS booking_id, doctor_id, doctors.name AS doctor_name, date, time, patient_name, phone, symptoms, medicine, status
  FROM bookings
  JOIN doctors ON doctors.id = doctor_id
 WHERE bookings.id = :bookingId
   AND patient_id = :patientId;
