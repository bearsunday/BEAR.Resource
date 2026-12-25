package todo.resource.app;

import static bear.resource.Method.DELETE;
import static bear.resource.Method.POST;
import static bear.resource.Method.PUT;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import todo.domain.IdGenerator;
import todo.domain.ListCommand;
import todo.domain.ListQuery;
import todo.domain.Priority;
import todo.domain.Todo;
import todo.domain.TodoCommand;
import todo.domain.TodoQuery;

@ResourceUri("app://self/todos")
class TodoListResource {
    record TodoListBody(int listId, String listName, int page, int lastPage, List<Item> todos) {
    }

    record Item(String todoId, String title, @Nullable LocalDate dueDate, Priority priority, boolean done) {
        static Item of(Todo todo) {
            return new Item(todo.todoId(), todo.title(), todo.dueDate(), todo.priority(), todo.done());
        }
    }

    record TodoRef(String todoId, int listId) {
    }

    private final ListQuery lists;
    private final ListCommand listCommand;
    private final TodoQuery todos;
    private final TodoCommand todoCommand;
    private final IdGenerator ids;

    TodoListResource(ListQuery lists, ListCommand listCommand, TodoQuery todos, TodoCommand todoCommand, IdGenerator ids) {
        this.lists = lists;
        this.listCommand = listCommand;
        this.todos = todos;
        this.todoCommand = todoCommand;
        this.ids = ids;
    }

    @Link(rel = "goListIndex", href = "app://self/lists")
    @Link(rel = "goTodoList", href = "app://self/todos{?listId}")
    @Link(rel = "goTodo", href = "app://self/todo{?todoId}")
    @Link(rel = "doCreateTodo", href = "app://self/todos{?listId}", method = POST)
    @Link(rel = "doCompleteTodo", href = "app://self/todo-complete{?todoId}", method = PUT)
    @Link(rel = "doReopenTodo", href = "app://self/todo-reopen{?todoId}", method = PUT)
    @Link(rel = "doClearCompleted", href = "app://self/todo-clear{?listId}", method = DELETE)
    @Link(rel = "doRenameList", href = "app://self/list-rename{?listId}", method = PUT)
    @Link(rel = "doDeleteList", href = "app://self/todos{?listId}", method = DELETE)
    @JsonSchema("todoList.json")
    Resource<TodoListBody> onGet(int listId, @Nullable Boolean done, @Default("1") int page) {
        var list = lists.item(listId);
        if (list.isEmpty()) {
            return Problems.listNotFound(listId);
        }

        var found = todos.list(listId, done).page(page);

        return Resource.ok(new TodoListBody(
                listId, list.get().listName(), found.number(), found.last(), found.items().stream().map(Item::of).toList()));
    }

    @JsonSchema(value = "todoRef.json", params = "todo_create.json")
    Resource<TodoRef> onPost(TodoCreateInput input) {
        if (lists.item(input.listId()).isEmpty()) {
            return Problems.listNotFound(input.listId());
        }

        var todoId = ids.next();
        todoCommand.add(todoId, input.listId(), input.title(), input.noteOrNone(), input.dueDateOrNone(), input.priority());

        return Resource.created("/todo?todoId=" + todoId, new TodoRef(todoId, input.listId()));
    }

    Resource<Void> onDelete(int listId) {
        if (lists.item(listId).isEmpty()) {
            return Problems.listNotFound(listId);
        }

        listCommand.delete(listId);

        return Resource.seeOther("/lists");
    }
}
