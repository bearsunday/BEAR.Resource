package event;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("dev-login")
@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:target/page.sqlite3?foreign_keys=on&transaction_mode=IMMEDIATE&busy_timeout=5000&secure_delete=on")
class PageOnSqlTest extends AbstractPageTest {
}
