SELECT r.id, r.applicant_id, r.title, r.body, r.amount, r.status, u.name, r.submitted_at
  FROM requests r
  JOIN users u ON u.id = r.applicant_id
 WHERE r.id = :requestId;
