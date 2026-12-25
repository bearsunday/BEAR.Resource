package approval.domain;

import bear.mediaquery.DbQuery;

public interface AttachmentCommand {
    @DbQuery("attachment_add")
    void add(String attachmentId, String requestId, String fileName, String mediaType, int size, byte[] content);
}
