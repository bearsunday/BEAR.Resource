UPDATE orders
   SET status = 'shipped', shipped_at = :now, tracking_number = :trackingNumber
 WHERE id = :orderId
   AND status = 'paid';
