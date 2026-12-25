DELETE FROM notice_shops WHERE notice_id = :noticeId;
DELETE FROM notices WHERE id = :noticeId;
