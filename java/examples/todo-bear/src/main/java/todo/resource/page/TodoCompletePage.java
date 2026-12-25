package todo.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/todo-complete")
class TodoCompletePage {
    private final ResourceClient client;

    TodoCompletePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String todoId) {
        return Answer.of(client.request(Method.PUT, "app://self/todo-complete", Map.of("todoId", todoId)));
    }
}
