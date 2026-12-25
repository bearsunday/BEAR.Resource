package todo.domain;

import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The todos and their lists, in the database or in memory. */
public interface Todos {
    Optional<TodoList> list(int listId);

    Optional<Todo> todo(String todoId);

    /**
     * Open todos first, then by due date with no due date last.
     *
     * @param done only the todos that are done, or only those that are not; both when null
     */
    Page<Todo> page(int listId, @Nullable Boolean done, int page, int size);

    /** Changes nothing when the todo is already done. */
    void complete(String todoId, Instant now);

    /** Starts again from the Fake data. */
    void reset();
}
