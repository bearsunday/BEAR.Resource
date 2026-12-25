package bear.mediaquery;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:h2mysql;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
class H2MySqlMediaQueryTest extends MediaQueryTest {
}
