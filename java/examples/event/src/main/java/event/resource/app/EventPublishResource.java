package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.EventCommand;
import event.domain.EventQuery;
import event.domain.EventStatus;
import event.security.OrganizerOnly;
import java.time.Clock;
import java.time.ZoneId;

@ResourceUri("app://self/event-publish")
class EventPublishResource {
    private static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo");
    private final EventQuery events;
    private final EventCommand command;
    private final Clock clock;

    EventPublishResource(EventQuery events, EventCommand command, Clock clock) {
        this.events = events;
        this.command = command;
        this.clock = clock;
    }

    @OrganizerOnly
    @JsonSchema(params = "event_id.json")
    Resource<Void> onPut(String eventId) {
        var now = clock.instant();
        var oneYearLater = now.atZone(JAPAN).plusYears(1).toInstant();
        if (command.publish(eventId, now, oneYearLater) == 0) {
            var event = events.item(eventId);
            if (event.isEmpty()) {
                return Problems.eventNotFound(eventId);
            }

            if (event.get().isDraft() && event.get().startsAt().isAfter(oneYearLater)) {
                return Problems.because(event.get(), "始まる日時が 1 年より先なので公開できません");
            }

            if (event.get().status() != EventStatus.PUBLISHED) {
                return Problems.notInThisState(event.get(), now, "公開できません");
            }
        }

        return Resource.seeOther("/organizer-event?eventId=" + eventId);
    }
}
