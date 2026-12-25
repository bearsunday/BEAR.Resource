package bear.resource.cache;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@SpringBootApplication
@EnableTransactionManagement
public class CacheApplication {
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

    /** Where the state is, and how often each resource has read it. */
    @Component
    static class Store {
        final Map<String, String> names = new ConcurrentHashMap<>();
        final Map<String, AtomicInteger> reads = new ConcurrentHashMap<>();
        volatile Runnable afterRead = () -> { };

        String name(String id) {
            return names.getOrDefault(id, "none");
        }

        void read(String resource) {
            reads.computeIfAbsent(resource, name -> new AtomicInteger()).incrementAndGet();
        }

        int reads(String resource) {
            return reads.getOrDefault(resource, new AtomicInteger()).get();
        }
    }

    record Author(String id, String name) {
    }

    record Title(String title) {
    }

    record AuthorInput(String id, String name) {
    }

    @ResourceUri("app://self/author")
    @Cacheable
    static class AuthorResource {
        private final Store store;

        AuthorResource(Store store) {
            this.store = store;
        }

        Resource<Author> onGet(String id) {
            store.read("author");
            if (!store.names.containsKey(id)) {
                return Resource.notFound(Map.of("message", "none"));
            }

            var author = new Author(id, store.name(id));
            store.afterRead.run();

            return Resource.ok(author);
        }

        @Purge(uri = "app://self/authors")
        @Transactional
        Resource<Author> onPut(AuthorInput author) {
            if (author.name().equals("taken")) {
                return Resource.conflict(Map.of("message", "taken"));
            }

            store.names.put(author.id(), author.name());
            if (author.name().equals("fail")) {
                throw new IllegalStateException("rolled back");
            }

            return Resource.ok(new Author(author.id(), author.name()));
        }
    }

    @ResourceUri("app://self/authors")
    @Cacheable
    static class AuthorsResource {
        private final Store store;

        AuthorsResource(Store store) {
            this.store = store;
        }

        Resource<Map<String, Object>> onGet(@Default("1") int page, @Nullable String word) {
            store.read("authors");

            return Resource.ok(Map.of("page", page, "names", List.copyOf(store.names.values())));
        }
    }

    /** Embeds an author. */
    @ResourceUri("app://self/post")
    @Cacheable
    static class PostResource {
        private final Store store;

        PostResource(Store store) {
            this.store = store;
        }

        @Embed(rel = "author", src = "app://self/author?id={authorId}")
        Resource<Title> onGet(String authorId) {
            store.read("post");

            return Resource.ok(new Title("A post"));
        }
    }

    /** Embeds a resource that embeds an author. */
    @ResourceUri("app://self/blog")
    @Cacheable
    static class BlogResource {
        @Embed(rel = "post", src = "app://self/post{?authorId}")
        Resource<Title> onGet(String authorId) {
            return Resource.ok(new Title("A blog"));
        }
    }

    /** Reads another resource for its own body. */
    @ResourceUri("app://self/byline")
    @Cacheable
    static class BylineResource {
        private final ResourceClient client;

        BylineResource(ResourceClient client) {
            this.client = client;
        }

        Resource<Title> onGet(String id) {
            var author = client.get("app://self/author?id=" + id);

            return Resource.ok(new Title("By " + (author.content() instanceof Author found ? found.name() : "nobody")));
        }
    }

    /** Depends on who asks. */
    @ResourceUri("app://self/me")
    static class MeResource {
        private final Store store;

        MeResource(Store store) {
            this.store = store;
        }

        Resource<Title> onGet() {
            store.read("me");

            return Resource.ok(new Title(store.name("me")));
        }

        @Purge(uri = "app://self/author?id={ids}")
        Resource<Void> onDelete(List<String> ids) {
            ids.forEach(store.names::remove);

            return Resource.empty();
        }
    }

    @ResourceUri("app://self/home")
    @Cacheable
    static class HomeResource {
        private final Store store;

        HomeResource(Store store) {
            this.store = store;
        }

        @Embed(rel = "me", src = "app://self/me")
        Resource<Title> onGet() {
            store.read("home");

            return Resource.ok(new Title("Home"));
        }
    }

    /** Has the headers of a post, and something more. */
    @ResourceUri("app://self/front")
    static class FrontResource {
        @Embed(rel = Embed.SELF, src = "app://self/tagline")
        @Embed(rel = "me", src = "app://self/me")
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/tagline")
    @Cacheable
    static class TaglineResource {
        Resource<Title> onGet() {
            return Resource.ok(new Title("A line"));
        }
    }

    @ResourceUri("app://self/greeting")
    @Cacheable
    static class GreetingResource {
        private final Store store;

        GreetingResource(Store store) {
            this.store = store;
        }

        Resource<Title> onGet(String header, String value) {
            store.read("greeting");

            return Resource.ok(new Title("Hello")).withHeader(header, value);
        }
    }

    record Draft(@Nullable String authorId) {
    }

    /** May have no author to embed. */
    @ResourceUri("app://self/draft")
    @Cacheable
    static class DraftResource {
        @Embed(rel = "author", src = "app://self/author?id={authorId}")
        @Link(rel = "author", href = "app://self/author?id={authorId}")
        Resource<Draft> onGet(@Default("") String by) {
            return by.isEmpty() ? Resource.ok(new Draft(null)).withhold("author") : Resource.ok(new Draft(by));
        }
    }
}
