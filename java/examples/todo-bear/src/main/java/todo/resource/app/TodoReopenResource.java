package todo.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import todo.domain.TodoCommand;
import todo.domain.TodoQuery;

@ResourceUri("app://self/todo-reopen")
class TodoReopenResource {
    private final TodoQuery todos;
    private final TodoCommand command;

    TodoReopenResource(TodoQuery todos, TodoCommand command) {
        this.todos = todos;
        this.command = command;
    }

    Resource<Void> onPut(String todoId) {
        if (todos.item(todoId).isEmpty()) {
            return Problems.todoNotFound(todoId);
        }

        command.reopen(todoId);

        return Resource.seeOther("/todo?todoId=" + todoId);
    }
}
