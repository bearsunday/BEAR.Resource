package bear.resource.spring.valid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import bear.resource.InputError;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.context.WebApplicationContext;

class ValidInputTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner().withUserConfiguration(Desk.class);

    @Test
    void everythingThatIsWrongIsRefusedByItsField() {
        runner.run(context -> {
            var client = context.getBean(ResourceClient.class);
            var refused = catchThrowableOfType(ResourceException.class,
                    () -> client.request(Method.PUT, "app://self/letter?id=0&title=a+title&body=x&tags=a&tags="));
            assertThat(refused.code()).isEqualTo(400);
            assertThat(refused.resource()).isEqualTo("app://self/letter");
            assertThat(refused.errors()).containsExactly(
                    new InputError("body", "Size", "size must be between 2 and 2147483647"),
                    new InputError("id", "Min", "must be greater than or equal to 1"),
                    new InputError("tags.1", "NotBlank", "must not be blank"),
                    new InputError("title", "Size", "size must be between 0 and 5"));
            assertThat(client.get("app://self/letter").content()).isEqualTo(0);
            assertThat(client.request(Method.PUT, "app://self/letter?id=1&title=a&tags=b").code()).isEqualTo(303);
            assertThat(client.request(Method.PUT, "app://self/unchecked?title=&tags=b").code()).isEqualTo(303);
        });
    }

    @Test
    void whatIsInAListIsChecked() {
        runner.run(context -> {
            var client = context.getBean(ResourceClient.class);
            var refused = catchThrowableOfType(ResourceException.class, () -> client.request(Method.PUT, "app://self/listed?tags=a&tags="));
            assertThat(refused.errors()).containsExactly(new InputError("tags.1", "NotBlank", "must not be blank"));
            refused = catchThrowableOfType(ResourceException.class,
                    () -> client.request(Method.POST, "app://self/listed", Map.of("letters", List.of(Map.of("title", " ", "tags", List.of("a"))))));
            assertThat(refused.errors()).containsExactly(new InputError("letters.0.title", "NotBlank", "must not be blank"));
            assertThat(client.request(Method.PUT, "app://self/listed?tags=a&tags=b").code()).isEqualTo(303);
        });
    }

    @Test
    void theAnswerIsThatOfAnInputThatBreaksItsSchema() {
        runner.withPropertyValues("bear.resource.http.app=/").run(context -> assertThat(MockMvcTester.from((WebApplicationContext) context.getSourceApplicationContext())
                .put().uri("/letter?id=1").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" \",\"tags\":[]}"))
                .hasStatus(400).bodyJson().isStrictlyEqualTo("""
                        {"message":"title must not be blank","errors":[{"field":"title","type":"NotBlank","message":"must not be blank"}]}
                        """));
    }

    @Test
    void withoutAValidatorTheApplicationDoesNotStart() {
        runner.withPropertyValues("spring.autoconfigure.exclude=org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration")
                .run(context -> assertThat(context).getFailure()
                        .hasMessageContaining("PUT app://self/letter").hasMessageContaining("PUT app://self/listed").hasMessageContaining("POST app://self/listed").hasMessageContaining("spring-boot-starter-validation"));
    }

    @Test
    void aConstraintAndASchemaCheckTheSameInput() {
        runner.run(context -> {
            var client = context.getBean(ResourceClient.class);
            var refused = catchThrowableOfType(ResourceException.class, () -> client.request(Method.PUT, "app://self/both?title="));
            assertThat(refused.errors()).isEqualTo(List.of(new InputError("title", "NotBlank", "must not be blank")));
            refused = catchThrowableOfType(ResourceException.class, () -> client.request(Method.PUT, "app://self/both?title=a"));
            assertThat(refused.errors()).extracting(InputError::type).containsExactly("additionalProperties");
        });
    }
}
