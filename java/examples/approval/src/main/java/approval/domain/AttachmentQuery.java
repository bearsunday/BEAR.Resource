package approval.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface AttachmentQuery {
    /** In the order they were attached. */
    @DbQuery("attachment_list")
    List<Attachment> list(String requestId);

    @DbQuery(value = "attachment_item", factory = AttachmentFileFactory.class)
    Optional<AttachmentFile> item(String attachmentId);
}
