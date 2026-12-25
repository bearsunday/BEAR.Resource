package todo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import todo.domain.SampleData;

/** The three rows of the story as a controller test writes them. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClock.class)
abstract class AbstractTodoTest {
    private static final String ESTIMATE = "d447aebc-2c14-4666-9879-41d2f4d6914a";
    private static final String DONE = "0a85731b-741b-466b-8e2b-6553bf1da7bd";

    @Autowired
    private MockMvcTester http;

    @Autowired
    private SampleData data;

    @BeforeEach
    void startAgain() {
        data.reset();
    }

    @Test
    void marksAFinishedTodoAsDone() {
        assertThat(http.get().uri("/todos?listId=1")).hasStatusOk();
        assertThat(http.get().uri("/todo?todoId=" + ESTIMATE)).hasStatusOk();
        assertThat(http.put().uri("/todo-complete?todoId=" + ESTIMATE)).hasStatus(303);

        var todo = assertThat(http.get().uri("/todo?todoId=" + ESTIMATE)).hasStatusOk().bodyJson();
        todo.extractingPath("$.done").isEqualTo(true);
        todo.extractingPath("$.completedAt").isEqualTo("2026-01-15T09:00:00Z");
    }

    @Test
    void marksATodoAsDoneFromTheList() {
        assertThat(http.put().uri("/todo-complete?todoId=" + ESTIMATE)).hasStatus(303);

        var list = assertThat(http.get().uri("/todos?listId=1")).hasStatusOk().bodyJson();
        list.extractingPath("$.todos[16].done").isEqualTo(false);
        list.extractingPath("$.todos[17].todoId").isEqualTo(ESTIMATE);
        list.extractingPath("$.todos[17].done").isEqualTo(true);
    }

    @Test
    void markingAgainKeepsTheFirstTime() {
        assertThat(http.put().uri("/todo-complete?todoId=" + DONE)).hasStatus(303);
        assertThat(http.get().uri("/todo?todoId=" + DONE))
                .hasStatusOk().bodyJson().extractingPath("$.completedAt").isEqualTo("2026-01-04T03:33:08Z");
    }
}
