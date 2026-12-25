package todo.resource.app;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import todo.domain.Priority;
import todo.domain.Todo;

/** A null field was not sent and keeps its value; an empty note or dueDate removes it. */
record TodoUpdateInput(
        String todoId, @Nullable String title, @Nullable String note, @Nullable String dueDate, @Nullable Priority priority) {
    Todo applyTo(Todo todo) {
        return new Todo(
                todo.todoId(),
                todo.listId(),
                title == null ? todo.title() : title,
                note == null ? todo.note() : note.isEmpty() ? null : note,
                dueDate == null ? todo.dueDate() : dueDate.isEmpty() ? null : LocalDate.parse(dueDate),
                priority == null ? todo.priority() : priority,
                todo.completedAt());
    }
}
