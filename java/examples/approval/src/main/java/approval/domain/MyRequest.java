package approval.domain;

import org.jspecify.annotations.Nullable;

/** A line of the list of one's own requests. */
public record MyRequest(String requestId, String title, RequestStatus status, @Nullable String submittedAt) {
}
