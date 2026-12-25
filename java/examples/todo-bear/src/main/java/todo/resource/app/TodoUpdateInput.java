package todo.resource.app;

import java.time.LocalDate;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import todo.domain.Priority;
import todo.domain.Todo;

/**
 * A null field was not sent and keeps its value; an empty note or dueDate removes it. The priority is a text too, so that
 * the schema refuses an empty one: left as it was without a word, it would look saved.
 */
record TodoUpdateInput(
        String todoId, @Nullable String title, @Nullable String note, @Nullable String dueDate, @Nullable String priority) {
    Todo applyTo(Todo todo) {
        return new Todo(
                todo.todoId(),
                todo.listId(),
                title == null ? todo.title() : title,
                note == null ? todo.note() : note.isEmpty() ? null : note,
                dueDate == null ? todo.dueDate() : dueDate.isEmpty() ? null : LocalDate.parse(dueDate),
                priority == null ? todo.priority() : Priority.valueOf(priority.toUpperCase(Locale.ROOT)),
                todo.completedAt());
    }
}
