UPDATE orders
   SET status = 'paid', paid_at = :now
 WHERE id = :orderId
   AND status = 'reserved';
