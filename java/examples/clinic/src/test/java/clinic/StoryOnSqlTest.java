package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:target/story.sqlite3?foreign_keys=on&transaction_mode=IMMEDIATE&busy_timeout=5000")
class StoryOnSqlTest extends AbstractStoryTest {
    /** Made anew each time: a kept one has passed a migration already and does not notice when that is changed. */
    @BeforeAll
    static void withoutTheDatabase() throws IOException {
        Files.deleteIfExists(Path.of("target/story.sqlite3"));
    }

    @Test
    void oneOfManyAtOnceGetsTheSlot() throws Exception {
        actor.is(ActingUser.NAKAMURA);
        try (var pool = Executors.newFixedThreadPool(8)) {
            var ready = new CountDownLatch(8);
            var calls = IntStream.range(0, 8).mapToObj(i -> (Callable<Integer>) () -> {
                ready.countDown();
                ready.await();

                return book("2026-01-16", "09:00").code();
            }).toList();
            var codes = new ArrayList<Integer>();
            for (var answer : pool.invokeAll(calls)) {
                codes.add(answer.get());
            }

            assertThat(codes).containsOnly(201, 409).containsOnlyOnce(201);
        }
    }
}
