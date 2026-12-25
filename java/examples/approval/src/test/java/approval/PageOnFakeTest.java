package approval;

import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles({"fake", "dev-login"})
class PageOnFakeTest extends AbstractPageTest {
}
