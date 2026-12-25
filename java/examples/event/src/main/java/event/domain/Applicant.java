package event.domain;

/** Personal information: only for the organizers. */
public record Applicant(String attendeeName, String email, String appliedAt) {
    /** Keeps the person out of a log. */
    @Override
    public String toString() {
        return "Applicant[appliedAt=" + appliedAt + "]";
    }
}
