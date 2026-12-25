package orders;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:target/story.sqlite3?foreign_keys=on&transaction_mode=IMMEDIATE&busy_timeout=5000")
class StoryOnSqlTest extends AbstractStoryTest {
    /** The customer pays and cancels at the same moment: whichever comes first, the money and the stock agree with the end. */
    @Test
    void payingAndCancellingAtOnceEndInOneState() throws Exception {
        put("order-reservation", PLACED);
        try (var pool = Executors.newFixedThreadPool(8)) {
            var calls = IntStream.range(0, 8).mapToObj(i -> (Callable<Integer>) () ->
                    (i % 2 == 0 ? pay(PLACED, "tok_visa") : put("order-cancel", PLACED)).code()).toList();
            for (var answer : pool.invokeAll(calls)) {
                assertThat(answer.get()).isIn(303, 409);
            }
        }

        assertThat(value(client.get("app://self/order?orderId=" + PLACED), "status")).isEqualTo("cancelled");
        assertThat(payments.held(PLACED)).isZero();
        assertThat(stock("cup")).isEqualTo(5);
    }
}
