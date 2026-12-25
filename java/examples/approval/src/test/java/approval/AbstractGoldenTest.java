package approval;

import approval.domain.SampleData;
import approval.domain.User;
import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/** The stories of the PHP application, whose goldens the writer of this application had not seen. */
@SpringBootTest
@Import({AbstractGoldenTest.Fixed.class, AbstractGoldenTest.Acting.class})
abstract class AbstractGoldenTest {
    static final Map<Integer, User> USERS = Stream
            .of(StoryWorld.HANAKO, StoryWorld.TARO, StoryWorld.ICHIRO, StoryWorld.KEN, StoryWorld.MAYU)
            .collect(Collectors.toMap(User::id, Function.identity()));

    /** The time and the ids of the goldens. */
    @TestConfiguration
    static class Fixed {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-01-15T09:00:00Z"), ZoneOffset.UTC);
        }

        @Bean
        @Primary
        StoryWorld.SequentialIds sequentialIds() {
            return new StoryWorld.SequentialIds();
        }
    }

    @TestConfiguration
    static class Acting {
        @Bean
        @Primary
        StoryWorld.Actor actor() {
            return new StoryWorld.Actor();
        }
    }

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private SampleData data;

    @Autowired
    private StoryWorld.Actor actor;

    @Autowired
    private StoryWorld.SequentialIds ids;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @BeforeEach
    void startAgain() {
        data.reset();
        ids.reset();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        actor.is(USERS.get(story.actor()));
        new StoryRunner(registry, options).run(story, "/kata/golden");
    }
}
