package approval;

import static approval.StoryWorld.HANAKO;
import static approval.StoryWorld.TARO;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

class StoryOnSqlTest extends AbstractStoryTest {
    @Autowired
    private JdbcClient jdbc;

    /** Both pass the first look; only the WHERE of the UPDATE tells them apart. */
    @Test
    void ofManyDecisionsAtOnceOneIsRecorded() throws Exception {
        String version = value(as(TARO, review(SUBMITTED)), "$.submittedAt");
        try (var threads = Executors.newFixedThreadPool(8)) {
            var calls = IntStream.range(0, 16)
                    .mapToObj(i -> (Callable<Integer>) () ->
                            put(TARO, judge(i % 2 == 0 ? "reject" : "return", SUBMITTED, version, "x")).code())
                    .toList();
            for (var answer : threads.invokeAll(calls)) {
                assertThat(answer.get()).isIn(303, 409);
            }
        }

        assertThat(this.<List<?>>value(as(HANAKO, request(SUBMITTED, "self:goHistory")), "$.decisions")).hasSize(2);
    }

    @Test
    void theStateDoesNotMoveWhenTheDecisionCannotBeRecorded() {
        String version = value(as(TARO, review(SUBMITTED)), "$.submittedAt");
        // The next id is already taken by another decision, so that the second write fails
        jdbc.sql("UPDATE decisions SET id = '00000000-0000-4000-8000-000000000001' WHERE request_id = ?").param(APPROVED).update();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> put(TARO, judge("reject", SUBMITTED, version, "x")))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(this.<String>value(as(HANAKO, request(SUBMITTED)), "$.status")).isEqualTo("submitted");
    }

    @Test
    void nothingOfADiscardedDraftStays() {
        as(HANAKO, request(FULL, "self:doDeleteRequest"));

        assertThat(jdbc.sql("SELECT COUNT(*) FROM attachments WHERE request_id = ?").param(FULL).query(Integer.class).single()).isZero();
    }
}
