package bear.resource.cache;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.ResourceClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** The same with a cache that keeps bytes, as one that is shared by servers does. */
@Import(ResourceCacheBySerializationTest.Bytes.class)
class ResourceCacheBySerializationTest extends ResourceCacheTest {
    @TestConfiguration
    static class Bytes {
        @Bean
        ConcurrentMapCacheManager cacheManager() {
            var manager = new ConcurrentMapCacheManager();
            manager.setStoreByValue(true);

            return manager;
        }
    }

    @Test
    void aBodyThatIsNotSerializableFailsTheRequest(@Autowired ResourceClient client) {
        assertThatThrownBy(() -> client.get("app://self/not-serializable")).hasStackTraceContaining("NotSerializable");
    }
}
