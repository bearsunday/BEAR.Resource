package sales;

import bear.resource.UploadedFile;
import bear.resource.story.HttpStoryRunner;
import bear.resource.story.HttpStoryRunner.Page;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import sales.batch.ImportRunner;
import sales.domain.SampleData;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(StoryFixtures.class)
@ActiveProfiles("fake")
abstract class AbstractHttpTest {
    static final String FINISHED = "6a210253-7398-4ec3-a349-f4c951571754";
    static final String WAITING = "a7fd720b-0b22-4ef0-a814-2eb19faae8e3";
    static final String RUNNING = "af70324f-8406-450f-9ee2-b3f9280f05a7";
    static final String UPLOADED = "00000000-0000-4000-8000-000000000001";

    @LocalServerPort
    int port;

    @Autowired
    ImportRunner runner;

    @Autowired
    private SampleData data;

    @Autowired
    private StoryFixtures.MovingClock clock;

    @Autowired
    private StoryFixtures.SequentialIds ids;

    HttpStoryRunner manager;

    abstract String accept();

    @BeforeEach
    void startAgain() {
        data.reset();
        clock.reset();
        ids.reset();
        manager = new HttpStoryRunner(URI.create("http://localhost:" + port + (accept().contains("hal") ? "/api" : "")), Map.of("Accept", accept()));
    }

    Page upload(UploadedFile file) {
        return manager.follow("app://self/imports#link=self:doUploadSales", Map.of("salesFile", file));
    }
}
