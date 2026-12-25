package todo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.InputError;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import todo.domain.SampleData;

/** Every story of the PHP application against its goldens. */
@SpringBootTest
@Import(FixedClock.class)
abstract class AbstractStoryTest {
    @Autowired
    private ResourceClient client;

    @Autowired
    private SampleData data;

    @Autowired
    private FixedClock.SequentialIds ids;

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
        new StoryRunner(client).run(story, "/kata/golden");
    }

    /** The story of the clear ends in the done todos alone, so the open ones are compared here. */
    @Test
    void clearingTheDoneTodosLeavesTheOpenOnes() {
        var user = client.followingWrites();
        var open = user.request(Method.GET, "app://self/todos", Map.of("listId", 1, "done", false)).content();

        user.request(Method.DELETE, "app://self/todo-clear", Map.of("listId", 1));

        assertThat(user.request(Method.GET, "app://self/todos", Map.of("listId", 1)).content()).isEqualTo(open);
    }

    /** Left as it was without a word, an emptied field would look saved. */
    @ParameterizedTest
    @ValueSource(strings = {"", "urgent"})
    void anEditCannotEmptyThePriority(String priority) {
        assertThatThrownBy(() -> client.followingWrites().request(
                Method.PUT, "app://self/todo", Map.of("todoId", "d447aebc-2c14-4666-9879-41d2f4d6914a", "priority", priority)))
                .isInstanceOfSatisfying(ResourceException.class, e -> {
                    assertThat(e.code()).isEqualTo(400);
                    assertThat(e.errors()).extracting(InputError::field).containsOnly("priority");
                });
    }
}
