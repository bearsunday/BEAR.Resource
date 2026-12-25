package todo.resource.page;

import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.HashMap;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/todo")
class TodoPage {
    private final ResourceClient client;

    TodoPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/todo{?todoId}")
    Resource<Void> onGet(String todoId) {
        return Resource.empty();
    }

    /** A field the form does not have stays null and is not sent on. */
    Resource<Object> onPost(
            String todoId, @Nullable String title, @Nullable String note, @Nullable String dueDate, @Nullable String priority) {
        var fields = new HashMap<String, @Nullable Object>();
        fields.put("todoId", todoId);
        fields.put("title", title);
        fields.put("note", note);
        fields.put("dueDate", dueDate);
        fields.put("priority", priority);

        return Answer.of(client.request(Method.PUT, "app://self/todo", fields));
    }
}
