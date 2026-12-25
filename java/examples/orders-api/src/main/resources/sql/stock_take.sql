-- All the lines or none of them
UPDATE products
   SET stock = stock - (SELECT l.quantity FROM order_lines l WHERE l.order_id = :orderId AND l.product_id = products.id)
 WHERE id IN (SELECT product_id FROM order_lines WHERE order_id = :orderId)
   AND NOT EXISTS (
       SELECT 1
         FROM order_lines l
         JOIN products p ON p.id = l.product_id
        WHERE l.order_id = :orderId
          AND p.stock < l.quantity);
