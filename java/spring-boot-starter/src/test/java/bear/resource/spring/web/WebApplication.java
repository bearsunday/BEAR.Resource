package bear.resource.spring.web;

import bear.resource.Embed;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@SpringBootApplication
@EnableTransactionManagement
public class WebApplication {
    @Bean
    PlatformTransactionManager transactionManager() {
        return new AbstractPlatformTransactionManager() {
            @Override
            protected Object doGetTransaction() {
                return this;
            }

            @Override
            protected void doBegin(Object transaction, TransactionDefinition definition) {
            }

            @Override
            protected void doCommit(DefaultTransactionStatus status) {
            }

            @Override
            protected void doRollback(DefaultTransactionStatus status) {
            }
        };
    }

    record Event(String title, @Nullable String date) {
    }

    record Stored(String title, boolean inTransaction) {
    }

    /** Package-private, with package-private methods: what a proxy has to reach. */
    @ResourceUri("app://self/event")
    static class EventResource {
        @JsonSchema("event.json")
        Resource<Map<String, Object>> onGet(String title) {
            return title.equals("missing") ? Resource.notFound(Map.of("message", "none"))
                    : new Resource<>(200, Map.of("ETag", "\"state\"", "Cache-Control", title.equals("p") ? "private" : "public, max-age=60", "X-Of", "app"),
                            Map.of("title", title), null);
        }

        @JsonSchema(value = "event.json", params = "event_create.json")
        @Transactional
        Resource<Stored> onPost(Event event, int seats) {
            return Resource.created("/event", new Stored(event.title(), TransactionSynchronizationManager.isActualTransactionActive()));
        }
    }

    @ResourceUri("page://self/event")
    static class EventPage {
        @Embed(rel = Embed.SELF, src = "app://self/event{?title}")
        Resource<Void> onGet(String title) {
            return title.equals("own") ? new Resource<>(200, Map.of("ETag", "\"page\"", "x-of", "page"), null, null) : Resource.empty();
        }

        Resource<Void> onPost(String title) {
            return title.isEmpty() ? Resource.conflict(Map.of("message", "<empty>")) : Resource.seeOther("/event?title=" + title);
        }
    }
}
