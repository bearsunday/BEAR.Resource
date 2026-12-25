package bear.resource.openapi.existing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

/** The controllers of an application take and give what they did before this module was added to it. */
class ExistingControllerTest {
    @SpringBootApplication
    static class Application {
    }

    @RestController
    static class GreetingController {
        @GetMapping("/greeting")
        Map<String, String> get() {
            return Map.of("text", "hello");
        }

        @PostMapping("/greeting")
        Map<String, String> post(@RequestBody Map<String, String> greeting) {
            return greeting;
        }
    }

    @Test
    void theyTakeAndGiveJsonOnly() {
        new WebApplicationContextRunner().withUserConfiguration(Application.class).run(context -> {
            var mvc = MockMvcTester.from((WebApplicationContext) context.getSourceApplicationContext());
            assertThat(mvc.get().uri("/greeting")).hasStatusOk();
            assertThat(mvc.get().uri("/openapi.json")).hasStatus(404);
            for (var type : new String[] {"application/yaml", "application/xml", "application/cbor", "application/x-jackson-smile"}) {
                assertThat(mvc.get().uri("/greeting").header("Accept", type)).as(type).hasStatus(406);
                assertThat(mvc.post().uri("/greeting").header("Content-Type", type).content("text: hello")).as(type).hasStatus(415);
            }
        });
    }
}
