package approval;

import bear.resource.story.Story;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** The same rows through the links and the forms of the pages, signed in as the one who acts. */
@ActiveProfiles({"fake", "dev-login"})
@Import(AbstractGoldenTest.Fixed.class)
class GoldenOnPageTest extends AbstractPageTest {
    @Autowired
    private StoryWorld.SequentialIds ids;

    @BeforeEach
    void idsStartAgain() {
        ids.reset();
    }

    static List<Story> stories() {
        return Story.load("/kata/stories.json").stream().filter(story -> !story.apiOnly()).toList();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        signedIn(AbstractGoldenTest.USERS.get(story.actor()).name()).run(story);
    }
}
