package todo.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/todo-delete")
class TodoDeletePage {
    private final ResourceClient client;

    TodoDeletePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String todoId) {
        return Answer.of(client.request(Method.DELETE, "app://self/todo", Map.of("todoId", todoId)));
    }
}
