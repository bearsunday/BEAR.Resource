package bear.resource.spring.naming;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;

import bear.resource.InputError;
import bear.resource.JsonSchema;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceUri;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

/** A schema of the parameters has the names of a request, whatever Jackson calls them in a body. */
class NamingTest {
    @SpringBootApplication
    static class Application {
    }

    record Row(@JsonProperty("first") String firstName, List<String> nickNames) {
    }

    record Input(String authorId, List<Row> rows) {
    }

    /** What the schema sees may be made by the record. */
    record Seats(@JsonIgnore @Nullable String seatCount) {
        @JsonProperty("seatCount")
        @Nullable Object given() {
            return seatCount == null ? null : Integer.valueOf(seatCount);
        }
    }

    record Ref(String authorId) {
    }

    @ResourceUri("app://self/article")
    static class ArticleResource {
        @JsonSchema(value = "naming.json", params = "naming.json")
        Resource<Ref> onPost(Input input, Seats seats) {
            return Resource.ok(new Ref(input.authorId()));
        }
    }

    @Test
    void theSchemaOfTheParametersHasTheNamesOfTheRequest() {
        for (var strategy : List.of("SNAKE_CASE", "LOWER_CAMEL_CASE")) {
            new WebApplicationContextRunner().withUserConfiguration(Application.class).withPropertyValues(
                    "spring.jackson.property-naming-strategy=" + strategy, "spring.jackson.default-property-inclusion=non_null").run(context -> {
                        var client = context.getBean(ResourceClient.class);
                        var refused = catchThrowableOfType(ResourceException.class, () -> post(client, "", "x"));
                        assertThat(refused.errors()).extracting(InputError::field, InputError::type).containsExactlyInAnyOrder(
                                tuple("authorId", "minLength"), tuple("rows.0.firstName", "minLength"));
                        if (strategy.equals("SNAKE_CASE")) {
                            assertThat(post(client, "7", "Ann")).as("a body has the names of Jackson").isEqualTo(200);
                        } else {
                            assertThat(catchThrowableOfType(ResourceException.class, () -> post(client, "7", "Ann")).code()).isEqualTo(500);
                        }
                    });
        }
    }

    private static int post(ResourceClient client, String authorId, String firstName) {
        return client.request(Method.POST, "app://self/article?seatCount=3",
                Map.of("authorId", authorId, "rows", List.of(Map.of("firstName", firstName, "nickNames", List.of())))).code();
    }
}
