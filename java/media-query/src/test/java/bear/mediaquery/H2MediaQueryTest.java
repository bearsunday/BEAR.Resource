package bear.mediaquery;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:h2")
class H2MediaQueryTest extends MediaQueryTest {
    @Override
    Dialect dialect() {
        return new Dialect("INTEGER", "0", "BLOB", "TIMESTAMP", "TIMESTAMP WITH TIME ZONE", "CAST(EXTRACT(EPOCH FROM done_at) AS BIGINT)");
    }
}
