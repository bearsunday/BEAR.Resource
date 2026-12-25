SELECT r.id AS requestId, r.title, u.name AS applicantName, r.amount, r.submitted_at AS submittedAt
  FROM requests r
  JOIN users u ON u.id = r.applicant_id
 WHERE r.status = 'submitted'
   AND r.applicant_id <> :approverId
 ORDER BY r.submitted_at, r.id;
