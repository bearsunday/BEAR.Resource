package approval.domain;

/** A line of the approval inbox. */
public record PendingRequest(String requestId, String title, String applicantName, int amount, String submittedAt) {
}
