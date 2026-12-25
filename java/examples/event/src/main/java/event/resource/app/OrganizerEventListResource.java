package event.resource.app;

import static bear.resource.Method.POST;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.EventCommand;
import event.domain.EventQuery;
import event.domain.EventStatus;
import event.domain.IdGenerator;
import event.domain.Timestamp;
import event.security.OrganizerOnly;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

@ResourceUri("app://self/organizer-events")
class OrganizerEventListResource {
    record OrganizerEventList(int page, int lastPage, List<ListedEvent> events) {
    }

    record ListedEvent(String eventId, String title, Instant startsAt, EventStatus status, int applicationCount) {
    }

    record EventRef(String eventId) {
    }

    private final EventQuery events;
    private final EventCommand command;
    private final IdGenerator ids;
    private final Clock clock;

    OrganizerEventListResource(EventQuery events, EventCommand command, IdGenerator ids, Clock clock) {
        this.events = events;
        this.command = command;
        this.ids = ids;
        this.clock = clock;
    }

    @OrganizerOnly
    @Link(rel = "goOrganizerEvent", href = "app://self/organizer-event{?eventId}")
    @Link(rel = "doCreateEvent", href = "app://self/organizer-events", method = POST)
    @Link(rel = "goOrganizerEventList", href = "app://self/organizer-events")
    @JsonSchema("organizerEventList.json")
    Resource<OrganizerEventList> onGet(@Default("1") int page) {
        var found = events.all().page(page);

        return Resource.ok(new OrganizerEventList(found.number(), found.last(), found.items().stream()
                .map(event -> new ListedEvent(event.eventId(), event.title(), event.startsAt(), event.status(), event.taken()))
                .toList()));
    }

    @OrganizerOnly
    @JsonSchema(value = "eventRef.json", params = "event_create.json")
    Resource<EventRef> onPost(String title, Instant startsAt, Instant endsAt, String place, int capacity, String description) {
        var problem = Schedule.problem(startsAt, endsAt);
        if (problem.isPresent()) {
            return Problems.badInput(problem.get());
        }

        var eventId = ids.next();
        command.add(eventId, title, startsAt, endsAt, place, description, capacity, Timestamp.of(clock.instant()));

        return Resource.created("/organizer-event?eventId=" + eventId, new EventRef(eventId));
    }
}
