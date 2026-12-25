UPDATE orders
   SET status = 'received', closed_at = :now
 WHERE id = :orderId
   AND status = 'shipped';
