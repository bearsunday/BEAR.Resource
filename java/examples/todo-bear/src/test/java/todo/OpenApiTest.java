package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.openapi.FitsOpenApi;
import bear.resource.story.Story;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/** What /openapi.json says is what the API does in every story, and when it refuses. */
@ActiveProfiles("fake")
@TestPropertySource(properties = "bear.resource.http.app=/api")
@Import(FitsOpenApi.class)
class OpenApiTest extends AbstractHttpStoryTest {
    @Autowired
    private FitsOpenApi api;

    @Override
    String accept() {
        return "application/hal+json";
    }

    @Test
    void theDocumentIsOpenApi() throws Exception {
        assertThat(api.validateDocument()).isEmpty();
        assertThat(api.dangling()).isEmpty();
    }

    @Test
    void everyAnswerIsAsTheDocumentSays() {
        Story.load("/kata/stories.json").forEach(story -> {
            startAgain();
            follow(story);
        });
        user().send("GET", "/todos", Map.of("listId", "x"));
        user().send("POST", "/todos", Map.of("listId", "1", "title", " "));
        user().send("DELETE", "/todos", Map.of("listId", "99"));

        assertThat(api.broken()).isEmpty();
        assertThat(api.seen()).contains(
                "getLists 2XX", "postLists 2XX", "postLists default", "putListRename 3XX", "putListRename default",
                "getTodos 2XX", "getTodos 400", "postTodos 2XX", "postTodos 400", "deleteTodos 3XX", "deleteTodos default",
                "getTodo 2XX", "getTodo default", "putTodo 3XX", "deleteTodo 3XX",
                "putTodoComplete 3XX", "putTodoReopen 3XX", "deleteTodoClear 3XX");
    }
}
