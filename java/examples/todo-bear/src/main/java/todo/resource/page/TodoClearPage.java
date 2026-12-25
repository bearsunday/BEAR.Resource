package todo.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/todo-clear")
class TodoClearPage {
    private final ResourceClient client;

    TodoClearPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(int listId) {
        return Answer.of(client.request(Method.DELETE, "app://self/todo-clear", Map.of("listId", listId)));
    }
}
