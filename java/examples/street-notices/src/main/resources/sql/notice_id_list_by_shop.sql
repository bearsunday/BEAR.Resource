SELECT notice_id AS noticeId
  FROM notice_shops
 WHERE shop_id = :shopId
 ORDER BY notice_id
