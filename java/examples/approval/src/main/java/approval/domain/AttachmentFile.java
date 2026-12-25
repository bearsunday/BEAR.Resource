package approval.domain;

/** An attached file with its content. */
public record AttachmentFile(String attachmentId, String requestId, String fileName, String mediaType, byte[] content) {
}
