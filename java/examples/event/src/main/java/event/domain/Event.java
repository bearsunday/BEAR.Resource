package event.domain;

import java.time.Instant;

/** @param taken how many applications the event has */
public record Event(
        String eventId,
        String title,
        Instant startsAt,
        Instant endsAt,
        String place,
        String description,
        int capacity,
        int taken,
        EventStatus status) {
    public Availability availability(Instant now) {
        return Availability.of(status, startsAt, taken, capacity, now);
    }

    public int remainingSeats() {
        return capacity - taken;
    }

    public boolean isDraft() {
        return status == EventStatus.DRAFT;
    }

    public boolean hasStarted(Instant now) {
        return !startsAt.isAfter(now);
    }
}
