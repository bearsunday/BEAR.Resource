package event.domain;

import java.time.Instant;

/** An application together with its event. Personal information: only for who has the link. */
public record Application(
        String applicationId,
        String eventId,
        String attendeeName,
        String email,
        String appliedAt,
        String title,
        Instant startsAt,
        Instant endsAt,
        String place,
        int capacity,
        int taken,
        EventStatus status) {
    public Availability availability(Instant now) {
        return Availability.of(status, startsAt, taken, capacity, now);
    }

    /** Keeps the person out of a log. */
    @Override
    public String toString() {
        return "Application[eventId=" + eventId + "]";
    }
}
