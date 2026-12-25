UPDATE bookings
   SET status = 'arrived'
 WHERE id = :bookingId
   AND date = :today
   AND status = 'booked';
