-- A day is stored as yyyy-MM-dd, in Japan.
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    role VARCHAR(8) NOT NULL,
    CONSTRAINT ck_users_role CHECK (role IN ('borrower', 'staff'))
);
-- trouble: what is broken, and NULL while the equipment can be used.
CREATE TABLE IF NOT EXISTS equipments (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    name VARCHAR(60) NOT NULL,
    category VARCHAR(12) NOT NULL,
    note VARCHAR(400) NOT NULL,
    max_days INTEGER NOT NULL,
    trouble VARCHAR(200),
    CONSTRAINT ck_equipments_max_days CHECK (max_days BETWEEN 1 AND 31)
);
-- status is what people did. Whether a loan is ready, lapsed or overdue follows from the day and is not stored.
CREATE TABLE IF NOT EXISTS loans (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    equipment_id VARCHAR(36) NOT NULL,
    borrower_id INTEGER NOT NULL,
    start_on VARCHAR(10) NOT NULL,
    end_on VARCHAR(10) NOT NULL,
    status VARCHAR(9) NOT NULL,
    returned_on VARCHAR(10),
    CONSTRAINT fk_loans_equipment FOREIGN KEY (equipment_id) REFERENCES equipments (id),
    CONSTRAINT fk_loans_borrower FOREIGN KEY (borrower_id) REFERENCES users (id),
    CONSTRAINT ck_loans_period CHECK (end_on >= start_on),
    CONSTRAINT ck_loans_status CHECK (status IN ('reserved', 'lent', 'returned', 'cancelled')),
    CONSTRAINT ck_loans_returned CHECK ((status = 'returned') = (returned_on IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS idx_loans_equipment ON loans (equipment_id, end_on);
CREATE INDEX IF NOT EXISTS idx_loans_borrower ON loans (borrower_id, start_on);
-- However it is written, one piece of equipment is with one person at a time.
CREATE UNIQUE INDEX IF NOT EXISTS uq_loans_lent ON loans (equipment_id) WHERE status = 'lent';
