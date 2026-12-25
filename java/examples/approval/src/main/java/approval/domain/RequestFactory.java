package approval.domain;

import bear.mediaquery.RowFactory;
import org.jspecify.annotations.Nullable;

final class RequestFactory implements RowFactory<RequestFactory.Row, Request> {
    /** @param name of the applicant */
    record Row(
            String id,
            int applicantId,
            String title,
            String body,
            int amount,
            RequestStatus status,
            String name,
            @Nullable String submittedAt) {
    }

    @Override
    public Request create(Row row) {
        return new Request(
                row.id(), row.applicantId(), row.name(), row.title(), row.body(), row.amount(), row.status(), row.submittedAt());
    }
}
