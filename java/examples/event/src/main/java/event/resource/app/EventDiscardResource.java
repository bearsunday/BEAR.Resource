package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.EventCommand;
import event.domain.EventQuery;
import event.security.OrganizerOnly;

@ResourceUri("app://self/event-discard")
class EventDiscardResource {
    private final EventQuery events;
    private final EventCommand command;

    EventDiscardResource(EventQuery events, EventCommand command) {
        this.events = events;
        this.command = command;
    }

    @OrganizerOnly
    @JsonSchema(params = "event_id.json")
    Resource<Void> onDelete(String eventId) {
        if (command.delete(eventId) == 0) {
            return events.item(eventId)
                    .map(event -> Problems.<Void>because(event, "捨てられるのは下書きだけです"))
                    .orElseGet(() -> Problems.eventNotFound(eventId));
        }

        return Resource.seeOther("/organizer-events");
    }
}
