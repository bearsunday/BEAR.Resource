package todo.resource.page;

import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/lists")
class ListsPage {
    private final ResourceClient client;

    ListsPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/lists")
    Resource<Void> onGet() {
        return Resource.empty();
    }

    Resource<Object> onPost(String listName) {
        return Answer.of(client.request(Method.POST, "app://self/lists", Map.of("listName", listName)));
    }
}
