CREATE TABLE IF NOT EXISTS shops (
    id INTEGER NOT NULL PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    intro VARCHAR(200) NOT NULL
);
CREATE TABLE IF NOT EXISTS notices (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    title VARCHAR(50) NOT NULL,
    body TEXT NOT NULL,
    posted_at DATETIME NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_notices_posted ON notices (posted_at, id);
CREATE TABLE IF NOT EXISTS notice_shops (
    notice_id VARCHAR(36) NOT NULL,
    shop_id INTEGER NOT NULL,
    PRIMARY KEY (notice_id, shop_id),
    CONSTRAINT fk_notice_shops_notice FOREIGN KEY (notice_id) REFERENCES notices (id),
    CONSTRAINT fk_notice_shops_shop FOREIGN KEY (shop_id) REFERENCES shops (id)
);
CREATE INDEX IF NOT EXISTS idx_notice_shops_shop ON notice_shops (shop_id);
