package event.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/applications")
class ApplicationsPage {
    private final ResourceClient client;

    ApplicationsPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String eventId, @Nullable String attendeeName, @Nullable String email) {
        return Answer.to(client, Method.POST, "app://self/applications", Answer.form(
                "eventId", eventId, "attendeeName", attendeeName, "email", email == null ? null : email.strip()));
    }
}
