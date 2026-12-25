UPDATE products
   SET stock = stock + (SELECT l.quantity FROM order_lines l WHERE l.order_id = :orderId AND l.product_id = products.id)
 WHERE id IN (SELECT product_id FROM order_lines WHERE order_id = :orderId);
