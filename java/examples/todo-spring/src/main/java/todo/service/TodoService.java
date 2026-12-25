package todo.service;

import bear.mediaquery.Page;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import todo.domain.ListQuery;
import todo.domain.Todo;
import todo.domain.TodoCommand;
import todo.domain.TodoList;
import todo.domain.TodoQuery;

@Service
public class TodoService {
    private final ListQuery lists;
    private final TodoQuery todos;
    private final TodoCommand command;
    private final Clock clock;

    TodoService(ListQuery lists, TodoQuery todos, TodoCommand command, Clock clock) {
        this.lists = lists;
        this.todos = todos;
        this.command = command;
        this.clock = clock;
    }

    public TodoList getList(int listId) {
        return lists.item(listId).orElseThrow(() -> new TodoNotFoundException("List not found"));
    }

    public Page<Todo> getTodos(int listId, @Nullable Boolean done, int page) {
        return todos.list(listId, done).page(page);
    }

    public Todo getTodo(String todoId) {
        return todos.item(todoId).orElseThrow(() -> new TodoNotFoundException("Todo not found"));
    }

    public void complete(String todoId) {
        getTodo(todoId);
        command.complete(todoId, clock.instant());
    }
}
