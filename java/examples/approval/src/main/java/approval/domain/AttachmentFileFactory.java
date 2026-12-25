package approval.domain;

import bear.mediaquery.RowFactory;

final class AttachmentFileFactory implements RowFactory<AttachmentFileFactory.Row, AttachmentFile> {
    record Row(String id, String requestId, String fileName, String mediaType, byte[] content) {
    }

    @Override
    public AttachmentFile create(Row row) {
        return new AttachmentFile(row.id(), row.requestId(), row.fileName(), row.mediaType(), row.content());
    }
}
