package todo.resource.app;

import bear.resource.Default;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import todo.domain.Priority;

/** An empty note or dueDate, which an HTML form sends for a blank field, means none. */
record TodoCreateInput(int listId, String title, @Nullable String note, @Nullable String dueDate, @Default("normal") Priority priority) {
    @Nullable String noteOrNone() {
        return note == null || note.isEmpty() ? null : note;
    }

    @Nullable LocalDate dueDateOrNone() {
        return dueDate == null || dueDate.isEmpty() ? null : LocalDate.parse(dueDate);
    }
}
