SELECT id, request_id, file_name, media_type, content
  FROM attachments
 WHERE id = :attachmentId;
