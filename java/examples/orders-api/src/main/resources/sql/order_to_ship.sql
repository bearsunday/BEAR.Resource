SELECT id AS order_id, status, address, total, placed_at, paid_at, shipped_at, tracking_number, closed_at
  FROM orders
 WHERE status = 'paid'
 ORDER BY paid_at, id;
