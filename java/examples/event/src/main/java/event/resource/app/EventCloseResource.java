package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.EventCommand;
import event.domain.EventQuery;
import event.domain.EventStatus;
import event.security.OrganizerOnly;
import java.time.Clock;

@ResourceUri("app://self/event-close")
class EventCloseResource {
    private final EventQuery events;
    private final EventCommand command;
    private final Clock clock;

    EventCloseResource(EventQuery events, EventCommand command, Clock clock) {
        this.events = events;
        this.command = command;
        this.clock = clock;
    }

    @OrganizerOnly
    @JsonSchema(params = "event_id.json")
    Resource<Void> onPut(String eventId) {
        var now = clock.instant();
        if (command.close(eventId, now) == 0) {
            var event = events.item(eventId);
            if (event.isEmpty()) {
                return Problems.eventNotFound(eventId);
            }

            if (event.get().status() != EventStatus.CLOSED) {
                return Problems.notInThisState(event.get(), now, "締め切れません");
            }
        }

        return Resource.seeOther("/organizer-event?eventId=" + eventId);
    }
}
