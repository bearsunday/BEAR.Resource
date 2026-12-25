package event.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/event-discard")
class EventDiscardPage {
    private final ResourceClient client;

    EventDiscardPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String eventId) {
        return Answer.to(client, Method.DELETE, "app://self/event-discard", Answer.form("eventId", eventId));
    }
}
