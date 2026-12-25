CREATE TABLE IF NOT EXISTS imports (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    uploaded_at DATETIME NOT NULL,
    status VARCHAR(8) NOT NULL CHECK (status IN ('waiting', 'running', 'finished'))
);
CREATE INDEX IF NOT EXISTS idx_imports_uploaded ON imports (uploaded_at, id);
CREATE TABLE IF NOT EXISTS import_files (
    import_id VARCHAR(36) NOT NULL PRIMARY KEY,
    body TEXT NOT NULL
);
-- A duplicate row has no reason; a failed row keeps its text and its reason.
CREATE TABLE IF NOT EXISTS import_lines (
    import_id VARCHAR(36) NOT NULL,
    row_number INTEGER NOT NULL,
    row_text TEXT,
    fail_reason VARCHAR(100),
    PRIMARY KEY (import_id, row_number)
);
CREATE TABLE IF NOT EXISTS sales (
    sale_date DATE NOT NULL,
    receipt_number VARCHAR(100) NOT NULL,
    receipt_line_number VARCHAR(100) NOT NULL,
    product_name VARCHAR(50) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity <> 0),
    amount INTEGER NOT NULL,
    import_id VARCHAR(36) NOT NULL,
    row_number INTEGER NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_sales_line ON sales (sale_date, receipt_number, receipt_line_number);
CREATE INDEX IF NOT EXISTS idx_sales_import ON sales (import_id, row_number);
