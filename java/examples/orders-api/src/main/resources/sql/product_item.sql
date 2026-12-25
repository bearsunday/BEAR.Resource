SELECT id AS product_id, name, price, stock
  FROM products
 WHERE id = :productId;
