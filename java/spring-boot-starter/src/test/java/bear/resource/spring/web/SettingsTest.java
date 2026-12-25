package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.LinkException;
import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** What an application is made with. */
class SettingsTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner().withUserConfiguration(WebApplication.class);

    @Configuration
    static class WithAClientThatWrites {
        @Bean
        ResourceClient client(ResourceRegistry registry, ResourceClient.Options options) {
            return new ResourceClient(registry, options).followingWrites();
        }

        /** Asks for a client by its type and that name, as a page does. */
        @Bean
        Asks asks(ResourceClient client) {
            return new Asks(client);
        }
    }

    record Asks(ResourceClient client) {
    }

    @Test
    void anotherClientDoesNotTakeThePlaceOfTheOneOfTheApplication() {
        runner.withUserConfiguration(WithAClientThatWrites.class).run(context -> {
            assertThat(context).hasNotFailed();
            var uri = "app://self/event?title=a#link=self:rename";
            assertThatThrownBy(() -> context.getBean(Asks.class).client().get(uri)).isInstanceOf(LinkException.class).hasMessageContaining("PUT");
            assertThat(context.getBean("client", ResourceClient.class).get(uri).code()).isEqualTo(200);
        });
    }

    @Test
    void theOldSettingSaysWhatToWrite() {
        runner.withPropertyValues("bear.resource.http=app").run(context -> assertThat(context).getFailure()
                .hasMessageContaining("bear.resource.http").hasMessageContaining("bear.resource.http.app=/"));
        runner.withPropertyValues("bear.resource.http=page").run(context -> assertThat(context).getFailure()
                .hasMessageContaining("bear.resource.http.page=/"));
    }

    @Test
    void aPlaceThatCannotBeIsRefused() {
        runner.withPropertyValues("bear.resource.http.app=api").run(context -> assertThat(context).getFailure()
                .rootCause().hasMessageContaining("bear.resource.http.app").hasMessageContaining("/api"));
        runner.withPropertyValues("bear.resource.http.app=/", "bear.resource.http.page=/").run(context -> assertThat(context).getFailure()
                .rootCause().hasMessageContaining("same place"));
        runner.withPropertyValues("bear.resource.http.app=/api/", "bear.resource.http.page=").run(context -> assertThat(context).hasNotFailed());
    }
}
