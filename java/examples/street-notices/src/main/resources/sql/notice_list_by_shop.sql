SELECT n.id, n.title, n.body, n.posted_at
  FROM notices n
  JOIN notice_shops ns ON ns.notice_id = n.id
 WHERE ns.shop_id = :shopId
 ORDER BY n.posted_at DESC, n.id
