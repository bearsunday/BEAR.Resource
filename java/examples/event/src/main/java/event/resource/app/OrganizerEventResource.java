package event.resource.app;

import static bear.resource.Method.DELETE;
import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.EventQuery;
import event.domain.EventStatus;
import event.security.OrganizerOnly;
import java.time.Instant;

/** An event as the organizers see it, in any status. */
@ResourceUri("app://self/organizer-event")
class OrganizerEventResource {
    record OrganizerEvent(
            String eventId,
            String title,
            Instant startsAt,
            Instant endsAt,
            String place,
            String description,
            int capacity,
            int remainingSeats,
            EventStatus status,
            int applicationCount) {
    }

    private final EventQuery events;

    OrganizerEventResource(EventQuery events) {
        this.events = events;
    }

    @OrganizerOnly
    @Link(rel = "doUpdateEvent", href = "app://self/event-edit{?eventId}", method = PUT)
    @Link(rel = "doDeleteEvent", href = "app://self/event-discard{?eventId}", method = DELETE)
    @Link(rel = "doPublishEvent", href = "app://self/event-publish{?eventId}", method = PUT)
    @Link(rel = "doCloseEvent", href = "app://self/event-close{?eventId}", method = PUT)
    @Link(rel = "doCancelEvent", href = "app://self/event-cancel{?eventId}", method = PUT)
    @Link(rel = "goApplicantList", href = "app://self/applicants{?eventId}")
    @Link(rel = "goOrganizerEventList", href = "app://self/organizer-events")
    @JsonSchema(value = "organizerEvent.json", params = "event_id.json")
    Resource<OrganizerEvent> onGet(String eventId) {
        return events.item(eventId)
                .map(event -> Resource.ok(new OrganizerEvent(
                        event.eventId(), event.title(), event.startsAt(), event.endsAt(), event.place(), event.description(),
                        event.capacity(), event.remainingSeats(), event.status(), event.taken())))
                .orElseGet(() -> Problems.eventNotFound(eventId));
    }
}
