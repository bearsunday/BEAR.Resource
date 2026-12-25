package todo.domain;

import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeTodos implements Todos {
    private final FakeData data;
    private final Map<String, Todo> todos = new LinkedHashMap<>();

    FakeTodos(FakeData data) {
        this.data = data;
        reset();
    }

    @Override
    public Optional<TodoList> list(int listId) {
        return data.lists().stream().filter(list -> list.listId() == listId).findFirst();
    }

    @Override
    public synchronized Optional<Todo> todo(String todoId) {
        return Optional.ofNullable(todos.get(todoId));
    }

    @Override
    public synchronized Page<Todo> page(int listId, @Nullable Boolean done, int page, int size) {
        var all = todos.values().stream()
                .filter(todo -> todo.listId() == listId && (done == null || done == todo.done()))
                .sorted(comparing(Todo::done).thenComparing(Todo::dueDate, nullsLast(naturalOrder())).thenComparing(Todo::todoId))
                .toList();
        var last = Page.last(all.size(), size);
        var number = Page.nearest(page, last);

        return new Page<>(number, last, all.stream().skip((number - 1L) * size).limit(size).toList());
    }

    @Override
    public synchronized void complete(String todoId, Instant now) {
        todos.computeIfPresent(todoId, (id, todo) -> todo.complete(now));
    }

    @Override
    public final synchronized void reset() {
        todos.clear();
        data.todos().forEach(todo -> todos.put(todo.todoId(), todo));
    }
}
