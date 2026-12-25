package clinic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("dev-login")
@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:target/page.sqlite3?foreign_keys=on&transaction_mode=IMMEDIATE&busy_timeout=5000")
class PageOnSqlTest extends AbstractPageTest {
    /** Made anew each time: a kept one has passed a migration already and does not notice when that is changed. */
    @BeforeAll
    static void withoutTheDatabase() throws IOException {
        Files.deleteIfExists(Path.of("target/page.sqlite3"));
    }
}
