SELECT id AS attachmentId, request_id AS requestId, file_name AS fileName, media_type AS mediaType, size
  FROM attachments
 WHERE request_id = :requestId
 ORDER BY rowid;
