UPDATE orders
   SET status = 'cancelled', closed_at = :now
 WHERE id = :orderId
   AND status IN ('placed', 'reserved', 'paid');
