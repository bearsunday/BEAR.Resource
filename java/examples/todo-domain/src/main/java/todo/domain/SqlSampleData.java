package todo.domain;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Makes the tables and fills an empty database. */
@Component
@Profile("!fake")
class SqlSampleData implements SampleData {
    private final JdbcClient jdbc;
    private final FakeData data;
    private final TodoCommand todos;

    SqlSampleData(JdbcClient jdbc, FakeData data, TodoCommand todos) {
        this.jdbc = jdbc;
        this.data = data;
        this.todos = todos;
        for (var statement : FakeData.text("schema.sql").split(";")) {
            if (!statement.isBlank()) {
                jdbc.sql(statement).update();
            }
        }

        if (jdbc.sql("SELECT COUNT(*) FROM lists").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        jdbc.sql("DELETE FROM todos").update();
        jdbc.sql("DELETE FROM lists").update();
        // The numbers of the lists start again too, or the next story makes another one than the last run did
        jdbc.sql("DELETE FROM sqlite_sequence WHERE name = 'lists'").update();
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
