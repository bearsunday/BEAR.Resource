SELECT product_id, name, price, quantity
  FROM order_lines
 WHERE order_id = :orderId
 ORDER BY product_id;
