package bear.mediaquery;

import static org.assertj.core.api.Assertions.assertThat;

import bear.mediaquery.app.Readings;
import bear.mediaquery.app.Tasks;
import bear.mediaquery.app.Tasks.Priority;
import bear.mediaquery.app.Tasks.Task;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/** On a real server, whose JDBC URL is given. The README has the commands. */
@EnabledIfEnvironmentVariable(named = "POSTGRESQL_URL", matches = ".+", disabledReason = "POSTGRESQL_URL is not set")
@TestPropertySource(properties = "spring.datasource.url=${POSTGRESQL_URL}")
class PostgreSqlMediaQueryTest extends MediaQueryTest {
    @Override
    Dialect dialect() {
        return new Dialect("BOOLEAN", "f", "BYTEA", "TIMESTAMP", "TIMESTAMPTZ", "CAST(EXTRACT(EPOCH FROM done_at) AS BIGINT)");
    }

    @Test
    void aConditionOnATimeCanBeLeftOutWithACast(@Autowired Tasks tasks, @Autowired Readings readings) {
        tasks.add(new Task(1, "one", null, Priority.LOW, false, Instant.parse("2026-01-15T09:00:00Z"), null));

        assertThat(readings.searchByTime(null, null)).containsExactly(1);
        assertThat(readings.searchByTime(Instant.parse("2026-01-15T09:00:00Z"), LocalDateTime.parse("2026-01-15T09:00:00"))).containsExactly(1);
        assertThat(readings.searchByTime(Instant.parse("2026-01-15T09:00:01Z"), null)).isEmpty();
    }

    @Test
    void anIntOfAReturningIsWhatItReturns(@Autowired Readings readings) {
        assertThat(readings.addReturning("seven")).isEqualTo(7);
    }
}
