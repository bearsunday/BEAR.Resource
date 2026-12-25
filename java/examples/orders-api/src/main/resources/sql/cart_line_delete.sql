DELETE FROM cart_lines
 WHERE cart_id = :cartId
   AND product_id = :productId;
