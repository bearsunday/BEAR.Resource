INSERT INTO requests (id, applicant_id, title, body, amount, status, created_at, submitted_at)
VALUES (:requestId, :applicantId, :title, :body, :amount, 'draft', :createdAt, NULL);
