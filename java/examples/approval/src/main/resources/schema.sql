-- Times are stored as yyyy-MM-ddTHH:mm:ss.SSSSSSZ text in UTC, so that ORDER BY and = on them follow time order.
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(50) NOT NULL,
    is_approver SMALLINT NOT NULL DEFAULT 0,
    email VARCHAR(255) NOT NULL,
    provider VARCHAR(50),
    subject VARCHAR(255)
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email ON users (email);
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_identity ON users (provider, subject);
CREATE TABLE IF NOT EXISTS requests (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    applicant_id INTEGER NOT NULL,
    title VARCHAR(50) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    amount INTEGER NOT NULL,
    status VARCHAR(9) NOT NULL,
    created_at VARCHAR(27) NOT NULL,
    submitted_at VARCHAR(27),
    CONSTRAINT fk_requests_applicant FOREIGN KEY (applicant_id) REFERENCES users (id)
);
CREATE INDEX IF NOT EXISTS idx_requests_mine ON requests (applicant_id, created_at);
CREATE INDEX IF NOT EXISTS idx_requests_pending ON requests (status, submitted_at);
CREATE TABLE IF NOT EXISTS attachments (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    request_id VARCHAR(36) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    media_type VARCHAR(50) NOT NULL,
    size INTEGER NOT NULL,
    content BLOB NOT NULL,
    CONSTRAINT fk_attachments_request FOREIGN KEY (request_id) REFERENCES requests (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_attachments_request ON attachments (request_id);
CREATE TABLE IF NOT EXISTS decisions (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    request_id VARCHAR(36) NOT NULL,
    approver_id INTEGER NOT NULL,
    decision VARCHAR(9) NOT NULL,
    comment VARCHAR(500),
    decided_at VARCHAR(27) NOT NULL,
    CONSTRAINT fk_decisions_request FOREIGN KEY (request_id) REFERENCES requests (id),
    CONSTRAINT fk_decisions_approver FOREIGN KEY (approver_id) REFERENCES users (id)
);
CREATE INDEX IF NOT EXISTS idx_decisions_request ON decisions (request_id, decided_at);
