-- Patients and the reception sign in. Whose a booking until then is, nobody knows, so only the reception sees it
CREATE TABLE users (
    id INTEGER PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    role VARCHAR(9) NOT NULL,
    CONSTRAINT ck_users_role CHECK (role IN ('patient', 'reception'))
);
ALTER TABLE bookings ADD COLUMN patient_id INTEGER REFERENCES users (id);
CREATE INDEX idx_bookings_patient ON bookings (patient_id);
