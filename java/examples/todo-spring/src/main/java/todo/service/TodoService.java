package todo.service;

import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import todo.domain.Page;
import todo.domain.Todo;
import todo.domain.TodoList;
import todo.domain.Todos;

@Service
public class TodoService {
    private static final int PAGE_SIZE = 20;

    private final Todos todos;
    private final Clock clock;

    TodoService(Todos todos, Clock clock) {
        this.todos = todos;
        this.clock = clock;
    }

    public TodoList getList(int listId) {
        return todos.list(listId).orElseThrow(() -> new TodoNotFoundException("List not found"));
    }

    public Page<Todo> getTodos(int listId, @Nullable Boolean done, int page) {
        return todos.page(listId, done, page, PAGE_SIZE);
    }

    public Todo getTodo(String todoId) {
        return todos.todo(todoId).orElseThrow(() -> new TodoNotFoundException("Todo not found"));
    }

    public void complete(String todoId) {
        getTodo(todoId);
        todos.complete(todoId, clock.instant());
    }
}
