package sales;

import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import bear.resource.story.HttpStoryRunner;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import sales.domain.IdGenerator;
import sales.domain.SampleData;

/** The stories of the PHP application, whose goldens the writer of this application had not seen. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "sales.import-cron=-")
@Import(AbstractGoldenTest.Fixed.class)
abstract class AbstractGoldenTest {
    @TestConfiguration
    static class Fixed {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-18T01:00:00Z"), ZoneOffset.UTC);
        }

        @Bean
        @Primary
        SequentialIds sequentialIds() {
            return new SequentialIds();
        }
    }

    static final class SequentialIds implements IdGenerator {
        private int count;

        @Override
        public String next() {
            return "00000000-0000-4000-8000-%012d".formatted(++count);
        }
    }

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private SampleData data;

    @Autowired
    private SequentialIds ids;

    @LocalServerPort
    private int port;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    static List<Story> storiesOfPages() {
        return stories().stream().filter(story -> !story.apiOnly()).toList();
    }

    /** A file one row too long, which is not kept: the story names it var/tmp/too-many-rows.csv. */
    @BeforeAll
    static void writeTheFileThatIsTooLong() throws IOException {
        var rows = new StringBuilder("売上日,レシート番号,明細番号,商品名,数量,金額\r\n");
        for (var receipt = 1; receipt <= 10_001; receipt++) {
            rows.append("2026-12-17,B%05d,1,紅茶,1,500\r\n".formatted(receipt));
        }

        var file = Path.of("target/test-classes/kata/var/tmp/too-many-rows.csv");
        Files.createDirectories(file.getParent());
        Files.writeString(file, rows);
    }

    @BeforeEach
    void startAgain() {
        data.reset();
        ids.count = 0;
    }

    void followResources(Story story) {
        new StoryRunner(registry, options).run(story, "/kata/golden");
    }

    void followHttp(Story story, String accept) {
        new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", accept)).run(story);
    }
}
