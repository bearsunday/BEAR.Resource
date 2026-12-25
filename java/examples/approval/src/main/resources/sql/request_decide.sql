UPDATE requests
   SET status = :status
 WHERE id = :requestId
   AND status = 'submitted'
   AND submitted_at = :submittedAt
   AND applicant_id <> :approverId;
