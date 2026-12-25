-- A second doctor comes; every booking until then is with the director
CREATE TABLE doctors (
    id INTEGER PRIMARY KEY,
    name VARCHAR(50) NOT NULL
);
INSERT INTO doctors (id, name) VALUES (1, '桜井先生'), (2, '佐々木先生');
-- SQLite adds no column that is NOT NULL and refers to another table, so the table is made again
CREATE TABLE bookings_with_doctor (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    doctor_id INTEGER NOT NULL REFERENCES doctors (id),
    date VARCHAR(10) NOT NULL,
    time VARCHAR(5) NOT NULL,
    patient_name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    status VARCHAR(9) NOT NULL DEFAULT 'booked',
    CONSTRAINT ck_bookings_status CHECK (status IN ('booked', 'arrived', 'finished', 'cancelled'))
);
INSERT INTO bookings_with_doctor (id, doctor_id, date, time, patient_name, phone, status)
SELECT id, 1, date, time, patient_name, phone, status FROM bookings;
DROP TABLE bookings;
ALTER TABLE bookings_with_doctor RENAME TO bookings;
-- One patient a slot of a doctor; a cancelled booking gives it back
CREATE UNIQUE INDEX uq_bookings_slot ON bookings (doctor_id, date, time) WHERE status <> 'cancelled';
