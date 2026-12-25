SELECT id, title, body, posted_at
  FROM notices
 ORDER BY posted_at DESC, id
 LIMIT :limit
