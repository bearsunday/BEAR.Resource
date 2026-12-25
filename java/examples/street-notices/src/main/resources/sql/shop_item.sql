SELECT id AS shop_id, name AS shop_name, intro AS shop_intro
  FROM shops
 WHERE id = :shopId
