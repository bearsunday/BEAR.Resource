package bear.resource.spring.existing;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** An application of Spring MVC stays what it is when the starter is added to it. */
@ExtendWith(OutputCaptureExtension.class)
class ExistingApplicationTest {
    @SpringBootApplication
    @EnableTransactionManagement
    static class Application {
        /** As Spring Data has one: beans made for it are made too early for the others. */
        @Bean
        static BeanPostProcessor late() {
            return new BeanPostProcessor() {
            };
        }
    }

    record Greeting(String text) {
    }

    @RestController
    static class GreetingController {
        @GetMapping("/greeting")
        Greeting get() {
            return new Greeting("hello");
        }

        @PostMapping("/greeting")
        Greeting post(@RequestBody Greeting greeting) {
            return greeting;
        }
    }

    @ResourceUri("app://self/inside")
    static class InsideResource {
        Resource<Map<String, String>> onGet() {
            return Resource.ok(Map.of("message", "only for the application"));
        }
    }

    @ResourceUri("page://self/inside")
    static class InsidePage {
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner().withUserConfiguration(Application.class);

    @Test
    void itsControllersTakeAndGiveJsonOnly() {
        runner.run(context -> {
            var mvc = MockMvcTester.from((WebApplicationContext) context.getSourceApplicationContext());
            assertThat(mvc.get().uri("/greeting")).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
            for (var type : new String[] {"application/yaml", "application/xml", "application/cbor", "application/x-jackson-smile", "text/csv"}) {
                assertThat(mvc.get().uri("/greeting").header("Accept", type)).as(type).hasStatus(406);
                assertThat(mvc.post().uri("/greeting").header("Content-Type", type).content("text: hello")).as(type).hasStatus(415);
            }
        });
    }

    @Test
    void noResourceIsOnHttpUntilItIsAskedFor() {
        runner.run(context -> {
            var mvc = MockMvcTester.from((WebApplicationContext) context.getSourceApplicationContext());
            assertThat(mvc.get().uri("/inside")).hasStatus(404);
            assertThat(context.getBean(RequestMappingHandlerMapping.class).getHandlerMethods().values())
                    .extracting(handler -> handler.getBeanType().getPackageName()).doesNotContain("bear.resource.spring");
        });
    }

    @Test
    void itStartsWithoutAWarning(CapturedOutput output) {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(output).doesNotContain("WARN");
        });
    }
}
