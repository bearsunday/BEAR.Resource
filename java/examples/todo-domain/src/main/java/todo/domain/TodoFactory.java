package todo.domain;

import bear.mediaquery.RowFactory;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

final class TodoFactory implements RowFactory<TodoFactory.Row, Todo> {
    record Row(
            String id,
            int listId,
            String title,
            @Nullable String note,
            @Nullable LocalDate dueDate,
            Priority priority,
            @Nullable Instant completedAt) {
    }

    @Override
    public Todo create(Row row) {
        return new Todo(row.id(), row.listId(), row.title(), row.note(), row.dueDate(), row.priority(), row.completedAt());
    }
}
