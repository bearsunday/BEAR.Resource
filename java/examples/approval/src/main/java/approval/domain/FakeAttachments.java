package approval.domain;

import approval.domain.FakeData.AttachmentRow;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeAttachments implements AttachmentQuery, AttachmentCommand {
    private final FakeTables tables;

    FakeAttachments(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public List<Attachment> list(String requestId) {
        return tables.attachments.values().stream()
                .filter(row -> row.requestId().equals(requestId))
                .map(row -> new Attachment(row.attachmentId(), row.requestId(), row.fileName(), row.mediaType(), row.size()))
                .toList();
    }

    @Override
    public Optional<AttachmentFile> item(String attachmentId) {
        return Optional.ofNullable(tables.attachments.get(attachmentId)).map(row ->
                new AttachmentFile(row.attachmentId(), row.requestId(), row.fileName(), row.mediaType(), row.content()));
    }

    @Override
    public void add(String attachmentId, String requestId, String fileName, String mediaType, int size, byte[] content) {
        tables.attachments.put(attachmentId, new AttachmentRow(attachmentId, requestId, fileName, mediaType, size, content));
    }
}
