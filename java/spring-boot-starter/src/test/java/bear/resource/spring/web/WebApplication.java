package bear.resource.spring.web;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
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
        @Link(rel = "rename", href = "app://self/event{?title}", method = Method.PUT)
        @Link(rel = "edit", href = "page://self/event{?title}")
        @JsonSchema("event.json")
        Resource<Map<String, Object>> onGet(String title) {
            var event = Resource.ok(Map.<String, Object>of("title", title)).withHeader("ETag", "\"state\"")
                    .withHeader("Cache-Control", title.equals("p") ? "private" : "public, max-age=60").withHeader("X-Of", "app");

            return title.equals("missing") ? Resource.notFound(Map.of("message", "none")) : title.equals("over") ? event.withhold("rename") : event;
        }

        @JsonSchema(value = "event.json", params = "event_create.json")
        @Transactional
        Resource<Stored> onPost(Event event, int seats) {
            return Resource.created("/event", new Stored(event.title(), TransactionSynchronizationManager.isActualTransactionActive()));
        }

        Resource<Void> onPut(String title) {
            return Resource.seeOther("/event?title=" + title);
        }
    }

    record Tagged(@JsonProperty("tag_ids") List<Integer> tagIds, String text) {
    }

    @ResourceUri("app://self/tagged")
    static class TaggedResource {
        @Link(rel = "again", href = "app://self/tagged{?tagIds*}")
        @Link(rel = "tags", href = "app://self/tags{?tagIds*}", crawl = "tree")
        Resource<Tagged> onGet(List<Integer> tagIds) {
            return Resource.ok(new Tagged(tagIds, ""));
        }

        @JsonSchema(params = "tagged.json")
        Resource<Tagged> onPost(Tagged input) {
            return Resource.ok(input);
        }
    }

    record Tag(@JsonProperty("tag_id") int tagId) {
    }

    /** Rows whose names in JSON are not those of Java, below another such row. */
    @ResourceUri("app://self/tags")
    static class TagsResource {
        @Link(rel = "name", href = "app://self/tag-name{?tagId}", crawl = "tree")
        @Link(rel = "secret", href = "app://self/tag-name?tagId={tagId}&secret=true", crawl = "secret")
        Resource<List<Tag>> onGet(List<Integer> tagIds) {
            return Resource.ok(tagIds.stream().map(Tag::new).toList());
        }
    }

    @ResourceUri("app://self/tag-name")
    static class TagNameResource {
        Resource<Map<String, String>> onGet(int tagId, @Default("false") boolean secret) {
            return secret ? Resource.refused(403, Map.of("message", "secret"))
                    : tagId == 9 ? Resource.notFound(Map.of("message", "none")) : Resource.ok(Map.of("name", "tag " + tagId));
        }
    }

    @ResourceUri("app://self/named")
    static class NamedResource {
        @Embed(rel = "tagName", src = "app://self/tag-name{?tagId}")
        Resource<Void> onGet(int tagId) {
            return Resource.empty();
        }
    }

    @ResourceUri("page://self/event")
    static class EventPage {
        @Embed(rel = Embed.SELF, src = "app://self/event{?title}")
        Resource<Void> onGet(String title) {
            return title.equals("own") ? Resource.<Void>empty().withHeader("ETag", "\"page\"").withHeader("x-of", "page") : Resource.empty();
        }

        Resource<Void> onPost(String title) {
            return title.isEmpty() ? Resource.conflict(Map.of("message", "<empty>"))
                    : title.equals("away") ? Resource.seeOther("https://example.com/") : Resource.seeOther("/event?title=" + title);
        }
    }

    /** Its author named a resource, or a method, that is not there. */
    @ResourceUri("app://self/mistaken")
    static class MistakenResource {
        private final ResourceClient client;

        MistakenResource(ResourceClient client) {
            this.client = client;
        }

        Resource<Object> onGet(String uri) {
            return client.get(uri).forward();
        }
    }
}
