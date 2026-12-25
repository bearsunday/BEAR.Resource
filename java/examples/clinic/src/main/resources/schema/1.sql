-- A day and a time of day in Japan: 2026-01-15 and 09:30
CREATE TABLE IF NOT EXISTS bookings (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    date VARCHAR(10) NOT NULL,
    time VARCHAR(5) NOT NULL,
    patient_name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    status VARCHAR(9) NOT NULL DEFAULT 'booked',
    CONSTRAINT ck_bookings_status CHECK (status IN ('booked', 'arrived', 'finished', 'cancelled'))
);
-- One patient a slot; a cancelled booking gives it back
CREATE UNIQUE INDEX IF NOT EXISTS uq_bookings_slot ON bookings (date, time) WHERE status <> 'cancelled';
