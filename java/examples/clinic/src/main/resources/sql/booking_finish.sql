UPDATE bookings
   SET status = 'finished'
 WHERE id = :bookingId
   AND status = 'arrived';
