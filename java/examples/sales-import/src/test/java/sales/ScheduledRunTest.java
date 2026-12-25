package sales;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import sales.domain.ImportQuery;

/** The clock runs the imports; nobody calls the runner. */
@SpringBootTest
@DirtiesContext
@TestPropertySource(properties = "sales.import-cron=* * * * * *")
class ScheduledRunTest {
    @Autowired
    private ImportQuery imports;

    @Test
    void theImportsThatWaitAreFinishedOnSchedule() throws InterruptedException {
        var deadline = Instant.now().plus(Duration.ofSeconds(20));
        while (!imports.pending().isEmpty() && Instant.now().isBefore(deadline)) {
            Thread.sleep(100);
        }

        assertThat(imports.pending()).isEmpty();
    }
}
