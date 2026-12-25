package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.ParameterConverter;
import bear.resource.ResourceRegistry;
import bear.resource.story.Story;
import bear.resource.story.StoryRunner;
import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import todo.domain.Todos;

/** The rows, goldens and schemas are those of the PHP application. */
@SpringBootTest
@Import(FixedClock.class)
abstract class AbstractStoryTest {
    private static final Map<String, String> SCHEMAS = Map.of("/todo", "todo", "/todos", "todoList");

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ParameterConverter converter;

    @Autowired
    private Todos todos;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @BeforeEach
    void startAgain() {
        todos.reset();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var body = new StoryRunner(registry, converter).run(story, "/kata/golden");

        var schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(SchemaLocation.of("classpath:kata/json_schema/" + SCHEMAS.get(story.path()) + ".json"));
        assertThat(schema.validate(body, InputFormat.JSON)).as("schema").isEmpty();
    }
}
