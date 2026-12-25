SELECT d.id, d.request_id, u.name, d.decision, d.comment, d.decided_at
  FROM decisions d
  JOIN users u ON u.id = d.approver_id
 WHERE d.request_id = :requestId
 ORDER BY d.decided_at DESC, d.rowid DESC
 LIMIT 1;
