package todo.resource.app;

import static bear.resource.Method.DELETE;
import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import todo.domain.Todo;
import todo.domain.TodoCommand;
import todo.domain.TodoQuery;

@ResourceUri("app://self/todo")
class TodoResource {
    private final TodoQuery todos;
    private final TodoCommand command;

    TodoResource(TodoQuery todos, TodoCommand command) {
        this.todos = todos;
        this.command = command;
    }

    @Link(rel = "goTodoList", href = "app://self/todos{?listId}")
    @Link(rel = "doUpdateTodo", href = "app://self/todo{?todoId}", method = PUT)
    @Link(rel = "doCompleteTodo", href = "app://self/todo-complete{?todoId}", method = PUT)
    @Link(rel = "doReopenTodo", href = "app://self/todo-reopen{?todoId}", method = PUT)
    @Link(rel = "doDeleteTodo", href = "app://self/todo{?todoId}", method = DELETE)
    @JsonSchema("todo.json")
    Resource<Todo> onGet(String todoId) {
        return todos.item(todoId).map(Resource::ok).orElseGet(() -> Problems.todoNotFound(todoId));
    }

    @JsonSchema(params = "todo_update.json")
    Resource<Void> onPut(TodoUpdateInput input) {
        var todo = todos.item(input.todoId()).map(input::applyTo);
        if (todo.isEmpty()) {
            return Problems.todoNotFound(input.todoId());
        }

        command.update(input.todoId(), todo.get().title(), todo.get().note(), todo.get().dueDate(), todo.get().priority());

        return Resource.seeOther("/todo?todoId=" + input.todoId());
    }

    Resource<Void> onDelete(String todoId) {
        var todo = todos.item(todoId);
        if (todo.isEmpty()) {
            return Problems.todoNotFound(todoId);
        }

        command.delete(todoId);

        return Resource.seeOther("/todos?listId=" + todo.get().listId());
    }
}
