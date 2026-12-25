package bear.mediaquery;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:h2postgresql;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class H2PostgreSqlMediaQueryTest extends MediaQueryTest {
    @Override
    Dialect dialect() {
        return new Dialect("BOOLEAN", "FALSE", "BYTEA", "TIMESTAMP", "TIMESTAMP WITH TIME ZONE", "CAST(EXTRACT(EPOCH FROM done_at) AS BIGINT)");
    }
}
