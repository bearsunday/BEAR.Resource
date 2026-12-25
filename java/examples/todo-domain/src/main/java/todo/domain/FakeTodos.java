package todo.domain;

import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;

import bear.mediaquery.Pages;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The tables in memory: what the SQL does, for one user at a time. */
@Component
@Profile("fake")
class FakeTodos implements ListQuery, ListCommand, TodoQuery, TodoCommand, SampleData {
    private final FakeData data;
    private final TreeMap<Integer, String> lists = new TreeMap<>();
    private final Map<String, Todo> todos = new LinkedHashMap<>();

    FakeTodos(FakeData data) {
        this.data = data;
        reset();
    }

    @Override
    public final void reset() {
        lists.clear();
        todos.clear();
        data.lists().forEach(list -> lists.put(list.listId(), list.listName()));
        data.todos().forEach(todo -> todos.put(todo.todoId(), todo));
    }

    @Override
    public Optional<TodoList> item(int listId) {
        return list().stream().filter(list -> list.listId() == listId).findFirst();
    }

    @Override
    public Optional<TodoList> byName(String listName) {
        return list().stream().filter(list -> list.listName().equals(listName)).findFirst();
    }

    @Override
    public List<TodoList> list() {
        return lists.entrySet().stream().map(list -> new TodoList(list.getKey(), list.getValue(), openCount(list.getKey()))).toList();
    }

    private int openCount(int listId) {
        return (int) todos.values().stream().filter(todo -> todo.listId() == listId && !todo.done()).count();
    }

    @Override
    public void add(String listName) {
        lists.put(lists.isEmpty() ? 1 : lists.lastKey() + 1, listName);
    }

    @Override
    public void update(int listId, String listName) {
        lists.replace(listId, listName);
    }

    @Override
    public void delete(int listId) {
        todos.values().removeIf(todo -> todo.listId() == listId);
        lists.remove(listId);
    }

    @Override
    public Optional<Todo> item(String todoId) {
        return Optional.ofNullable(todos.get(todoId));
    }

    @Override
    public Pages<Todo> list(int listId, @Nullable Boolean done) {
        return Pages.of(todos.values().stream()
                .filter(todo -> todo.listId() == listId && (done == null || done == todo.done()))
                .sorted(comparing(Todo::done).thenComparing(Todo::dueDate, nullsLast(naturalOrder())).thenComparing(Todo::todoId))
                .toList(), 20);
    }

    @Override
    public void add(String todoId, int listId, String title, @Nullable String note, @Nullable LocalDate dueDate, Priority priority) {
        todos.put(todoId, new Todo(todoId, listId, title, note, dueDate, priority, null));
    }

    @Override
    public void update(String todoId, String title, @Nullable String note, @Nullable LocalDate dueDate, Priority priority) {
        change(todoId, todo -> new Todo(todoId, todo.listId(), title, note, dueDate, priority, todo.completedAt()));
    }

    @Override
    public void complete(String todoId, Instant completedAt) {
        change(todoId, todo -> todo.done() ? todo : completed(todo, completedAt));
    }

    @Override
    public void reopen(String todoId) {
        change(todoId, todo -> completed(todo, null));
    }

    @Override
    public void delete(String todoId) {
        todos.remove(todoId);
    }

    @Override
    public void clear(int listId) {
        todos.values().removeIf(todo -> todo.listId() == listId && todo.done());
    }

    private void change(String todoId, UnaryOperator<Todo> change) {
        todos.computeIfPresent(todoId, (id, todo) -> change.apply(todo));
    }

    private static Todo completed(Todo todo, @Nullable Instant completedAt) {
        return new Todo(todo.todoId(), todo.listId(), todo.title(), todo.note(), todo.dueDate(), todo.priority(), completedAt);
    }
}
