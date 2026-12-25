package bear.resource.cache;

import bear.resource.DataLoader;
import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.method.HandleAuthorizationDenied;
import org.springframework.security.authorization.method.MethodAuthorizationDeniedHandler;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

@SpringBootApplication
@EnableTransactionManagement
@EnableMethodSecurity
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
        volatile Runnable missing = () -> { };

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

    /** Everyone may ask; the methods say who gets an answer. */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll()).csrf(AbstractHttpConfigurer::disable).build();
    }

    record Author(String id, String name) implements Serializable {
    }

    record Title(String title) implements Serializable {
    }

    record AuthorInput(String id, String name) {
    }

    @ResourceUri("app://self/author")
    @CacheableResource
    static class AuthorResource {
        private final Store store;

        AuthorResource(Store store) {
            this.store = store;
        }

        Resource<Author> onGet(String id) {
            store.read("author");
            if (!store.names.containsKey(id)) {
                store.missing.run();

                return Resource.notFound(Map.of("message", "none"));
            }

            var author = new Author(id, store.name(id));
            store.afterRead.run();

            return Resource.ok(author);
        }

        @Purge(uri = "app://self/authors")
        @Purge(uri = "app://self/badge{?id}")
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
    @CacheableResource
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
    @CacheableResource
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
    @CacheableResource
    static class BlogResource {
        @Embed(rel = "post", src = "app://self/post{?authorId}")
        Resource<Title> onGet(String authorId) {
            return Resource.ok(new Title("A blog"));
        }
    }

    /** Embeds two authors. */
    @ResourceUri("app://self/duet")
    @CacheableResource
    static class DuetResource {
        @Embed(rel = "first", src = "app://self/author?id={first}")
        @Embed(rel = "second", src = "app://self/author?id={second}")
        Resource<Title> onGet(String first, String second) {
            return Resource.ok(new Title("A duet"));
        }
    }

    /** Embeds two resources that embed two each. */
    @ResourceUri("app://self/quartet")
    @CacheableResource
    static class QuartetResource {
        @Embed(rel = "high", src = "app://self/duet?first=1&second=2")
        @Embed(rel = "low", src = "app://self/duet?first=3&second=4")
        Resource<Title> onGet() {
            return Resource.ok(new Title("A quartet"));
        }
    }

    /** Writes, and then refuses, in no transaction that would take it back. */
    @ResourceUri("app://self/ballot")
    @CacheableResource
    static class BallotResource {
        private final Store store;

        BallotResource(Store store) {
            this.store = store;
        }

        Resource<Title> onGet(String id) {
            return store.names.containsKey(id) ? Resource.ok(new Title(store.name(id))) : Resource.notFound(Map.of("message", "none"));
        }

        @Purge(uri = "app://self/author?id={authorId}")
        @Purge(uri = "app://self/authors")
        Resource<Void> onPut(String id, int code) {
            store.names.computeIfPresent(id, (key, name) -> "spoiled");

            return Resource.refused(code, Map.of("message", "no"));
        }
    }

    /** Is not kept, and what it embeds is. */
    @ResourceUri("app://self/stage")
    static class StageResource {
        @Embed(rel = "first", src = "app://self/author?id=1")
        @Embed(rel = "second", src = "app://self/author?id=2")
        Resource<Title> onGet() {
            return Resource.ok(new Title("A stage"));
        }

        @Purge(uri = "app://self/stage")
        Resource<Void> onPut() {
            return Resource.empty();
        }
    }

    /** Makes its body of what another resource embeds. */
    @ResourceUri("app://self/caption")
    @CacheableResource
    static class CaptionResource {
        private final ResourceClient client;

        CaptionResource(ResourceClient client) {
            this.client = client;
        }

        @DependsOnResource(uri = "app://self/stage")
        Resource<Title> onGet() {
            var stage = client.get("app://self/stage").embedded();

            return Resource.ok(new Title(((Author) stage.get("first").content()).name() + " and " + ((Author) stage.get("second").content()).name()));
        }
    }

    /** Embeds a kept resource with a part that is not kept. */
    @ResourceUri("app://self/lobby")
    @CacheableResource
    static class LobbyResource {
        @Embed(rel = "home", src = "app://self/home")
        Resource<Title> onGet() {
            return Resource.ok(new Title("A lobby"));
        }
    }

    record Row(String id) implements Serializable {
    }

    record Filter(String column, @Nullable List<String> values) implements Serializable {
    }

    @ResourceUri("app://self/table")
    @CacheableResource
    static class TableResource {
        private final Store store;

        TableResource(Store store) {
            this.store = store;
        }

        Resource<Integer> onGet(@Default({}) List<Filter> filters) {
            store.read("table");

            return Resource.ok(filters.stream().mapToInt(filter -> filter.values() == null ? -1 : filter.values().size()).sum());
        }
    }

    @ResourceUri("app://self/rows")
    @CacheableResource
    static class RowsResource {
        @Link(rel = "author", href = "app://self/author{?id}", crawl = "authors", loader = AuthorLoader.class)
        @Link(rel = "me", href = "app://self/person{?id}", crawl = "people", loader = PersonLoader.class)
        @Link(rel = "one", href = "app://self/person{?id}", crawl = "eachPerson")
        Resource<List<Row>> onGet() {
            return Resource.ok(List.of(new Row("1"), new Row("9")));
        }
    }

    /** Reads from the database, not the resource. */
    @Component
    static class AuthorLoader implements DataLoader<AuthorLoader.Key, Author> {
        private final Store store;

        AuthorLoader(Store store) {
            this.store = store;
        }

        record Key(String id) {
        }

        @Override
        public Map<Key, Author> load(Set<Key> keys) {
            var authors = new HashMap<Key, Author>();
            keys.stream().filter(key -> store.names.containsKey(key.id()))
                    .forEach(key -> authors.put(key, new Author(key.id(), store.name(key.id()))));
            store.afterRead.run();

            return authors;
        }
    }

    /** Not a kept resource: no write tells that it changed. */
    @ResourceUri("app://self/person")
    static class PersonResource {
        private final Store store;

        PersonResource(Store store) {
            this.store = store;
        }

        Resource<Author> onGet(String id) {
            return Resource.ok(new Author(id, store.name(id)));
        }
    }

    @Component
    static class PersonLoader implements DataLoader<PersonLoader.Key, Author> {
        private final Store store;

        PersonLoader(Store store) {
            this.store = store;
        }

        record Key(String id) {
        }

        @Override
        public Map<Key, Author> load(Set<Key> keys) {
            return keys.stream().collect(Collectors.toMap(key -> key, key -> new Author(key.id(), store.name(key.id()))));
        }
    }

    /** Keeps a tree that loaders have read. */
    @ResourceUri("app://self/roster")
    @CacheableResource
    static class RosterResource {
        private final ResourceClient client;
        private final Store store;

        RosterResource(ResourceClient client, Store store) {
            this.client = client;
            this.store = store;
        }

        Resource<Title> onGet(String crawl) {
            store.read("roster");

            return Resource.ok(new Title(String.valueOf(client.get("app://self/rows#link=crawl:" + crawl).content())));
        }
    }

    /** Reads another resource for its own body. */
    @ResourceUri("app://self/byline")
    @CacheableResource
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
    @CacheableResource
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
    @CacheableResource
    static class TaglineResource {
        Resource<Title> onGet() {
            return Resource.ok(new Title("A line"));
        }
    }

    @ResourceUri("app://self/greeting")
    @CacheableResource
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

    record Draft(@Nullable String authorId) implements Serializable {
    }

    /** May have no author to embed. */
    @ResourceUri("app://self/draft")
    @CacheableResource
    static class DraftResource {
        @Embed(rel = "author", src = "app://self/author?id={authorId}")
        @Link(rel = "author", href = "app://self/author?id={authorId}")
        Resource<Draft> onGet(@Default("") String by) {
            return by.isEmpty() ? Resource.ok(new Draft(null)).withhold("author") : Resource.ok(new Draft(by));
        }
    }

    /** Reads for its body a resource that is not kept. */
    @ResourceUri("app://self/visitor")
    @CacheableResource
    static class VisitorResource {
        private final ResourceClient client;

        VisitorResource(ResourceClient client) {
            this.client = client;
        }

        Resource<Title> onGet() {
            return Resource.ok((Title) client.get("app://self/me").content());
        }
    }

    /** Reads one that does. */
    @ResourceUri("app://self/guide")
    @CacheableResource
    static class GuideResource {
        private final ResourceClient client;

        GuideResource(ResourceClient client) {
            this.client = client;
        }

        Resource<Title> onGet() {
            return Resource.ok((Title) client.get("app://self/visitor").content());
        }
    }

    /** Is not kept itself, and the one that writes it says so. */
    @ResourceUri("app://self/badge")
    static class BadgeResource {
        private final Store store;

        BadgeResource(Store store) {
            this.store = store;
        }

        Resource<Title> onGet(String id) {
            store.read("badge");
            var badge = new Title(store.name(id));
            store.afterRead.run();

            return Resource.ok(badge);
        }
    }

    /** Says that it shows a badge. */
    @ResourceUri("app://self/lanyard")
    @CacheableResource
    static class LanyardResource {
        private final ResourceClient client;

        LanyardResource(ResourceClient client) {
            this.client = client;
        }

        @DependsOnResource(uri = "app://self/badge{?id}")
        Resource<Title> onGet(String id) {
            return Resource.ok((Title) client.get("app://self/badge?id=" + id).content());
        }
    }

    /** Shows a badge, and does not say it. */
    @ResourceUri("app://self/pocket")
    @CacheableResource
    static class PocketResource {
        private final ResourceClient client;

        PocketResource(ResourceClient client) {
            this.client = client;
        }

        Resource<Title> onGet(String id) {
            return Resource.ok((Title) client.get("app://self/badge?id=" + id).content());
        }
    }

    /** Refuses because of what is for one user. */
    @ResourceUri("app://self/gate")
    @CacheableResource
    static class GateResource {
        private final ResourceClient client;

        GateResource(ResourceClient client) {
            this.client = client;
        }

        Resource<Map<String, Object>> onGet() {
            var greeting = client.get("app://self/greeting?header=Vary&value=Cookie").content();

            return Resource.notFound(Map.of("message", String.valueOf(greeting)));
        }
    }

    /** Shows whether the gate refuses. */
    @ResourceUri("app://self/sign")
    @CacheableResource
    static class SignResource {
        private final ResourceClient client;

        SignResource(ResourceClient client) {
            this.client = client;
        }

        Resource<Title> onGet() {
            return Resource.ok(new Title("The gate: " + client.get("app://self/gate").code()));
        }
    }

    record Shelf(List<String> names, List<String> ids) implements Serializable {
    }

    /** Shows the names of authors it reads itself. */
    @ResourceUri("app://self/shelf")
    @CacheableResource
    static class ShelfResource {
        private final Store store;

        ShelfResource(Store store) {
            this.store = store;
        }

        @DependsOnResource(uri = "app://self/author?id={ids}")
        @DependsOnResource(uri = "app://self/authors")
        Resource<Shelf> onGet() {
            store.read("shelf");
            var ids = List.of("1", "2");
            var shelf = new Shelf(ids.stream().map(store::name).toList(), ids);
            store.afterRead.run();

            return Resource.ok(shelf);
        }
    }

    /** Only for a chief. */
    @ResourceUri("app://self/secret")
    @CacheableResource
    static class SecretResource {
        private final Store store;

        SecretResource(Store store) {
            this.store = store;
        }

        @PreAuthorize("hasRole('CHIEF')")
        Resource<Title> onGet() {
            store.read("secret");

            return Resource.ok(new Title("A secret"));
        }
    }

    /** The same, but the others get an answer that says so. */
    @ResourceUri("app://self/salary")
    @CacheableResource
    static class SalaryResource {
        @PreAuthorize("hasRole('CHIEF')")
        @HandleAuthorizationDenied(handlerClass = Denied.class)
        Resource<Title> onGet() {
            return Resource.ok(new Title("A salary"));
        }
    }

    @Component
    static class Denied implements MethodAuthorizationDeniedHandler {
        @Override
        public Object handleDeniedInvocation(MethodInvocation invocation, AuthorizationResult result) {
            return Resource.refused(403, Map.of("message", "Only for a chief"));
        }
    }

    /** For everyone, with a part that is not. */
    @ResourceUri("app://self/office")
    @CacheableResource
    static class OfficeResource {
        @Embed(rel = "salary", src = "app://self/salary")
        Resource<Title> onGet() {
            return Resource.ok(new Title("An office"));
        }
    }

    record NotSerializable(String value) {
    }

    @ResourceUri("app://self/not-serializable")
    @CacheableResource
    static class NotSerializableResource {
        Resource<NotSerializable> onGet() {
            return Resource.ok(new NotSerializable("a"));
        }
    }
}
