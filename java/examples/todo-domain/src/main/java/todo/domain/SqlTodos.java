package todo.domain;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** The SQL of BEAR.Kata, unchanged, on SQLite. */
@Component
@Profile("!fake")
class SqlTodos implements Todos {
    /** How the database keeps a time, in UTC. */
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcClient jdbc;
    private final FakeData data;

    SqlTodos(JdbcClient jdbc, FakeData data) {
        this.jdbc = jdbc;
        this.data = data;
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
    public Optional<TodoList> list(int listId) {
        return sql("list_item").param("listId", listId)
                .query((row, n) -> new TodoList(row.getInt("list_id"), row.getString("list_name"))).optional();
    }

    @Override
    public Optional<Todo> todo(String todoId) {
        return sql("todo_item").param("todoId", todoId).query(SqlTodos::todo).optional();
    }

    @Override
    public Page<Todo> page(int listId, @Nullable Boolean done, int page, int size) {
        var list = FakeData.text("kata/sql/todo_list.sql");
        var flag = done == null ? null : done ? 1 : 0;
        var count = jdbc.sql("SELECT COUNT(*) FROM (" + list + ")")
                .param("listId", listId).param("done", flag).query(Integer.class).single();
        var last = Page.last(count, size);
        var number = Page.nearest(page, last);
        var items = jdbc.sql(list + " LIMIT :size OFFSET :offset")
                .param("listId", listId).param("done", flag).param("size", size).param("offset", (number - 1) * size)
                .query(SqlTodos::todo).list();

        return new Page<>(number, last, items);
    }

    @Override
    public void complete(String todoId, Instant now) {
        sql("todo_complete").param("todoId", todoId).param("completedAt", datetime(now)).update();
    }

    @Override
    public final void reset() {
        jdbc.sql("DELETE FROM todos").update();
        jdbc.sql("DELETE FROM lists").update();
        for (var list : data.lists()) {
            jdbc.sql("INSERT INTO lists (id, name) VALUES (?, ?)").params(list.listId(), list.listName()).update();
        }

        for (var todo : data.todos()) {
            jdbc.sql("INSERT INTO todos (id, list_id, title, note, due_date, priority, completed_at) VALUES (?, ?, ?, ?, ?, ?, ?)")
                    .param(todo.todoId()).param(todo.listId()).param(todo.title()).param(todo.note())
                    .param(todo.dueDate() == null ? null : todo.dueDate().toString())
                    .param(todo.priority().name().toLowerCase(Locale.ROOT))
                    .param(todo.completedAt() == null ? null : datetime(todo.completedAt()))
                    .update();
        }
    }

    private JdbcClient.StatementSpec sql(String id) {
        return jdbc.sql(FakeData.text("kata/sql/" + id + ".sql"));
    }

    private static String datetime(Instant time) {
        return DATETIME.format(time.atOffset(ZoneOffset.UTC));
    }

    private static Todo todo(ResultSet row, int n) throws SQLException {
        var dueDate = row.getString("due_date");
        var completedAt = row.getString("completed_at");

        return new Todo(
                row.getString("id"),
                row.getInt("list_id"),
                row.getString("title"),
                row.getString("note"),
                dueDate == null ? null : LocalDate.parse(dueDate),
                Priority.valueOf(row.getString("priority").toUpperCase(Locale.ROOT)),
                completedAt == null ? null : LocalDateTime.parse(completedAt, DATETIME).toInstant(ZoneOffset.UTC));
    }
}
