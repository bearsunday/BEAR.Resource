package event.resource.app;

import static bear.resource.Method.POST;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.Availability;
import event.domain.EventQuery;
import event.security.OpenToAll;
import java.time.Clock;
import java.time.Instant;

/** An event as the attendees see it. */
@ResourceUri("app://self/event")
class EventResource {
    record EventBody(
            String eventId,
            String title,
            Instant startsAt,
            Instant endsAt,
            String place,
            String description,
            int capacity,
            int remainingSeats,
            Availability availability) {
    }

    private final EventQuery events;
    private final Clock clock;

    EventResource(EventQuery events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    @OpenToAll
    @Link(rel = "doApplyEvent", href = "app://self/applications{?eventId}", method = POST)
    @Link(rel = "goEventList", href = "app://self/events")
    @JsonSchema(value = "event.json", params = "event_id.json")
    Resource<EventBody> onGet(String eventId) {
        return events.item(eventId)
                .filter(event -> !event.isDraft())
                .map(event -> Resource.ok(new EventBody(
                        event.eventId(), event.title(), event.startsAt(), event.endsAt(), event.place(), event.description(),
                        event.capacity(), event.remainingSeats(), event.availability(clock.instant()))))
                .orElseGet(() -> Problems.eventNotFound(eventId));
    }
}
