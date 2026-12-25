package bear.mediaquery;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:h2postgresql;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class H2PostgreSqlMediaQueryTest extends MediaQueryTest {
}
