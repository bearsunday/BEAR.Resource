-- The times of an event are stored as yyyy-MM-dd HH:mm:ss, those of a record as yyyy-MM-ddTHH:mm:ss.SSSSSSZ and both in UTC.
CREATE TABLE IF NOT EXISTS organizers (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(50) NOT NULL,
    email VARCHAR(255) NOT NULL,
    provider VARCHAR(50),
    subject VARCHAR(255)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_organizers_email ON organizers (email);
CREATE UNIQUE INDEX IF NOT EXISTS uq_organizers_identity ON organizers (provider, subject);
CREATE TABLE IF NOT EXISTS events (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    title VARCHAR(60) NOT NULL,
    starts_at VARCHAR(19) NOT NULL,
    ends_at VARCHAR(19) NOT NULL,
    place VARCHAR(100) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    capacity INTEGER NOT NULL,
    taken INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(9) NOT NULL DEFAULT 'draft',
    created_at VARCHAR(27) NOT NULL,
    CONSTRAINT ck_events_capacity CHECK (capacity BETWEEN 1 AND 500),
    CONSTRAINT ck_events_taken CHECK (taken BETWEEN 0 AND capacity),
    CONSTRAINT ck_events_time CHECK (ends_at > starts_at),
    CONSTRAINT ck_events_status CHECK (status IN ('draft', 'published', 'closed', 'cancelled'))
);
CREATE INDEX IF NOT EXISTS idx_events_starts_at ON events (starts_at);
CREATE TABLE IF NOT EXISTS applications (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL,
    attendee_name VARCHAR(50) NOT NULL,
    email VARCHAR(254) NOT NULL,
    applied_at VARCHAR(27) NOT NULL,
    CONSTRAINT fk_applications_event FOREIGN KEY (event_id) REFERENCES events (id)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_applications_event_email ON applications (event_id, email);
