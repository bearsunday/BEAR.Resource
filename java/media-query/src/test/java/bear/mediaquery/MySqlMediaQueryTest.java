package bear.mediaquery;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.TestPropertySource;

/** On a real server, whose JDBC URL is given. The README has the commands. */
@EnabledIfEnvironmentVariable(named = "MYSQL_URL", matches = ".+", disabledReason = "MYSQL_URL is not set")
@TestPropertySource(properties = "spring.datasource.url=${MYSQL_URL}")
class MySqlMediaQueryTest extends MediaQueryTest {
    @Override
    Dialect dialect() {
        return new Dialect("BOOLEAN", "0", "BLOB", "DATETIME", "TIMESTAMP", "UNIX_TIMESTAMP(done_at)");
    }
}
