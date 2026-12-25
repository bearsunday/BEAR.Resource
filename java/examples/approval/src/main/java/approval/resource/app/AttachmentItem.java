package approval.resource.app;

import approval.domain.Attachment;
import java.util.List;

/** An attached file as a request shows it. */
record AttachmentItem(String attachmentId, String fileName, String mediaType, int size) {
    static List<AttachmentItem> of(List<Attachment> attachments) {
        return attachments.stream()
                .map(file -> new AttachmentItem(file.attachmentId(), file.fileName(), file.mediaType(), file.size()))
                .toList();
    }
}
