package event.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/event-publish")
class EventPublishPage {
    private final ResourceClient client;

    EventPublishPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String eventId) {
        return Answer.to(client, Method.PUT, "app://self/event-publish", Answer.form("eventId", eventId));
    }
}
