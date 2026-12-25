package todo.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/list-rename")
class ListRenamePage {
    private final ResourceClient client;

    ListRenamePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(int listId, String listName) {
        return Answer.of(client.request(Method.PUT, "app://self/list-rename", Map.of("listId", listId, "listName", listName)));
    }
}
