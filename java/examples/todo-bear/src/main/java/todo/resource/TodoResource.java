package todo.resource;

import static bear.resource.Method.PUT;

import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.Map;
import todo.domain.Todo;
import todo.domain.Todos;

@ResourceUri("app://self/todo")
class TodoResource {
    private final Todos todos;

    TodoResource(Todos todos) {
        this.todos = todos;
    }

    @Link(rel = "goTodoList", href = "app://self/todos{?listId}")
    @Link(rel = "doCompleteTodo", href = "app://self/todo-complete{?todoId}", method = PUT)
    Resource<Todo> onGet(String todoId) {
        return todos.todo(todoId)
                .map(Resource::ok)
                .orElseGet(() -> Resource.notFound(Map.of("message", "Todo not found", "todoId", todoId)));
    }
}
