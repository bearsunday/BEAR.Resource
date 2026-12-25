UPDATE orders
   SET status = 'refunded', closed_at = :now
 WHERE id = :orderId
   AND status IN ('shipped', 'received');
