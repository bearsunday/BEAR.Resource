SELECT ns.notice_id, s.id AS shop_id, s.name AS shop_name
  FROM notice_shops ns
  JOIN shops s ON s.id = ns.shop_id
 WHERE ns.notice_id IN (:noticeIds)
 ORDER BY s.id, ns.notice_id
