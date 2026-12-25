package lending;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:target/story.sqlite3?foreign_keys=on&transaction_mode=IMMEDIATE&busy_timeout=5000")
class StoryOnSqlTest extends AbstractStoryTest {
    @Autowired
    private JdbcClient jdbc;

    /** Ten periods that all have 2026-02-05 in them. */
    @Test
    void ofTheOverlappingReservationsAtOnceOneGetsIn() throws Exception {
        actor.is(SATO);
        try (var pool = Executors.newFixedThreadPool(10)) {
            var ready = new CountDownLatch(10);
            var codes = pool.invokeAll(IntStream.range(0, 10).mapToObj(i -> (Callable<Integer>) () -> {
                ready.countDown();
                ready.await();

                return reserve(SATO, "table-1", "2026-02-0" + (1 + i % 5), "2026-02-0" + (5 + i % 3)).code();
            }).toList());
            var answers = new java.util.ArrayList<Integer>();
            for (var code : codes) {
                answers.add(code.get());
            }

            assertThat(answers.stream().collect(Collectors.groupingBy(code -> code, Collectors.counting()))).containsOnly(
                    java.util.Map.entry(201, 1L), java.util.Map.entry(409, 9L));
        }

        assertThat(jdbc.sql("SELECT COUNT(*) FROM loans WHERE equipment_id = 'table-1' AND status = 'reserved'").query(Integer.class).single())
                .isEqualTo(1);
    }
}
