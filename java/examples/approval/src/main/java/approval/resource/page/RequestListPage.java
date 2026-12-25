package approval.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/requests")
class RequestListPage {
    private final ResourceClient client;

    RequestListPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/requests{?page}")
    Resource<Void> onGet(@Default("1") int page) {
        return Resource.empty();
    }

    Resource<Object> onPost(@Nullable String title, @Nullable String body, @Nullable String amount) {
        return client.request(Method.POST, "app://self/requests",
                Form.of("title", title, "body", body, "amount", amount)).forward();
    }
}
