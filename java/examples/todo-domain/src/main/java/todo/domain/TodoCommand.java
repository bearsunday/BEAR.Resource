package todo.domain;

import bear.mediaquery.DbQuery;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public interface TodoCommand {
    @DbQuery("todo_add")
    void add(String todoId, int listId, String title, @Nullable String note, @Nullable LocalDate dueDate, Priority priority);

    @DbQuery("todo_update")
    void update(String todoId, String title, @Nullable String note, @Nullable LocalDate dueDate, Priority priority);

    /** Changes nothing when the todo is already done. */
    @DbQuery("todo_complete")
    void complete(String todoId, Instant completedAt);

    /** Changes nothing when the todo is open. */
    @DbQuery("todo_reopen")
    void reopen(String todoId);

    @DbQuery("todo_delete")
    void delete(String todoId);

    /** Deletes the done todos of the list. */
    @DbQuery("todo_clear")
    void clear(int listId);
}
