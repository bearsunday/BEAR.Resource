UPDATE requests
   SET title = COALESCE(:title, title),
       body = COALESCE(:body, body),
       amount = COALESCE(:amount, amount)
 WHERE id = :requestId
   AND status IN ('draft', 'returned');
