package event.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/application-cancel")
class ApplicationCancelPage {
    private final ResourceClient client;

    ApplicationCancelPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String token) {
        return Answer.to(client, Method.DELETE, "app://self/application-cancel", Answer.form("token", token));
    }
}
