package todo.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/list-delete")
class ListDeletePage {
    private final ResourceClient client;

    ListDeletePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(int listId) {
        return Answer.of(client.request(Method.DELETE, "app://self/todos", Map.of("listId", listId)));
    }
}
