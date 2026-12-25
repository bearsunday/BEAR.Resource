package bear.resource.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.BodyTree;
import bear.resource.Method;
import bear.resource.ParameterConverter;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.cache.CacheApplication.Author;
import bear.resource.cache.CacheApplication.Store;
import bear.resource.cache.CacheApplication.Title;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** What an executor for the embeds changes, and what it must not. */
@SpringBootTest
@Import(ParallelReadTest.Threads.class)
@Timeout(60)
class ParallelReadTest {
    private static final Executor VIRTUAL = Thread::startVirtualThread;
    private static final String DUET = "app://self/duet?first=1&second=2";
    private static final AtomicBoolean BROKEN = new AtomicBoolean();
    private static volatile Executor executor = VIRTUAL;

    @TestConfiguration
    static class Threads {
        @Bean
        ResourceClient.Options resourceClientOptions(ParameterConverter converter, BodyTree trees) {
            return new ResourceClient.Options(
                    ResourceClient.LinkPolicy.SAFE, converter, ResourceObserver.NONE, trees, task -> executor.execute(task));
        }
    }

    @Autowired
    private ResourceClient client;
    @Autowired
    private ResourceRegistry registry;
    @Autowired
    private ParameterConverter converter;
    @Autowired
    private CacheManager caches;
    @Autowired
    private Store store;

    @BeforeEach
    void start() {
        executor = VIRTUAL;
        BROKEN.set(false);
        caches.getCache(ResourceCache.CACHE).clear();
        store.reads.clear();
        store.names.clear();
        store.names.putAll(Map.of("1", "Alice", "2", "Bob", "me", "Carol"));
        store.afterRead = () -> { };
    }

    /** Each author waits for another: one after another would never pass. */
    private void authorsMeet(int parties) {
        var both = new CyclicBarrier(parties);
        store.afterRead = () -> {
            try {
                both.await(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                BROKEN.set(true);
            }
        };
    }

    private void rename(String id, String name) {
        client.request(Method.PUT, "app://self/author", Map.of("id", id, "name", name));
    }

    private String etag(String uri) {
        return client.get(uri).resource().headers().get("ETag");
    }

    @Test
    void theEmbedsOfAStateThatIsNotKeptYetAreReadAtOnce() {
        authorsMeet(2);
        var duet = client.get(DUET);

        assertThat(BROKEN).isFalse();
        assertThat(duet.embedded().get("first").content()).isEqualTo(new Author("1", "Alice"));
        assertThat(duet.embedded().get("second").content()).isEqualTo(new Author("2", "Bob"));
        assertThat(store.reads("author")).isEqualTo(2);
    }

    @Test
    void soAreTheEmbedsInsideThem() {
        store.names.putAll(Map.of("3", "Carol", "4", "Dave"));
        authorsMeet(4);
        client.get("app://self/quartet");

        assertThat(BROKEN).isFalse();
        assertThat(store.reads("author")).isEqualTo(4);
    }

    @Test
    void aChangeOfAnyOfThemMakesEveryParentOutOfDate() {
        store.names.putAll(Map.of("3", "Carol", "4", "Dave"));
        var etag = etag("app://self/quartet");
        assertThat(etag).isNotNull();
        for (var id : List.of("1", "2", "3", "4")) {
            assertThat(etag("app://self/quartet")).isEqualTo(etag);
            rename(id, "New " + id);
            var changed = etag("app://self/quartet");
            assertThat(changed).as("author " + id).isNotNull().isNotEqualTo(etag);
            etag = changed;
        }
    }

    @Test
    void whatIsNotKeptIsReadOnce() {
        var office = client.get("app://self/lobby");

        assertThat(office.embedded().get("home").embedded()).containsKey("me");
        assertThat(store.reads("me")).isEqualTo(1);
        assertThat(office.resource().headers()).doesNotContainKey("ETag");
    }

    /** onGet reads a resource through the client, and the client reads the embeds of that one on other threads. */
    @Test
    void whatTheClientReadsOnAnotherThreadForOnGetIsADependency() {
        assertThat(client.get("app://self/caption").content()).isEqualTo(new Title("Alice and Bob"));
        rename("2", "Bill");
        assertThat(client.get("app://self/caption").content()).isEqualTo(new Title("Alice and Bill"));
    }

    @Test
    void aWriteWhileTheEmbedsAreReadMakesTheStateOutOfDate() throws Exception {
        var read = new CountDownLatch(2);
        var written = new CountDownLatch(1);
        store.afterRead = () -> {
            read.countDown();
            try {
                written.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };
        var slow = CompletableFuture.supplyAsync(() -> client.get(DUET), VIRTUAL);
        assertThat(read.await(10, TimeUnit.SECONDS)).isTrue();
        rename("2", "Bill");
        store.afterRead = () -> { };
        written.countDown();
        var old = slow.join();

        var now = client.get(DUET);
        assertThat(now.embedded().get("second").content()).isEqualTo(new Author("2", "Bill"));
        assertThat(now.resource().headers().get("ETag")).isNotNull().isNotEqualTo(old.resource().headers().get("ETag"));
    }

    @Test
    void readersNeverGetTheEtagOfAnOldStateAfterAWriteHasReturned() {
        try (var threads = Executors.newFixedThreadPool(3)) {
            var stop = new AtomicBoolean();
            var readers = java.util.stream.IntStream.range(0, 3).mapToObj(i -> CompletableFuture.runAsync(() -> {
                while (!stop.get()) {
                    client.get(DUET);
                }
            }, threads)).toList();
            try {
                var last = etag(DUET);
                for (var i = 0; i < 500; i++) {
                    rename(i % 2 == 0 ? "1" : "2", "n" + i);
                    var now = client.get(DUET);
                    assertThat(now.resource().headers().get("ETag")).isNotEqualTo(last);
                    assertThat(now.embedded().get(i % 2 == 0 ? "first" : "second").content())
                            .isEqualTo(new Author(i % 2 == 0 ? "1" : "2", "n" + i));
                    last = now.resource().headers().get("ETag");
                }
            } finally {
                stop.set(true);
            }

            readers.forEach(CompletableFuture::join);
        }
    }

    /** The client over the same resources that itself needs no thread, so that only the cache uses the executor. */
    private ResourceClient sequential() {
        return new ResourceClient(registry, new ResourceClient.Options(
                ResourceClient.LinkPolicy.SAFE, converter, ResourceObserver.NONE, BodyTree.RECORDS, Runnable::run));
    }

    @Test
    void theCacheDoesNotWaitForAThreadThatNeverComes() {
        store.names.putAll(Map.of("3", "Carol", "4", "Dave"));
        executor = task -> { };
        assertThat(sequential().get("app://self/quartet").embedded()).hasSize(2);

        caches.getCache(ResourceCache.CACHE).clear();
        executor = task -> {
            throw new RejectedExecutionException("full");
        };
        assertThat(sequential().get("app://self/quartet").embedded()).hasSize(2);

        caches.getCache(ResourceCache.CACHE).clear();
        try (var one = Executors.newSingleThreadExecutor()) {
            executor = one;
            assertThat(sequential().get("app://self/quartet").embedded()).hasSize(2);
        }
    }

    @Test
    void anEmbedThatFailsFailsTheRequestAsItDoes() {
        store.afterRead = () -> {
            throw new IllegalStateException("no database");
        };
        assertThatThrownBy(() -> client.get(DUET)).isExactlyInstanceOf(IllegalStateException.class).hasMessage("no database");
        store.afterRead = () -> { };
        assertThat(client.get(DUET).code()).isEqualTo(200);
    }
}
