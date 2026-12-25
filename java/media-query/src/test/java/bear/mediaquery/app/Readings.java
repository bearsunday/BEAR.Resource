package bear.mediaquery.app;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import bear.mediaquery.app.Tasks.Priority;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** What a column can hold that does not simply fit. */
public interface Readings {
    record Pair(int id, String title) {
    }

    record PairTitle(String title) {
    }

    @DbQuery("task_titles")
    List<@Nullable String> titles();

    @DbQuery("task_titles")
    @Pager(2)
    Pages<@Nullable String> titlePages();

    @DbQuery("task_done_at")
    Optional<LocalDateTime> localDoneAt(int id);

    @DbQuery("task_done_at")
    Optional<String> textDoneAt(int id);

    @DbQuery("task_count_done_at")
    int countDoneAt(LocalDateTime doneAt);

    @DbQuery("task_completed_by")
    int completedBy(Instant now);

    @DbQuery("task_search")
    List<Integer> search(
            @Nullable Integer id,
            @Nullable String title,
            @Nullable Priority priority,
            @Nullable LocalDate dueDate);

    /** With the CAST that PostgreSQL needs. */
    @DbQuery("task_search_by_time")
    List<Integer> searchByTime(@Nullable Instant from, @Nullable LocalDateTime until);

    @DbQuery("task_average_id")
    int averageId();

    @DbQuery("task_average_id")
    BigDecimal exactAverageId();

    @DbQuery("task_note")
    String note(int id);

    @DbQuery("task_file")
    String fileAsText(int id);

    @DbQuery("task_id")
    int idOf(int id);

    @DbQuery("task_pairs")
    List<Pair> pairs();

    @DbQuery("task_pairs")
    List<PairTitle> pairTitles();

    @DbQuery("task_rename_last")
    int renameLast(int id);

    /** Where there is a RETURNING. */
    @DbQuery("task_add_returning")
    int addReturning(String title);
}
