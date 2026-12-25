package bear.mediaquery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.mediaquery.app.App;
import bear.mediaquery.app.Tasks;
import bear.mediaquery.app.Tasks.Priority;
import bear.mediaquery.app.Tasks.Task;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest(classes = App.class, properties = "spring.datasource.url=jdbc:sqlite:target/media-query.sqlite3")
class MediaQueryTest {
    private static final Instant NOW = Instant.parse("2026-01-15T09:00:00Z");

    @Autowired
    private Tasks tasks;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void table() {
        jdbc.sql("DROP TABLE IF EXISTS tasks").update();
        jdbc.sql("CREATE TABLE tasks (id INTEGER, title VARCHAR(9), due_date DATE, priority VARCHAR(9), open INTEGER, done_at DATETIME, file BLOB)").update();
    }

    private static Task task(int id) {
        return new Task(id, "task" + id, null, Priority.LOW, true, null, null);
    }

    @Test
    void aRecordIsWrittenAndReadBack() {
        tasks.add(new Task(1, "one", LocalDate.parse("2026-01-20"), Priority.HIGH, false, NOW, new byte[] {1, 2}));

        assertThat(jdbc.sql("SELECT due_date, priority, open, done_at FROM tasks").query().singleRow())
                .containsEntry("due_date", "2026-01-20").containsEntry("priority", "high")
                .containsEntry("open", 0).containsEntry("done_at", "2026-01-15 09:00:00");
        assertThat(tasks.item(1)).get().usingRecursiveComparison()
                .isEqualTo(new Task(1, "one", LocalDate.parse("2026-01-20"), Priority.HIGH, false, NOW, new byte[] {1, 2}));
    }

    @Test
    void whatIsNotThereIsEmptyOrNull() {
        tasks.add(task(1));

        assertThat(tasks.item(1)).contains(task(1));
        assertThat(tasks.item(2)).isEmpty();
        assertThat(tasks.itemOrNull(1)).isEqualTo(task(1));
        assertThat(tasks.itemOrNull(2)).isNull();
        assertThat(tasks.doneAt(1)).isEmpty();
    }

    @Test
    void aTimeIsReadInBothForms() {
        tasks.add(task(1));
        for (var text : List.of("2026-01-15T09:00:00Z", "2026-01-15 09:00:00", "2026-01-15T18:00:00+09:00")) {
            jdbc.sql("UPDATE tasks SET done_at = ?").param(text).update();
            assertThat(tasks.doneAt(1)).contains(NOW);
        }
    }

    @Test
    void anIntIsWhatASelectReadsAndTheRowsAWriteAffects() {
        assertThat(tasks.isEmpty()).isTrue();
        tasks.add(task(1));

        assertThat(tasks.count()).isEqualTo(1);
        assertThat(tasks.complete(1, NOW)).isEqualTo(1);
        assertThat(tasks.complete(1, NOW)).isZero();
    }

    @Test
    void everyStatementRunsAndTheLastOneCounts() {
        tasks.add(task(1));

        assertThat(tasks.reset()).isEqualTo(2);
        assertThat(tasks.count()).isZero();
    }

    @Test
    void theFactoryTakesABean() {
        tasks.add(task(1));

        assertThat(tasks.greeting(1)).contains("Hello task1");
    }

    @Test
    void pagesAreTheNearestThereAre() {
        assertThat(tasks.pages(null).page(3)).isEqualTo(new Page<>(1, 1, List.of()));
        IntStream.rangeClosed(1, 5).forEach(id -> tasks.add(task(id)));
        tasks.complete(1, NOW);

        for (var pages : List.of(tasks.pages(true), Pages.of(tasks.list(true), 2))) {
            assertThat(pages.count()).isEqualTo(4);
            assertThat(pages.last()).isEqualTo(2);
            assertThat(pages.page(0)).isEqualTo(new Page<>(1, 2, List.of(task(2), task(3))));
            assertThat(pages.page(9)).isEqualTo(new Page<>(2, 2, List.of(task(4), task(5))));
        }

        assertThat(tasks.pages(null).last()).isEqualTo(3);
    }

    @Test
    void aNullThatDoesNotFitIsNamed() {
        jdbc.sql("INSERT INTO tasks (title, priority, open) VALUES ('x', 'low', 1)").update();

        assertThatThrownBy(() -> tasks.list(null)).hasMessageContaining("Task.id is NULL");
    }
}
