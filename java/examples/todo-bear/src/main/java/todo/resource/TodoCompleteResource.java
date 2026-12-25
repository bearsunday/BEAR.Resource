package todo.resource;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import java.util.Map;
import todo.domain.Todos;

@ResourceUri("app://self/todo-complete")
class TodoCompleteResource {
    private final Todos todos;
    private final Clock clock;

    TodoCompleteResource(Todos todos, Clock clock) {
        this.todos = todos;
        this.clock = clock;
    }

    Resource<Void> onPut(String todoId) {
        if (todos.todo(todoId).isEmpty()) {
            return Resource.notFound(Map.of("message", "Todo not found", "todoId", todoId));
        }

        todos.complete(todoId, clock.instant());

        return Resource.seeOther("/todo?todoId=" + todoId);
    }
}
