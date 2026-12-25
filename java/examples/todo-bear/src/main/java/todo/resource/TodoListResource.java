package todo.resource;

import static bear.resource.Method.PUT;

import bear.resource.Default;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import todo.domain.Priority;
import todo.domain.Todo;
import todo.domain.Todos;

@ResourceUri("app://self/todos")
class TodoListResource {
    private static final int PAGE_SIZE = 20;

    record TodoListBody(int listId, String listName, int page, int lastPage, List<Item> todos) {
    }

    record Item(String todoId, String title, @Nullable LocalDate dueDate, Priority priority, boolean done) {
        static Item of(Todo todo) {
            return new Item(todo.todoId(), todo.title(), todo.dueDate(), todo.priority(), todo.done());
        }
    }

    private final Todos todos;

    TodoListResource(Todos todos) {
        this.todos = todos;
    }

    @Link(rel = "goTodoList", href = "app://self/todos{?listId}")
    @Link(rel = "goTodo", href = "app://self/todo{?todoId}")
    @Link(rel = "doCompleteTodo", href = "app://self/todo-complete{?todoId}", method = PUT)
    Resource<TodoListBody> onGet(int listId, @Nullable Boolean done, @Default("1") int page) {
        var list = todos.list(listId);
        if (list.isEmpty()) {
            return Resource.notFound(Map.of("message", "List not found", "listId", listId));
        }

        var found = todos.page(listId, done, page, PAGE_SIZE);

        return Resource.ok(new TodoListBody(
                listId, list.get().listName(), found.number(), found.last(), found.items().stream().map(Item::of).toList()));
    }
}
