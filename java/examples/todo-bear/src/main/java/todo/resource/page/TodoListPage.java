package todo.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/todos")
class TodoListPage {
    private final ResourceClient client;

    TodoListPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/todos{?listId,done,page}")
    Resource<Void> onGet(int listId, @Nullable Boolean done, @Default("1") int page) {
        return Resource.empty();
    }

    Resource<Object> onPost(
            int listId,
            String title,
            @Default("") String note,
            @Default("") String dueDate,
            @Default("normal") String priority) {
        return Answer.of(client.request(Method.POST, "app://self/todos",
                Map.of("listId", listId, "title", title, "note", note, "dueDate", dueDate, "priority", priority)));
    }
}
