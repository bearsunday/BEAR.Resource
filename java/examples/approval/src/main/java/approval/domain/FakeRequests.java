package approval.domain;

import static java.util.Comparator.comparing;

import approval.domain.FakeData.RequestRow;
import bear.mediaquery.Pages;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeRequests implements RequestQuery, RequestCommand {
    private final FakeTables tables;

    FakeRequests(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public Optional<Request> item(String requestId) {
        return Optional.ofNullable(tables.requests.get(requestId)).map(row -> new Request(
                row.requestId(), row.applicantId(), tables.nameOf(row.applicantId()),
                row.title(), row.body(), row.amount(), row.status(), row.submittedAt()));
    }

    @Override
    public Pages<MyRequest> mine(int applicantId) {
        return Pages.of(tables.requests.values().stream()
                .filter(row -> row.applicantId() == applicantId)
                .sorted(comparing(RequestRow::createdAt).reversed().thenComparing(RequestRow::requestId))
                .map(row -> new MyRequest(row.requestId(), row.title(), row.status(), row.submittedAt()))
                .toList(), 20);
    }

    @Override
    public Pages<PendingRequest> pending(int approverId) {
        return Pages.of(tables.requests.values().stream()
                .filter(row -> row.status() == RequestStatus.SUBMITTED && row.applicantId() != approverId)
                .map(row -> new PendingRequest(row.requestId(), row.title(), tables.nameOf(row.applicantId()), row.amount(),
                        Objects.requireNonNull(row.submittedAt())))
                .sorted(comparing(PendingRequest::submittedAt).thenComparing(PendingRequest::requestId))
                .toList(), 20);
    }

    @Override
    public void add(String requestId, int applicantId, String title, String body, int amount, String createdAt) {
        tables.requests.put(requestId,
                new RequestRow(requestId, applicantId, title, body, amount, RequestStatus.DRAFT, createdAt, null));
    }

    @Override
    public int update(String requestId, @Nullable String title, @Nullable String body, @Nullable Integer amount) {
        return change(requestId, FakeRequests::isEditable, row -> new RequestRow(
                requestId, row.applicantId(),
                title == null ? row.title() : title,
                body == null ? row.body() : body,
                amount == null ? row.amount() : amount,
                row.status(), row.createdAt(), row.submittedAt()));
    }

    @Override
    public int delete(String requestId) {
        var row = tables.requests.get(requestId);
        if (row == null || row.status() != RequestStatus.DRAFT) {
            return 0;
        }

        tables.attachments.values().removeIf(file -> file.requestId().equals(requestId));
        tables.requests.remove(requestId);

        return 1;
    }

    @Override
    public int submit(String requestId, String submittedAt) {
        return change(requestId, FakeRequests::isEditable, row -> moved(row, RequestStatus.SUBMITTED, submittedAt));
    }

    @Override
    public int withdraw(String requestId) {
        return change(requestId,
                row -> row.status() == RequestStatus.SUBMITTED || row.status() == RequestStatus.RETURNED,
                row -> moved(row, RequestStatus.WITHDRAWN, row.submittedAt()));
    }

    @Override
    public int decide(String requestId, RequestStatus status, String submittedAt, int approverId) {
        return change(requestId,
                row -> row.status() == RequestStatus.SUBMITTED
                        && submittedAt.equals(row.submittedAt())
                        && row.applicantId() != approverId,
                row -> moved(row, status, row.submittedAt()));
    }

    private int change(String requestId, Predicate<RequestRow> condition, UnaryOperator<RequestRow> change) {
        var row = tables.requests.get(requestId);
        if (row == null || !condition.test(row)) {
            return 0;
        }

        tables.requests.put(requestId, change.apply(row));

        return 1;
    }

    private static boolean isEditable(RequestRow row) {
        return row.status() == RequestStatus.DRAFT || row.status() == RequestStatus.RETURNED;
    }

    private static RequestRow moved(RequestRow row, RequestStatus status, @Nullable String submittedAt) {
        return new RequestRow(
                row.requestId(), row.applicantId(), row.title(), row.body(), row.amount(), status, row.createdAt(), submittedAt);
    }
}
