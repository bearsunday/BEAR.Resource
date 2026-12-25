package event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:target/story.sqlite3?foreign_keys=on&transaction_mode=IMMEDIATE&busy_timeout=5000&secure_delete=on")
class StoryOnSqlTest extends AbstractStoryTest {
    @Autowired
    private JdbcClient jdbc;

    /** Four seats are left, and ten apply at the same moment. */
    @Test
    void noMoreThanTheCapacityHoweverManyApplyAtOnce() throws Exception {
        jdbc.sql("UPDATE events SET capacity = 7 WHERE id = ?").param(OPEN).update();

        assertThat(atOnce(10, i -> apply(OPEN, "x", "x" + i + "@example.net").code()))
                .containsOnly(Map.entry(201, 4L), Map.entry(409, 6L));
        assertThat(count("SELECT taken FROM events WHERE id = ?")).isEqualTo(7);
        assertThat(count("SELECT COUNT(*) FROM applications WHERE event_id = ?")).isEqualTo(7);
    }

    @Test
    void theSameEmailAtOnceGetsOneSeat() throws Exception {
        assertThat(atOnce(10, i -> apply(OPEN, "x", "x@example.net").code())).containsOnly(Map.entry(201, 1L), Map.entry(409, 9L));
        assertThat(count("SELECT taken FROM events WHERE id = ?")).isEqualTo(4);
    }

    @Test
    void cancellingAtOnceFreesOneSeat() throws Exception {
        var token = naokosToken();

        assertThat(atOnce(10, i -> cancel(token).code())).containsOnly(Map.entry(303, 10L));
        assertThat(count("SELECT taken FROM events WHERE id = ?")).isEqualTo(2);
    }

    /** The WHERE is the guard, not the reading before it. */
    @Test
    void theStatementAloneTakesNoSeatBeyondTheCapacity() throws Exception {
        jdbc.sql("UPDATE events SET capacity = 7 WHERE id = ?").param(OPEN).update();

        assertThat(atOnce(16, i -> eventCommand.take(OPEN, World.START))).containsOnly(Map.entry(1, 4L), Map.entry(0, 12L));
    }

    @Autowired
    private event.domain.EventCommand eventCommand;

    /** The seat goes back when the application cannot be written. */
    @Test
    void theSeatIsNotTakenWithoutTheApplication() {
        jdbc.sql("CREATE TRIGGER refuse BEFORE INSERT ON applications BEGIN SELECT RAISE(ABORT, 'no'); END").update();
        try {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> apply(OPEN, "x", "x@example.net"))
                    .isInstanceOf(org.springframework.dao.DataAccessException.class);
        } finally {
            jdbc.sql("DROP TRIGGER refuse").update();
        }

        assertThat(count("SELECT taken FROM events WHERE id = ?")).isEqualTo(3);
    }

    @Test
    void theNameAndTheEmailGoWithTheApplicationAndTheTokenIsNotStored() {
        var token = naokosToken();
        cancel(token);

        assertThat(jdbc.sql("SELECT COUNT(*) FROM applications WHERE attendee_name = '伊藤直子' OR email = 'naoko@example.net'")
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT name FROM pragma_table_info('applications')").query(String.class).list())
                .containsExactly("id", "event_id", "attendee_name", "email", "applied_at");
    }

    private int count(String sql) {
        return jdbc.sql(sql).param(OPEN).query(Integer.class).single();
    }

    /** How often each answer came, of threads that start together. */
    private static Map<Integer, Long> atOnce(int threads, IntFunction<Integer> work) throws Exception {
        try (var pool = Executors.newFixedThreadPool(threads)) {
            var ready = new CountDownLatch(threads);
            var calls = IntStream.range(0, threads).mapToObj(i -> (Callable<Integer>) () -> {
                ready.countDown();
                ready.await();

                return work.apply(i);
            }).toList();
            var answers = new ArrayList<Integer>();
            for (var answer : pool.invokeAll(calls)) {
                answers.add(answer.get());
            }

            return answers.stream().collect(java.util.stream.Collectors.groupingBy(code -> code, java.util.stream.Collectors.counting()));
        }
    }
}
