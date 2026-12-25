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

    /** A null field was not sent and keeps its value. The transaction keeps the other half of the time as it was read. */
    @OrganizerOnly
    @Transactional
    @JsonSchema(params = "event_update.json")
    Resource<Void> onPut(
            String eventId,
            @Nullable String title,
            @Nullable Instant startsAt,
            @Nullable Instant endsAt,
            @Nullable String place,
            @Nullable Integer capacity,
            @Nullable String description) {
        var found = events.item(eventId);
        if (found.isEmpty()) {
            return Problems.eventNotFound(eventId);
        }

        var event = found.get();
        var problem = Schedule.problem(startsAt == null ? event.startsAt() : startsAt, endsAt == null ? event.endsAt() : endsAt);
        if (problem.isPresent()) {
            return Problems.badInput(problem.get());
        }

        var now = clock.instant();
        if (command.update(eventId, title, startsAt, endsAt, place, description, capacity, now) == 0) {
            return events.item(eventId)
                    .map(current -> refused(current, now, capacity))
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
