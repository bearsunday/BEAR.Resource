package bear.resource.cache;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/** The same with the cache an application adds: spring-boot-starter-cache and Caffeine, which has limits. */
@Import(ResourceCacheOnCaffeineTest.Caching.class)
@TestPropertySource(properties = "spring.cache.caffeine.spec=maximumSize=1000,expireAfterWrite=10m")
class ResourceCacheOnCaffeineTest extends ResourceCacheTest {
    @TestConfiguration
    @EnableCaching
    static class Caching {
    }

    @Test
    void itIsCaffeine(@Autowired CacheManager manager) {
        assertThat(manager).isInstanceOf(CaffeineCacheManager.class);
    }
}
