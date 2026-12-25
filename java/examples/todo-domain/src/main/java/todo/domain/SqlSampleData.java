package todo.domain;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Fills an empty database, only when todo.sample-data is true. */
@Component
@Profile("!fake")
@ConditionalOnBooleanProperty("todo.sample-data")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final FakeData data;
    private final TodoCommand todos;

    SqlSampleData(JdbcClient jdbc, FakeData data, TodoCommand todos) {
        this.jdbc = jdbc;
        this.data = data;
        this.todos = todos;
        if (jdbc.sql("SELECT COUNT(*) FROM lists").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        jdbc.sql("DELETE FROM todos").update();
        jdbc.sql("DELETE FROM lists").update();
        // Or the next list would be numbered after those of the last run
        jdbc.sql("DELETE FROM sqlite_sequence").update();
        for (var list : data.lists()) {
            jdbc.sql("INSERT INTO lists (id, name) VALUES (?, ?)").params(list.listId(), list.listName()).update();
        }

        for (var todo : data.todos()) {
            todos.add(todo.todoId(), todo.listId(), todo.title(), todo.note(), todo.dueDate(), todo.priority());
            if (todo.completedAt() != null) {
                todos.complete(todo.todoId(), todo.completedAt());
            }
        }
    }
}
