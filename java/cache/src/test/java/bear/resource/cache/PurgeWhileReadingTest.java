package bear.resource.cache;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.cache.CacheApplication.Store;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** A read that ends when a purge has dropped the first of its versions and not yet the others. */
@SpringBootTest
@Import(PurgeWhileReadingTest.Caching.class)
@Timeout(60)
class PurgeWhileReadingTest {
    /** What the thread that purges does between the first version and the second. */
    private static final ThreadLocal<Runnable> BETWEEN = new ThreadLocal<>();

    @TestConfiguration
    static class Caching {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager() {
                @Override
                protected Cache createConcurrentMapCache(String name) {
                    return new ConcurrentMapCache(name) {
                        @Override
                        public boolean evictIfPresent(Object key) {
                            var evicted = super.evictIfPresent(key);
                            var between = BETWEEN.get();
                            if (between != null) {
                                BETWEEN.remove();
                                between.run();
                            }

                            return evicted;
                        }
                    };
                }
            };
        }
    }

    @Autowired
    private ResourceClient client;
    @Autowired
    private CacheManager caches;
    @Autowired
    private Store store;

    @BeforeEach
    void start() {
        caches.getCache(ResourceCache.CACHE).clear();
        store.reads.clear();
        store.names.clear();
        store.names.putAll(Map.of("1", "Alice", "2", "Bob", "me", "Carol"));
        store.afterRead = () -> { };
    }

    private String shown(String uri) {
        var answer = client.get(uri);

        return answer.content() + " " + answer.embedded().values().stream().map(embedded -> String.valueOf(embedded.content())).toList();
    }

    /** Reads the state, writes when the author has been read, and lets the read end in the middle of the purge. */
    private void renameWhileReading(String uri, String id) {
        var read = new CountDownLatch(1);
        var written = new CountDownLatch(1);
        store.afterRead = () -> {
            read.countDown();
            try {
                written.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };
        var slow = CompletableFuture.supplyAsync(() -> shown(uri));
        try {
            assertThat(read.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }

        store.afterRead = () -> { };
        var ended = new AtomicBoolean();
        BETWEEN.set(() -> {
            written.countDown();
            slow.join();
            ended.set(true);
        });
        client.request(Method.PUT, "app://self/author", Map.of("id", id, "name", "New"));
        assertThat(ended).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"author?id=1", "post?authorId=1", "byline?id=1", "shelf", "lanyard?id=1", "roster?crawl=authors", "duet?first=2&second=1"})
    void theOldStateIsNotUsedAfterThePurge(String uri) {
        renameWhileReading("app://self/" + uri, "1");

        assertThat(shown("app://self/" + uri)).contains("New");
        assertThat(shown("app://self/" + uri)).contains("New");
    }

    /** What is not there leaves no version, so there is none for the purge to drop. */
    @ParameterizedTest
    @ValueSource(strings = {"author?id=9", "post?authorId=9", "byline?id=9"})
    void soItIsWithARefusal(String uri) {
        store.missing = () -> store.afterRead.run();
        try {
            renameWhileReading("app://self/" + uri, "9");
        } finally {
            store.missing = () -> { };
        }

        assertThat(shown("app://self/" + uri)).contains("New");
    }

    /** Another asks for the same at the same time, and is refused first: the version it leaves must not be that of an old state. */
    @Test
    void aRefusalThatEndsInBetweenDropsNothingThatMakesAnOldStateGood() {
        assertThat(shown("app://self/byline?id=9")).contains("nobody");
        BETWEEN.set(() -> assertThat(client.get("app://self/author?id=8").code()).isEqualTo(404));
        client.request(Method.PUT, "app://self/author", Map.of("id", "9", "name", "New"));

        assertThat(shown("app://self/byline?id=9")).contains("New");
        assertThat(shown("app://self/post?authorId=9")).contains("New");
    }
}
