-- Times are UTC, as yyyy-MM-dd HH:mm:ss. Money is yen.
CREATE TABLE IF NOT EXISTS products (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    price INTEGER NOT NULL CHECK (price >= 0),
    stock INTEGER NOT NULL CHECK (stock >= 0)
);
CREATE TABLE IF NOT EXISTS carts (
    id VARCHAR(36) NOT NULL PRIMARY KEY
);
CREATE TABLE IF NOT EXISTS cart_lines (
    cart_id VARCHAR(36) NOT NULL REFERENCES carts (id),
    product_id VARCHAR(36) NOT NULL REFERENCES products (id),
    quantity INTEGER NOT NULL CHECK (quantity BETWEEN 1 AND 99),
    PRIMARY KEY (cart_id, product_id)
);
CREATE TABLE IF NOT EXISTS orders (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    cart_id VARCHAR(36) NOT NULL UNIQUE REFERENCES carts (id),
    status VARCHAR(9) NOT NULL CHECK (status IN ('placed', 'reserved', 'paid', 'shipped', 'received', 'cancelled', 'refunded')),
    address VARCHAR(200) NOT NULL,
    total INTEGER NOT NULL,
    placed_at VARCHAR(19) NOT NULL,
    paid_at VARCHAR(19),
    shipped_at VARCHAR(19),
    tracking_number VARCHAR(50),
    closed_at VARCHAR(19)
);
CREATE INDEX IF NOT EXISTS idx_orders_status ON orders (status, paid_at);
CREATE TABLE IF NOT EXISTS order_lines (
    order_id VARCHAR(36) NOT NULL REFERENCES orders (id),
    product_id VARCHAR(36) NOT NULL REFERENCES products (id),
    name VARCHAR(100) NOT NULL,
    price INTEGER NOT NULL,
    quantity INTEGER NOT NULL,
    PRIMARY KEY (order_id, product_id)
);
