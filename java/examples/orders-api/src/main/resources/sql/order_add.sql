INSERT INTO orders (id, cart_id, status, address, total, placed_at)
VALUES (:orderId, :cartId, 'placed', :address, :total, :placedAt);
