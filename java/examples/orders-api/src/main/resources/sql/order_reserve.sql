UPDATE orders
   SET status = 'reserved'
 WHERE id = :orderId
   AND status = 'placed';
