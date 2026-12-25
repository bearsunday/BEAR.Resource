package todo;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import todo.domain.Todos;

/** Marks a todo as done over HTTP, knowing only the first URL and the names of the links. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("fake")
@Import(FixedClock.class)
class HttpTest {
    @Autowired
    private MockMvcTester http;

    @Autowired
    private Todos todos;

    @BeforeEach
    void startAgain() {
        todos.reset();
    }

    @Test
    void theLinksLeadToTheTodoThatIsDone() throws Exception {
        var list = http.get().uri("/todos?listId=1").exchange();
        var href = JsonPath.<Map<String, Object>>read(list.getResponse().getContentAsString(), "$._links.goTodo");
        assertThat(href).isEqualTo(Map.of("href", "/todo{?todoId}", "templated", true));

        var id = JsonPath.<String>read(list.getResponse().getContentAsString(), "$.todos[0].todoId");
        var todo = http.get().uri("/todo?todoId={id}", id).exchange();
        var complete = JsonPath.<Map<String, String>>read(todo.getResponse().getContentAsString(), "$._links.doCompleteTodo");
        assertThat(complete).containsEntry("method", "put");

        var completed = http.method(HttpMethod.valueOf(complete.get("method").toUpperCase())).uri(complete.get("href")).exchange();
        assertThat(completed).hasStatus(303);
        assertThat(http.get().uri(completed.getResponse().getHeader("Location")))
                .hasStatusOk().bodyJson().extractingPath("$.completedAt").isEqualTo("2026-01-15T09:00:00Z");
    }

    @Test
    void aRequestThatDoesNotFitIsRefused() {
        assertThat(http.get().uri("/todos?listId=99")).hasStatus(404);
        assertThat(http.get().uri("/todos?listId=x")).hasStatus(400);
        assertThat(http.get().uri("/todo")).hasStatus(400);
        assertThat(http.get().uri("/todo-complete?todoId=1")).hasStatus(405);
    }
}
