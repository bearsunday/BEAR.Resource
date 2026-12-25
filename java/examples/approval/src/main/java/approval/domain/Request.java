package approval.domain;

import org.jspecify.annotations.Nullable;

/** @param submittedAt in the form of {@link Timestamp}; also the version a decision names */
public record Request(
        String requestId,
        int applicantId,
        String applicantName,
        String title,
        String body,
        int amount,
        RequestStatus status,
        @Nullable String submittedAt) {
    public boolean isOf(User user) {
        return applicantId == user.id();
    }

    /** Whether this user may look at it as an approver. */
    public boolean awaits(User user) {
        return user.isApprover() && !isOf(user) && status == RequestStatus.SUBMITTED;
    }

    /** One's own, or one that waits for this user's decision. */
    public boolean isOpenTo(User user) {
        return isOf(user) || awaits(user);
    }
}
