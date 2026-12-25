package todo.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record Todo(
        String todoId,
        int listId,
        String title,
        @Nullable String note,
        @Nullable LocalDate dueDate,
        Priority priority,
        @Nullable Instant completedAt) {
    @JsonProperty
    public boolean done() {
        return completedAt != null;
    }

    /** A todo that is already marked keeps its first time. */
    Todo complete(Instant now) {
        return done() ? this : new Todo(todoId, listId, title, note, dueDate, priority, now);
    }
}
