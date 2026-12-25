package approval.domain;

/** An attached file without its content. */
public record Attachment(String attachmentId, String requestId, String fileName, String mediaType, int size) {
}
