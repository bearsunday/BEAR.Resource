SELECT l.product_id, p.name, p.price, l.quantity
  FROM cart_lines l
  JOIN products p ON p.id = l.product_id
 WHERE l.cart_id = :cartId
 ORDER BY l.product_id;
