package approval.domain;

import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Makes the tables and fills an empty database. */
@Component
@Profile("!fake")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final FakeData data;
    private final AttachmentCommand attachments;
    private final DecisionCommand decisions;
    private final TransactionTemplate transaction;

    SqlSampleData(
            JdbcClient jdbc, FakeData data, AttachmentCommand attachments, DecisionCommand decisions, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.data = data;
        this.attachments = attachments;
        this.decisions = decisions;
        this.transaction = transaction;
        for (var statement : FakeData.text("schema.sql").split(";")) {
            if (!statement.isBlank()) {
                jdbc.sql(statement).update();
            }
        }

        if (jdbc.sql("SELECT COUNT(*) FROM users").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        transaction.executeWithoutResult(status -> fill());
    }

    @Override
    public List<Person> people() {
        return data.people();
    }

    private void fill() {
        for (var table : List.of("decisions", "attachments", "requests", "users")) {
            jdbc.sql("DELETE FROM " + table).update();
        }

        for (var user : data.users()) {
            jdbc.sql("INSERT INTO users (id, name, is_approver, email, provider, subject) VALUES (?, ?, ?, ?, ?, ?)")
                    .params(user.id(), user.name(), user.isApprover() ? 1 : 0, user.email(), user.provider(), user.subject())
                    .update();
        }

        for (var request : data.requests()) {
            jdbc.sql("""
                    INSERT INTO requests (id, applicant_id, title, body, amount, status, created_at, submitted_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)""")
                    .params(request.requestId(), request.applicantId(), request.title(), request.body(), request.amount(),
                            request.status().name().toLowerCase(Locale.ROOT), request.createdAt(), request.submittedAt())
                    .update();
        }

        for (var file : data.attachments()) {
            attachments.add(file.attachmentId(), file.requestId(), file.fileName(), file.mediaType(), file.size(), file.content());
        }

        for (var decision : data.decisions()) {
            decisions.add(decision.decisionId(), decision.requestId(), decision.approverId(), decision.decision(),
                    decision.comment(), decision.decidedAt());
        }
    }
}
