package todo.web;

import bear.mediaquery.Page;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import todo.domain.Priority;
import todo.domain.Todo;
import todo.domain.TodoList;

record TodoListResponse(int listId, String listName, int page, int lastPage, List<Item> todos) {
    record Item(String todoId, String title, @Nullable LocalDate dueDate, Priority priority, boolean done) {
        static Item of(Todo todo) {
            return new Item(todo.todoId(), todo.title(), todo.dueDate(), todo.priority(), todo.done());
        }
    }

    static TodoListResponse of(TodoList list, Page<Todo> page) {
        return new TodoListResponse(
                list.listId(), list.listName(), page.number(), page.last(), page.items().stream().map(Item::of).toList());
    }
}
