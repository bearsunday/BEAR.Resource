package event.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What the organizers did with an event. Whether it has started is not a status but follows from the time. */
public enum EventStatus {
    @JsonProperty("draft") DRAFT,
    @JsonProperty("published") PUBLISHED,
    @JsonProperty("closed") CLOSED,
    @JsonProperty("cancelled") CANCELLED
}
