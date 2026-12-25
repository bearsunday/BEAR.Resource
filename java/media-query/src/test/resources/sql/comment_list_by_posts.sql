SELECT id, post_id, body FROM comments WHERE post_id IN (:postIds) ORDER BY id
