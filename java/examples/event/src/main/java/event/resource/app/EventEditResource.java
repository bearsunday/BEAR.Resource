package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.Event;
import event.domain.EventCommand;
import event.domain.EventQuery;
import event.domain.EventStatus;
import event.security.OrganizerOnly;
import java.time.Clock;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/event-edit")
class EventEditResource {
    private final EventQuery events;
    private final EventCommand command;
    private final Clock clock;

    EventEditResource(EventQuery events, EventCommand command, Clock clock) {
        this.events = events;
        this.command = command;
        this.clock = clock;
    }

    /**
     * A null field was not sent and keeps its value; an empty one is refused by the schema, for which the times stay
     * texts. The transaction keeps the other half of the time as it was read.
     */
    @OrganizerOnly
    @Transactional
    @JsonSchema(params = "event_update.json")
    Resource<Void> onPut(
            String eventId,
            @Nullable String title,
            @Nullable String startsAt,
            @Nullable String endsAt,
            @Nullable String place,
            NewCapacity capacity,
            @Nullable String description) {
        var found = events.item(eventId);
        if (found.isEmpty()) {
            return Problems.eventNotFound(eventId);
        }

        var event = found.get();
        var starts = startsAt == null ? null : Instant.parse(startsAt);
        var ends = endsAt == null ? null : Instant.parse(endsAt);
        var problem = Schedule.problem(starts == null ? event.startsAt() : starts, ends == null ? event.endsAt() : ends);
        if (problem.isPresent()) {
            return Problems.badInput(problem.get());
        }

        var now = clock.instant();
        if (command.update(eventId, title, starts, ends, place, description, capacity.number(), now) == 0) {
            return events.item(eventId)
                    .map(current -> refused(current, now, capacity.number()))
                    .orElseGet(() -> Problems.eventNotFound(eventId));
        }

        return Resource.seeOther("/organizer-event?eventId=" + eventId);
    }

    private static Resource<Void> refused(Event event, Instant now, @Nullable Integer capacity) {
        if (event.status() == EventStatus.CANCELLED || event.hasStarted(now)) {
            return Problems.notInThisState(event, now, "直せません");
        }

        return capacity != null && capacity < event.taken()
                ? Problems.belowTheApplications(event)
                : Problems.because(event, "公開したあとは、日時を変えられません");
    }
}
