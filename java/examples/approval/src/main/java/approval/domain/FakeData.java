package approval.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** The Fake data: the memory and the database both start from it. */
@Component
class FakeData {
    private final JsonMapper json = JsonMapper.shared();

    record UserRow(
            int id, String name, boolean isApprover, String email, @Nullable String provider, @Nullable String subject) {
    }

    record RequestRow(
            String requestId,
            int applicantId,
            String title,
            String body,
            int amount,
            RequestStatus status,
            String createdAt,
            @Nullable String submittedAt) {
    }

    /** @param content Base64 in the file */
    record AttachmentRow(String attachmentId, String requestId, String fileName, String mediaType, int size, byte[] content) {
    }

    record DecisionRow(
            String decisionId, String requestId, int approverId, Verdict decision, @Nullable String comment, String decidedAt) {
    }

    List<UserRow> users() {
        return load("fake/user.jsonl", UserRow.class);
    }

    List<SampleData.Person> people() {
        return users().stream().map(user -> new SampleData.Person(user.id(), user.name(), user.isApprover(), user.email())).toList();
    }

    List<RequestRow> requests() {
        return load("fake/request.jsonl", RequestRow.class);
    }

    List<AttachmentRow> attachments() {
        return load("fake/attachment.jsonl", AttachmentRow.class);
    }

    List<DecisionRow> decisions() {
        return load("fake/decision.jsonl", DecisionRow.class);
    }

    private <T> List<T> load(String path, Class<T> type) {
        return text(path).lines().map(line -> json.readValue(line, type)).toList();
    }

    private static String text(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
