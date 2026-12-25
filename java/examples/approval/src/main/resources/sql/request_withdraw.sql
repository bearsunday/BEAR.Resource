UPDATE requests
   SET status = 'withdrawn'
 WHERE id = :requestId
   AND status IN ('submitted', 'returned');
