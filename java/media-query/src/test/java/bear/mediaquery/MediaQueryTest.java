package bear.mediaquery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.mediaquery.app.App;
import bear.mediaquery.app.Readings;
import bear.mediaquery.app.Tasks;
import bear.mediaquery.app.Tasks.Priority;
import bear.mediaquery.app.Tasks.Task;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;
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
    private Readings readings;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private HikariDataSource pool;

    /** The types a database has a name of its own for, and how it says things. */
    record Dialect(String flag, String no, String blob, String datetime, String moment, String epoch) {
    }

    Dialect dialect() {
        return new Dialect("INTEGER", "0", "BLOB", "DATETIME", "DATETIME", "CAST(strftime('%s', done_at) AS INTEGER)");
    }

    @BeforeEach
    void table() {
        table(dialect().datetime());
    }

    private void table(String doneAt) {
        jdbc.sql("DROP TABLE IF EXISTS tasks").update();
        jdbc.sql("CREATE TABLE tasks (id INTEGER, title VARCHAR(9), due_date DATE, priority VARCHAR(9), open %s, done_at %s, file %s, note TEXT)"
                .formatted(dialect().flag(), doneAt, dialect().blob())).update();
    }

    private static Task task(int id) {
        return new Task(id, "task" + id, null, Priority.LOW, true, null, null);
    }

    @Test
    void aRecordIsWrittenAndReadBack() {
        tasks.add(new Task(1, "one", LocalDate.parse("2026-01-20"), Priority.HIGH, false, NOW, new byte[] {1, 2}));

        assertThat(jdbc.sql("SELECT CONCAT('', due_date) AS a, priority, CONCAT('', open) AS b, CONCAT('', done_at) AS c FROM tasks")
                .query().listOfRows().getFirst().values()).containsExactly("2026-01-20", "high", dialect().no(), "2026-01-15 09:00:00");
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
    void aTimeInTextIsReadInBothForms() {
        table("VARCHAR(40)");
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
        jdbc.sql("INSERT INTO tasks (title, priority, open) VALUES ('x', 'low', TRUE)").update();

        assertThatThrownBy(() -> tasks.list(null)).hasMessageContaining("Task.id is NULL");
    }

    @Test
    void aNullIsAValueOfAListAndOfAPage() {
        tasks.add(task(1));
        jdbc.sql("INSERT INTO tasks (id) VALUES (2)").update();

        assertThat(readings.titles()).containsExactly("task1", null);
        assertThat(readings.titlePages().page(1).items()).containsExactly("task1", null);
        assertThat(Pages.of(Arrays.asList("task1", null), 2).page(1)).isEqualTo(readings.titlePages().page(1));
    }

    @Test
    void anInstantIsUtcAndALocalDateTimeIsWhatTheColumnSays() {
        tasks.add(task(1));
        var zone = TimeZone.getDefault();
        try {
            // Where 02:30 does not exist on that day
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
            tasks.complete(1, Instant.parse("2026-03-08T02:30:00Z"));

            assertThat(tasks.doneAt(1)).contains(Instant.parse("2026-03-08T02:30:00Z"));
            assertThat(readings.localDoneAt(1)).contains(LocalDateTime.parse("2026-03-08T02:30:00"));
            assertThat(readings.textDoneAt(1)).contains("2026-03-08 02:30:00");
            assertThat(readings.countDoneAt(LocalDateTime.parse("2026-03-08T02:30:00"))).isEqualTo(1);
        } finally {
            TimeZone.setDefault(zone);
        }
    }

    @Test
    void anInstantIsTheSameMomentWhateverTheZoneOfTheSessionIs() {
        var zone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"));
            // A session takes the zone when it is opened
            pool.getHikariPoolMXBean().softEvictConnections();
            for (var type : List.of(dialect().datetime(), dialect().moment())) {
                table(type);
                tasks.add(task(1));

                assertThat(tasks.complete(1, NOW)).isEqualTo(1);
                assertThat(tasks.doneAt(1)).contains(NOW);
                assertThat(readings.completedBy(NOW)).isEqualTo(1);
                assertThat(readings.completedBy(NOW.minusSeconds(1))).isZero();
                assertThat(jdbc.sql("SELECT " + dialect().epoch() + " FROM tasks").query(Long.class).single()).isEqualTo(NOW.getEpochSecond());
            }
        } finally {
            TimeZone.setDefault(zone);
            pool.getHikariPoolMXBean().softEvictConnections();
        }
    }

    @Test
    void aConditionIsLeftOutWithANullOfAnyType() {
        tasks.add(new Task(1, "one", LocalDate.parse("2026-01-20"), Priority.HIGH, false, NOW, null));

        assertThat(readings.search(null, null, null, null)).containsExactly(1);
        assertThat(readings.search(1, "one", Priority.HIGH, LocalDate.parse("2026-01-20"))).containsExactly(1);
        assertThat(readings.search(null, null, Priority.LOW, null)).isEmpty();
        assertThat(readings.search(null, null, null, LocalDate.parse("2026-01-21"))).isEmpty();
    }

    @Test
    void aFractionIsNotCutOff() {
        tasks.add(task(2));
        assertThat(readings.averageId()).isEqualTo(2);
        tasks.add(task(3));

        assertThat(readings.exactAverageId()).isEqualByComparingTo("2.5");
        assertThatThrownBy(() -> readings.averageId()).hasMessageContaining("is not a int: 2.5");
    }

    @Test
    void aLongTextIsText() {
        jdbc.sql("INSERT INTO tasks (id, note) VALUES (1, 'long text')").update();

        assertThat(readings.note(1)).isEqualTo("long text");
    }

    @Test
    void aBlobIsNotText() {
        tasks.add(new Task(1, "one", null, Priority.HIGH, false, null, new byte[] {1, 2}));

        assertThatThrownBy(() -> readings.fileAsText(1)).hasMessageContaining("is not a String");
    }

    @Test
    void anIntNeedsARow() {
        assertThatThrownBy(() -> readings.idOf(1)).hasMessageContaining("idOf").hasMessageContaining("no row");
    }

    @Test
    void aColumnThatIsThereTwiceIsNotGuessed() {
        // Said even before there is a row
        assertThatThrownBy(() -> readings.pairs()).hasMessageContaining("More than one column for Pair.id");
        assertThat(readings.pairTitles()).isEmpty();
    }

    @Test
    void zeroRowsMeansThatNothingWasWritten() {
        assertThat(readings.renameLast(1)).isZero();
        tasks.add(task(1));

        assertThatThrownBy(() -> readings.renameLast(1)).hasMessageContaining("renameLast").hasMessageContaining("wrote 1");
    }
}
