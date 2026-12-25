UPDATE bookings
   SET status = 'cancelled'
 WHERE id = :bookingId
   AND status = 'booked';
