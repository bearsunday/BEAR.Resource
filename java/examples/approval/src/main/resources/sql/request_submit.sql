UPDATE requests
   SET status = 'submitted',
       submitted_at = :submittedAt
 WHERE id = :requestId
   AND status IN ('draft', 'returned');
