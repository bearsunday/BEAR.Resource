INSERT INTO sales (sale_date, receipt_number, receipt_line_number, product_name, quantity, amount, import_id, row_number)
VALUES (:saleDate, :receiptNumber, :receiptLineNumber, :productName, :quantity, :amount, :importId, :rowNumber)
ON CONFLICT (sale_date, receipt_number, receipt_line_number) DO NOTHING;
