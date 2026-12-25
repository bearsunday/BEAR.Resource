package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.Availability;
import event.domain.EventQuery;
import event.security.OpenToAll;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

@ResourceUri("app://self/events")
class EventListResource {
    record EventList(List<UpcomingEvent> events) {
    }

    record UpcomingEvent(String eventId, String title, Instant startsAt, String place, Availability availability) {
    }

    private final EventQuery events;
    private final Clock clock;

    EventListResource(EventQuery events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    @OpenToAll
    @Link(rel = "goEvent", href = "app://self/event{?eventId}")
    @JsonSchema("eventList.json")
    Resource<EventList> onGet() {
        var now = clock.instant();

        return Resource.ok(new EventList(events.upcoming(now).stream()
                .map(event -> new UpcomingEvent(event.eventId(), event.title(), event.startsAt(), event.place(), event.availability(now)))
                .toList()));
    }
}
