package bear.mediaquery;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:h2mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
class H2MySqlMediaQueryTest extends MediaQueryTest {
    @Override
    Dialect dialect() {
        return new Dialect("BOOLEAN", "FALSE", "BLOB", "DATETIME", "TIMESTAMP WITH TIME ZONE", "CAST(EXTRACT(EPOCH FROM done_at) AS BIGINT)");
    }
}
