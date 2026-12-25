package approval.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What an approver decided. */
public enum Verdict {
    @JsonProperty("approved") APPROVED(RequestStatus.APPROVED),
    @JsonProperty("rejected") REJECTED(RequestStatus.REJECTED),
    @JsonProperty("returned") RETURNED(RequestStatus.RETURNED);

    private final RequestStatus status;

    Verdict(RequestStatus status) {
        this.status = status;
    }

    /** The state the decision moves the request to. */
    public RequestStatus status() {
        return status;
    }
}
