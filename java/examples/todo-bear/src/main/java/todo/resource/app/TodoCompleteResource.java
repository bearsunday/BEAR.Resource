package todo.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import todo.domain.TodoCommand;
import todo.domain.TodoQuery;

@ResourceUri("app://self/todo-complete")
class TodoCompleteResource {
    private final TodoQuery todos;
    private final TodoCommand command;
    private final Clock clock;

    TodoCompleteResource(TodoQuery todos, TodoCommand command, Clock clock) {
        this.todos = todos;
        this.command = command;
        this.clock = clock;
    }

    Resource<Void> onPut(String todoId) {
        if (todos.item(todoId).isEmpty()) {
            return Problems.todoNotFound(todoId);
        }

        command.complete(todoId, clock.instant());

        return Resource.seeOther("/todo?todoId=" + todoId);
    }
}
