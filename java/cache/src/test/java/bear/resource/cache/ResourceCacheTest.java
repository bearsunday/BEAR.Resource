package bear.resource.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.LinkException;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheApplication.Author;
import bear.resource.cache.CacheApplication.Shelf;
import bear.resource.cache.CacheApplication.Store;
import bear.resource.cache.CacheApplication.Title;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = "bear.resource.http.app=/")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ResourceCacheTest {
    private static final String ALICE = "app://self/author?id=1";

    @Autowired
    private MockMvcTester http;
    @Autowired
    private ResourceClient client;
    @Autowired
    private ResourceCache cache;
    @Autowired
    private CacheManager caches;
    @Autowired
    private Store store;
    @Autowired
    private PlatformTransactionManager transactions;

    @BeforeEach
    void start() {
        caches.getCache(ResourceCache.CACHE).clear();
        store.reads.clear();
        store.names.clear();
        store.names.putAll(Map.of("1", "Alice", "2", "Bob", "me", "Carol"));
        store.afterRead = () -> { };
    }

    private Resource<?> get(String uri) {
        return client.get(uri).resource();
    }

    private void rename(String id, String name) {
        client.request(Method.PUT, "app://self/author", Map.of("id", id, "name", name));
    }

    private String etag(String uri) {
        return get(uri).headers().get("ETag");
    }

    @Test
    void aStateIsKeptByItsUri() {
        var first = get(ALICE);

        assertThat(get(ALICE)).isEqualTo(first);
        assertThat(get("app://self/author?id=2").body()).isEqualTo(new Author("2", "Bob"));
        assertThat(store.reads("author")).isEqualTo(2);
        assertThat(first.headers()).containsKeys("ETag", "Last-Modified").containsEntry("Cache-Control", "private, no-cache");
    }

    @Test
    void theDefaultAndTheSameValueWrittenOtherwiseAreOneState() {
        get("app://self/authors");
        get("app://self/authors?page=1");
        get("app://self/authors?page=01&unknown=x");
        assertThat(store.reads("authors")).isEqualTo(1);

        get("app://self/authors?word=");
        assertThat(store.reads("authors")).isEqualTo(2);
    }

    @Test
    void theRowsAreAPartOfTheUri() {
        assertThat(get("app://self/table?filters[0][column]=a&filters[0][values]=x").body()).isEqualTo(1);
        assertThat(get("app://self/table?filters[7][column]=a&filters[7][values][]=x").body()).isEqualTo(1);
        assertThat(store.reads("table")).isEqualTo(1);

        assertThat(get("app://self/table?filters[0][column]=a").body()).isEqualTo(-1);
        var empty = client.request(Method.GET, "app://self/table", Map.of("filters", List.of(Map.of("column", "a", "values", List.of()))));
        assertThat(empty.content()).as("an empty list is not the same as none").isEqualTo(0);
    }

    @Test
    void aRowWithNothingInItIsARowToo() {
        assertThat(get("app://self/table?filters[0][column]=a").body()).isEqualTo(-1);
        assertThat(get("app://self/table?filters[0][column]=a&filters[1][top]=").body()).isEqualTo(-2);
        assertThat(get("app://self/table?filters[0][column]=a&filters[1][top]=&filters[2][top]=").body()).isEqualTo(-3);
        assertThat(get("app://self/table").body()).isEqualTo(0);
        assertThat(get("app://self/table?filters[0][top]=").body()).isEqualTo(-1);
        assertThat(store.reads("table")).isEqualTo(5);
    }

    @Test
    void aRefusedRequestIsNotKept() {
        assertThat(get("app://self/author?id=9").code()).isEqualTo(404);
        store.names.put("9", "New");
        assertThat(get("app://self/author?id=9").code()).isEqualTo(200);
    }

    private Set<?> keys() {
        var cache = caches.getCache(ResourceCache.CACHE).getNativeCache();

        return Set.copyOf((cache instanceof com.github.benmanes.caffeine.cache.Cache<?, ?> caffeine ? caffeine.asMap() : (Map<?, ?>) cache).keySet());
    }

    /** Anybody may ask for any id, and one that is not there must leave nothing behind. */
    @ParameterizedTest
    @ValueSource(strings = {"author?id=", "greeting?header=Vary&value=", "pocket?id=", "byline?id=1&unknown="})
    void whatIsNotKeptLeavesNothing(String uri) {
        get("app://self/" + uri + "first");
        var keys = keys();
        for (var i = 0; i < 100; i++) {
            get("app://self/" + uri + "none" + i);
        }

        assertThat(keys()).isEqualTo(keys);
    }

    @Test
    void norDoesOneThatFails() {
        get(ALICE);
        store.afterRead = () -> {
            throw new IllegalStateException("no database");
        };
        var keys = keys();
        assertThatThrownBy(() -> get("app://self/author?id=2")).hasMessage("no database");
        assertThat(keys()).isEqualTo(keys);
    }

    /** The version of what was refused stays when a state is kept with it: a 404 may become a 200. */
    @Test
    void whatIsKeptWithSomethingRefusedIsKeptUntilThatChanges() {
        assertThat(get("app://self/byline?id=9").body()).isEqualTo(new Title("By nobody"));
        var reads = store.reads("author");
        assertThat(get("app://self/byline?id=9").body()).isEqualTo(new Title("By nobody"));
        assertThat(store.reads("author")).isEqualTo(reads);
        get("app://self/author?id=9");
        rename("9", "Ivy");
        assertThat(get("app://self/byline?id=9").body()).isEqualTo(new Title("By Ivy"));
    }

    @Test
    void aResourceThatDoesNotDeclareItIsNotKept() {
        get("app://self/me");
        assertThat(get("app://self/me").headers()).isEmpty();
        assertThat(store.reads("me")).isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource({"Set-Cookie,a=b,2", "Vary,Cookie,2", "Cache-Control,private,2", "cache-control,no-store,2", "Cache-Control,'public, max-age=60',1"})
    void anAnswerForOneUserIsNotKept(String header, String value, int reads) {
        for (var i = 0; i < 2; i++) {
            var headers = client.request(Method.GET, "app://self/greeting", Map.of("header", header, "value", value)).resource().headers();
            assertThat(headers).containsEntry(header, value);
        }

        assertThat(store.reads("greeting")).isEqualTo(reads);
    }

    @Test
    void norIsWhatWasMadeOfARefusalForOneUser() {
        assertThat(get("app://self/sign").body()).isEqualTo(new Title("The gate: 404"));
        assertThat(get("app://self/sign").headers()).isEmpty();
        assertThat(store.reads("greeting")).isEqualTo(2);
    }

    @Test
    void aWritePurgesItsOwnStateAndTheDeclaredOnes() {
        var etag = etag(ALICE);
        get("app://self/author?id=2");
        get("app://self/authors");
        get("app://self/authors?page=2");
        store.reads.clear();

        rename("1", "Alicia");

        assertThat(get(ALICE).body()).isEqualTo(new Author("1", "Alicia"));
        assertThat(etag(ALICE)).isNotEqualTo(etag);
        get("app://self/author?id=2");
        get("app://self/authors");
        get("app://self/authors?page=2");
        assertThat(store.reads("author")).as("only the one that was written").isEqualTo(1);
        assertThat(store.reads("authors")).as("every page").isEqualTo(2);
    }

    @Test
    void aRefusedWritePurgesNothing() {
        get(ALICE);
        rename("1", "taken");
        get(ALICE);
        assertThat(store.reads("author")).isEqualTo(1);
    }

    @Test
    void aListPurgesOneUriForEachValue() {
        get(ALICE);
        get("app://self/author?id=2");
        client.request(Method.DELETE, "app://self/me?ids=1&ids=3");
        store.reads.clear();

        assertThat(get(ALICE).code()).isEqualTo(404);
        get("app://self/author?id=2");
        assertThat(store.reads("author")).isEqualTo(1);
    }

    @Test
    void aParentIsOutOfDateWhenWhatItEmbedsIs() {
        var post = etag("app://self/post?authorId=1");
        var blog = etag("app://self/blog?authorId=1");
        var other = etag("app://self/post?authorId=2");
        assertThat(etag("app://self/blog?authorId=1")).isEqualTo(blog);
        assertThat(store.reads("author")).as("not read again to be embedded").isEqualTo(2);

        rename("1", "Alicia");

        assertThat(etag("app://self/post?authorId=1")).isNotEqualTo(post);
        assertThat(etag("app://self/blog?authorId=1")).isNotEqualTo(blog);
        assertThat(etag("app://self/post?authorId=2")).isEqualTo(other);
        assertThat(client.get("app://self/post?authorId=1").embedded().get("author").content()).isEqualTo(new Author("1", "Alicia"));
    }

    @Test
    void aStateIsOutOfDateWhenWhatItReadThroughTheClientIs() {
        assertThat(get("app://self/byline?id=1").body()).isEqualTo(new Title("By Alice"));
        assertThat(get("app://self/byline?id=9").body()).isEqualTo(new Title("By nobody"));
        rename("1", "Alicia");
        rename("9", "Ivan");
        assertThat(get("app://self/byline?id=1").body()).isEqualTo(new Title("By Alicia"));
        assertThat(get("app://self/byline?id=9").body()).as("a 404 that became a 200").isEqualTo(new Title("By Ivan"));
    }

    @Test
    void aStateIsOutOfDateWhenWhatALoaderReadForItIs() {
        var uri = "app://self/roster?crawl=authors";
        var old = get(uri);
        assertThat(old.body()).asString().contains("Alice");
        assertThat(get(uri).headers()).containsKey("ETag").isEqualTo(old.headers());
        rename("2", "Bill");
        get(uri);
        assertThat(store.reads("roster")).as("not one of its authors").isEqualTo(1);

        rename("1", "Alicia");
        assertThat(get(uri).body()).asString().contains("Alicia").doesNotContain("Ivan");
        assertThat(etag(uri)).isNotEqualTo(old.headers().get("ETag"));
        rename("9", "Ivan");
        assertThat(get(uri).body()).as("one that was not there").asString().contains("Ivan");
    }

    @ParameterizedTest
    @ValueSource(strings = {"app://self/roster?crawl=people", "app://self/roster?crawl=eachPerson"})
    void aStateIsNotKeptWhenATreeReadWhatNoWritePurges(String uri) {
        assertThat(get(uri).headers()).isEmpty();
        store.names.put("1", "Alicia");
        assertThat(get(uri).body()).asString().contains("Alicia");
    }

    @Test
    void aStateIsNotKeptWhenItReadWhatIsNotKeptAndTheLogSaysWhyOnce(CapturedOutput output) {
        for (var name : List.of("Carol", "Caroline", "Carola")) {
            store.names.put("me", name);
            for (var uri : List.of("app://self/visitor", "app://self/guide")) {
                assertThat(get(uri).body()).as(uri).isEqualTo(new Title(name));
                assertThat(get(uri).headers()).as(uri).isEmpty();
            }
        }

        for (var uri : List.of("app://self/visitor", "app://self/guide")) {
            assertThat(output.getAll().lines().filter(line -> line.contains(uri + " is not kept"))).as(uri).singleElement()
                    .asString().contains("WARN").contains("app://self/me");
        }
    }

    @Test
    void norWhenItIsPurgedAndTheStateDoesNotSayItDependsOnIt() {
        get("app://self/pocket?id=1");
        assertThat(get("app://self/pocket?id=1").headers()).isEmpty();
        assertThat(store.reads("badge")).isEqualTo(2);
    }

    @Test
    void aStateThatDeclaresWhatIsNotKeptAndPurgedIsKeptUntilThen() {
        var one = etag("app://self/lanyard?id=1");
        var two = etag("app://self/lanyard?id=2");
        assertThat(etag("app://self/lanyard?id=1")).isNotNull().isEqualTo(one);
        rename("1", "Alicia");
        assertThat(get("app://self/lanyard?id=1").body()).isEqualTo(new Title("Alicia"));
        assertThat(etag("app://self/lanyard?id=1")).isNotEqualTo(one);
        assertThat(etag("app://self/lanyard?id=2")).isEqualTo(two);
        assertThat(client.get("app://self/badge?id=1").resource().headers()).as("still not kept itself").isEmpty();
    }

    @Test
    void aStateIsOutOfDateWhenWhatItDeclaresIs() {
        store.names.put("3", "Carol");
        var shelf = etag("app://self/shelf");
        assertThat(etag("app://self/shelf")).isEqualTo(shelf);
        cache.purge("app://self/author?id=3");
        assertThat(etag("app://self/shelf")).as("not one of its authors").isEqualTo(shelf);

        cache.purge("app://self/author?id=2");
        var second = etag("app://self/shelf");
        assertThat(second).isNotEqualTo(shelf);
        cache.purge("app://self/authors");
        assertThat(etag("app://self/shelf")).isNotEqualTo(second);
    }

    @Test
    void anAnswerWithAnEmbedThatIsNotKeptHasNoValidators() {
        get("app://self/home");
        assertThat(get("app://self/home").headers()).containsOnlyKeys("Cache-Control");
        assertThat(store.reads("home")).isEqualTo(1);
        assertThat(store.reads("me")).isEqualTo(2);
        assertThat(get("app://self/front").headers()).as("the ETag of the self is not that of the whole").doesNotContainKey("ETag");
    }

    @Test
    void anEmbedThatHasNothingToNameItDoesNotCount() {
        assertThat(get("app://self/draft").headers()).containsKey("ETag");
        assertThat(client.get("app://self/draft").embedded()).isEmpty();
        assertThat(client.get("app://self/draft").links()).as("what a kept state withholds").isEmpty();
        assertThat(client.get("app://self/draft?by=1").embedded()).containsOnlyKeys("author");
    }

    @Test
    void aPurgeWaitsForTheCommit() {
        get(ALICE);
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            rename("1", "Alicia");
            assertThat(get(ALICE).body()).as("the transaction sees its own write").isEqualTo(new Author("1", "Alicia"));
            assertThat(CompletableFuture.supplyAsync(() -> get(ALICE).body()).join()).isEqualTo(new Author("1", "Alice"));
        });
        assertThat(get(ALICE).body()).isEqualTo(new Author("1", "Alicia"));
    }

    @Test
    void aRollbackPurgesNothing() {
        var etag = etag(ALICE);
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            rename("1", "Alicia");
            cache.purge(ALICE);
            get(ALICE);
            status.setRollbackOnly();
        });
        assertThat(etag(ALICE)).isEqualTo(etag);

        assertThatThrownBy(() -> rename("1", "fail")).isInstanceOf(IllegalStateException.class);
        assertThat(etag(ALICE)).isEqualTo(etag);
    }

    /** The state is read, then written and purged, then kept. */
    @ParameterizedTest
    @CsvSource({"app://self/author?id=1", "app://self/post?authorId=1", "app://self/byline?id=1", "app://self/shelf",
            "app://self/roster?crawl=authors", "app://self/lanyard?id=1"})
    void aStateThatWasReadBeforeAWriteIsNotUsedAfterIt(String uri) throws Exception {
        var read = new CountDownLatch(1);
        var written = new CountDownLatch(1);
        store.afterRead = () -> {
            store.afterRead = () -> { };
            read.countDown();
            try {
                written.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };
        var slow = CompletableFuture.supplyAsync(() -> get(uri));
        assertThat(read.await(10, TimeUnit.SECONDS)).isTrue();
        rename("1", "Alicia");
        written.countDown();
        var old = slow.join();

        assertThat(get(uri).headers().get("ETag")).isNotEqualTo(old.headers().get("ETag"));
        assertThat(get(ALICE).body()).isEqualTo(new Author("1", "Alicia"));
        assertThat(client.get("app://self/byline?id=1").content()).isEqualTo(new Title("By Alicia"));
        assertThat(client.get("app://self/shelf").content()).isEqualTo(new Shelf(List.of("Alicia", "Bob"), List.of("1", "2")));
    }

    @Test
    void readersNeverSeeAnOldStateAfterAWriteHasReturned() {
        try (var threads = java.util.concurrent.Executors.newFixedThreadPool(4)) {
            var stop = new java.util.concurrent.atomic.AtomicBoolean();
            var readers = java.util.stream.IntStream.range(0, 4).mapToObj(i -> CompletableFuture.runAsync(() -> {
                while (!stop.get()) {
                    get("app://self/byline?id=1");
                }
            }, threads)).toList();
            try {
                for (var i = 0; i < 2000; i++) {
                    rename("1", "n" + i);
                    assertThat(get("app://self/byline?id=1").body()).isEqualTo(new Title("By n" + i));
                }
            } finally {
                stop.set(true);
            }

            readers.forEach(CompletableFuture::join);
        }
    }

    @Test
    void httpAnswers304UntilAWrite() {
        var etag = http.get().uri("/post?authorId=1").exchange().getResponse().getHeader("ETag");
        assertThat(etag).isNotNull();
        assertThat(http.get().uri("/post?authorId=1").header("If-None-Match", etag)).hasStatus(304).body().isEmpty();

        assertThat(http.put().uri("/author").param("id", "1").param("name", "Alicia")).hasStatusOk();

        assertThat(http.get().uri("/post?authorId=1").header("If-None-Match", etag))
                .hasStatusOk().bodyJson().extractingPath("$._embedded.author.name").isEqualTo("Alicia");
    }

    @Test
    void aStateThatComesBackDoesNotMakeAnOldEtagValid() {
        var etag = etag(ALICE);
        rename("1", "Alicia");
        rename("1", "Alice");
        assertThat(http.get().uri("/author?id=1").header("If-None-Match", etag)).hasStatusOk();
    }

    private static ResourceCache started(Class<?>... resources) {
        var registry = new ResourceRegistry();
        for (var resource : resources) {
            registry.register(resource, () -> null);
        }

        return new ResourceCache(registry, (value, type, parameter) -> value, new ConcurrentMapCache("c"));
    }

    @Test
    void theAnnotationOfSpringIsRefusedAtTheStart() {
        @ResourceUri("app://self/broken")
        @Cacheable("c")
        class OnTheClass {
            Resource<Void> onGet() {
                return Resource.empty();
            }
        }
        @ResourceUri("app://self/broken")
        class OnTheMethod {
            @Cacheable("c")
            Resource<Void> onGet() {
                return Resource.empty();
            }
        }
        for (var type : List.of(OnTheClass.class, OnTheMethod.class)) {
            assertThatThrownBy(() -> started(type)).isInstanceOf(LinkException.class).hasMessageContaining("Use @CacheableResource");
        }
    }

    @Test
    void aDependencyThatDoesNothingIsFoundAtTheStart() {
        @ResourceUri("app://self/broken")
        class NotKept {
            @DependsOnResource(uri = "app://self/broken")
            Resource<Void> onGet() {
                return Resource.empty();
            }
        }
        @ResourceUri("app://self/broken")
        @CacheableResource
        class NoSuchParameter {
            @DependsOnResource(uri = "app://self/broken{?id}")
            Resource<Void> onGet() {
                return Resource.empty();
            }
        }
        for (var type : List.of(NotKept.class, NoSuchParameter.class)) {
            assertThatThrownBy(() -> started(type)).isInstanceOf(LinkException.class);
        }
    }

    /** What is declared and not purged would stay old. */
    @Test
    void aDependencyOnWhatNoWritePurgesIsFoundAtTheStart() {
        @ResourceUri("app://self/parent")
        @CacheableResource
        class Parent {
            @DependsOnResource(uri = "app://self/child")
            Resource<Void> onGet() {
                return Resource.empty();
            }
        }
        @ResourceUri("app://self/child")
        class Unwritten {
            Resource<Void> onGet() {
                return Resource.empty();
            }
        }
        @ResourceUri("app://self/child")
        class PurgedByOneOfTwo {
            Resource<Void> onGet() {
                return Resource.empty();
            }

            @Purge(uri = "app://self/child")
            Resource<Void> onPut() {
                return Resource.empty();
            }

            Resource<Void> onDelete() {
                return Resource.empty();
            }
        }
        @ResourceUri("app://self/other")
        class Other {
            @Purge(uri = "app://self/child")
            Resource<Void> onPost() {
                return Resource.empty();
            }
        }
        assertThatThrownBy(() -> started(Parent.class, Unwritten.class))
                .isInstanceOf(LinkException.class).hasMessageContaining("app://self/child").hasMessageContaining("@Purge");
        assertThatThrownBy(() -> started(Parent.class, PurgedByOneOfTwo.class, Other.class))
                .isInstanceOf(LinkException.class).hasMessageContaining("DELETE app://self/child");
        assertThat(started(Parent.class, Unwritten.class, Other.class)).isNotNull();
    }

    /** What its text is, only its class knows: two values may have the same, and would be given one state. */
    @Test
    void aParameterThatIsNoValueOfAUriIsFoundAtTheStart() {
        @ResourceUri("app://self/broken")
        @CacheableResource
        class OwnValue {
            Resource<Void> onGet(Money price) {
                return Resource.empty();
            }
        }
        @ResourceUri("app://self/broken")
        @CacheableResource
        class InARecord {
            Resource<Void> onGet(Range price) {
                return Resource.empty();
            }
        }
        @ResourceUri("app://self/broken")
        @CacheableResource
        class InAList {
            Resource<Void> onGet(List<Money> price) {
                return Resource.empty();
            }
        }
        for (var type : List.of(OwnValue.class, InARecord.class, InAList.class)) {
            assertThatThrownBy(() -> started(type)).isInstanceOf(LinkException.class)
                    .hasMessageContaining("app://self/broken").hasMessageContaining("price").hasMessageContaining("Money").hasMessageContaining("String");
        }
    }

    record Range(Money price) {
    }

    static final class Money {
        static Money valueOf(String text) {
            return new Money();
        }
    }

    @Test
    void aPurgeOfNothingIsFoundAtTheStart() {
        @ResourceUri("app://self/broken")
        class Broken {
            @Purge(uri = "app://self/none")
            Resource<Void> onPost() {
                return Resource.empty();
            }
        }
        assertThatThrownBy(() -> started(Broken.class))
                .isInstanceOf(LinkException.class).hasMessageContaining("no such @CacheableResource");
    }
}
