package todo;

import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import todo.domain.SampleData;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedClock.class)
abstract class AbstractHttpStoryTest {
    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    @Autowired
    private FixedClock.SequentialIds ids;

    @BeforeEach
    void startAgain() {
        data.reset();
        ids.reset();
    }

    /** The media type the client asks for. */
    abstract String accept();

    HttpStoryRunner user() {
        return new HttpStoryRunner(URI.create("http://localhost:" + port + (accept().contains("hal") ? "/api" : "")), Map.of("Accept", accept()));
    }

    void follow(Story story) {
        user().run(story);
    }
}
