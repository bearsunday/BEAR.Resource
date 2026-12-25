package bear.mediaquery.app;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Tasks {
    enum Priority { LOW, HIGH }

    record Task(
            int id,
            String title,
            @Nullable LocalDate dueDate,
            Priority priority,
            boolean open,
            @Nullable Instant doneAt,
            byte @Nullable [] file) {
    }

    @DbQuery("task_add")
    void add(Task task);

    @DbQuery("task_item")
    Optional<Task> item(int id);

    @DbQuery("task_item")
    @Nullable Task itemOrNull(int id);

    @DbQuery(value = "task_item", factory = TaskFactory.class)
    Optional<String> greeting(int id);

    @DbQuery("task_list")
    List<Task> list(@Nullable Boolean open);

    @DbQuery("task_list")
    @Pager(2)
    Pages<Task> pages(@Nullable Boolean open);

    @DbQuery("task_count")
    int count();

    @DbQuery("task_done_at")
    Optional<Instant> doneAt(int id);

    @DbQuery("task_complete")
    int complete(int id, Instant doneAt);

    @DbQuery("task_reset")
    int reset();

    default boolean isEmpty() {
        return count() == 0;
    }
}
