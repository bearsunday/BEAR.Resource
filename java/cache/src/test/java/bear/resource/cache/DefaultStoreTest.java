package bear.resource.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** The store of an application that chose none. */
class DefaultStoreTest {
    @Test
    void onlyTheStatesHaveALimit() {
        var manager = new BearCacheAutoConfiguration().cacheManager();
        for (var name : new String[] {ResourceCache.CACHE, "other"}) {
            var cache = manager.getCache(name);
            for (var i = 0; i < 25_000; i++) {
                cache.put("state" + i, "a");
                cache.putIfAbsent("tag" + i, "b");
            }

            assertThat(cache.get("state24999", String.class)).isEqualTo("a");
            assertThat(cache.get("tag24999", String.class)).isEqualTo("b");
        }

        assertThat((Map<?, ?>) manager.getCache(ResourceCache.CACHE).getNativeCache()).hasSizeLessThanOrEqualTo(10_000);
        assertThat((Map<?, ?>) manager.getCache("other").getNativeCache()).hasSize(50_000);
    }
}
