SELECT id AS requestId, title, status, submitted_at AS submittedAt
  FROM requests
 WHERE applicant_id = :applicantId
 ORDER BY created_at DESC, id;
