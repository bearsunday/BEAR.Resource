package event.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/event-edit")
class EventEditPage {
    private final ResourceClient client;

    EventEditPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(
            @Nullable String eventId,
            @Nullable String title,
            @Nullable String startsAt,
            @Nullable String endsAt,
            @Nullable String place,
            @Nullable String capacity,
            @Nullable String description) {
        return Answer.to(client, Method.PUT, "app://self/event-edit", Answer.form(
                "eventId", eventId,
                "title", title, "startsAt", JapanInput.toUtc(startsAt), "endsAt", JapanInput.toUtc(endsAt),
                "place", place, "capacity", capacity, "description", description));
    }
}
