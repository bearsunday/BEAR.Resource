package event.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/** What an attendee sees of an event. It is never stored: the clock alone can change it. */
public enum Availability {
    @JsonProperty("open") OPEN,
    @JsonProperty("full") FULL,
    @JsonProperty("closed") CLOSED,
    @JsonProperty("started") STARTED,
    @JsonProperty("cancelled") CANCELLED;

    /** The first that applies: cancelled, started, closed, full, open. */
    static Availability of(EventStatus status, Instant startsAt, int taken, int capacity, Instant now) {
        if (status == EventStatus.CANCELLED) {
            return CANCELLED;
        }

        if (!startsAt.isAfter(now)) {
            return STARTED;
        }

        if (status != EventStatus.PUBLISHED) {
            return CLOSED;
        }

        return taken >= capacity ? FULL : OPEN;
    }
}
