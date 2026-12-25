INSERT INTO cart_lines (cart_id, product_id, quantity)
VALUES (:cartId, :productId, :quantity)
    ON CONFLICT (cart_id, product_id) DO UPDATE SET quantity = quantity + excluded.quantity
 WHERE quantity + excluded.quantity <= 99;
