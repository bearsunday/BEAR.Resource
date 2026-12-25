package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.Story;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/** The same stories through the _links of the API. */
@ActiveProfiles("fake")
@TestPropertySource(properties = "bear.resource.http.app=/api")
class ApiStoryTest extends AbstractHttpStoryTest {
    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @Override
    String accept() {
        return "application/hal+json";
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        follow(story);
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /todos, listId, 99, 404",
        "GET, /todos, listId, x, 400",
        "GET, /todo, id, 1, 400",
        "GET, /todo-complete, todoId, 1, 405",
        "GET, /no-such-resource, id, 1, 404",
        "POST, /lists, listName, ' ', 400",
        "POST, /todos, title, no list, 400",
    })
    void aRequestThatDoesNotFitIsRefused(String method, String path, String name, String value, int code) {
        assertThat(user().send(method, path, Map.of(name, value)).code()).isEqualTo(code);
    }

    @Test
    void aBodyTheSchemaDoesNotAllowIsRefused() {
        var page = user().send("POST", "/todos", Map.of("listId", "1", "title", "Pay", "dueDate", "2026-02-30"));

        assertThat(page.code()).isEqualTo(400);
        assertThat(page.view()).contains("dueDate");
    }

    @Test
    void aTitleThatIsTooLongIsRefused() {
        assertThat(user().send("POST", "/todos", Map.of("listId", "1", "title", "a".repeat(1000))).code()).isEqualTo(400);
    }
}
