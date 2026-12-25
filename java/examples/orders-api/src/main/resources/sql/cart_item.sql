SELECT c.id AS cart_id, o.id AS order_id
  FROM carts c
  LEFT JOIN orders o ON o.cart_id = c.id
 WHERE c.id = :cartId;
